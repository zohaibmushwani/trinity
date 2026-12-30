package com.trinity.sample.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Rational
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.MeteringPoint
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.AudioStats
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.trinity.sample.data.model.FilterPreset
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Where the camera is with giving a picture. */
internal enum class CameraStatus {
    STARTING, OPEN,
    /** Another app has it, or a call. It comes back by itself when that ends. */
    BUSY,
    /** The phone or its owner does not let any app use it. */
    BLOCKED,
    /** The camera failed. Trying again can help. */
    BROKEN,
    MISSING
}

/** What a camera has to be started again for. */
internal data class CameraSetup(
    val isFront: Boolean,
    val shortSide: Int,
    /** Width divided by height of the picture, as the phone is held. */
    val aspect: Float,
    /** Surface.ROTATION_ of the screen. */
    val rotation: Int
)

/** What came out of a recording. [file] is only there if it can be played. */
internal class Recorded(
    val file: File?, val end: RecordingEnd, val speed: Float,
    /** If a song played along. The clip may then be as long as [longestMs] of the file. */
    val song: SongTake? = null, val longestMs: Long = Long.MAX_VALUE
)

/**
 * The camera, the live look and the recording of one record screen. Use it from the main thread. What the screen
 * shows is Compose state.
 */
internal class CameraSession(
    context: Context, private val newFaceStage: (() -> FaceStage)?, private val newBackdropStage: (() -> BackdropStage)? = null,
    private val onRecorded: (Recorded) -> Unit
) : AutoCloseable {
    private val context = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var capture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var song: LiveSong? = null
    private var watched: LiveData<CameraState>? = null
    private var watcher: Observer<CameraState>? = null
    private var lastSide: CameraSelector? = null
    private var processor: LiveProcessor? = null
    private var restarts = 0
    private var isClosed = false
    private var look = LiveLook() to null as FilterPreset?

    var status by mutableStateOf(CameraStatus.STARTING)
        private set

    /** False when this phone cannot draw the live look. The camera then works without. */
    var hasLooks by mutableStateOf(true)
        private set

    /** Goes up when the camera has to be started again with [bind]. */
    var attempt by mutableIntStateOf(0)
        private set

    var hasLight by mutableStateOf(false)
        private set
    var hasBothSides by mutableStateOf(false)
        private set
    var zoom by mutableFloatStateOf(1f)
        private set
    var zoomRange by mutableStateOf(1f..1f)
        private set
    var isRecording by mutableStateOf(false)
        private set

    /** Length of the clip so far, in the time of the file. With a song it counts from where that is heard. */
    var recordedMs by mutableLongStateOf(0L)
        private set

    /** The recording that runs has no sound, although it should. */
    var isSilenced by mutableStateOf(false)
        private set

    val canRecord: Boolean get() = status == CameraStatus.OPEN && capture != null && recording == null

    /** It was stopped, and the file is being finished. */
    val isEnding: Boolean get() = recording != null && !isRecording

    /** Pictures with a look that went out since the last start. */
    val drawn: Long get() = processor?.drawn ?: 0L

    /** Speed of the clip that is recorded next. */
    var speed = 1f
        set(value) {
            field = value
            processor?.speed = value
        }

    var isPlain = false
        set(value) {
            field = value
            processor?.isPlain = value
        }

    fun show(look: LiveLook, filter: FilterPreset?) {
        this.look = look to filter
        processor?.show(look, filter)
    }

    /** [onReady] is called on the main thread, once there is a picture. */
    fun takePicture(shortSide: Int, onReady: (Bitmap) -> Unit) {
        processor?.takePicture(shortSide) { picture -> main.post { onReady(picture) } }
    }

    fun bind(owner: LifecycleOwner, surfaces: Preview.SurfaceProvider, setup: CameraSetup) {
        val future = ProcessCameraProvider.getInstance(context)
        val asked = attempt
        future.addListener({
            if (isClosed || asked != attempt) return@addListener
            runCatching { future.get() }
                .onSuccess {
                    provider = it
                    start(it, owner, surfaces, setup)
                }
                .onFailure { status = CameraStatus.MISSING }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun start(provider: ProcessCameraProvider, owner: LifecycleOwner, surfaces: Preview.SurfaceProvider, setup: CameraSetup) {
        fun has(selector: CameraSelector) = runCatching { provider.hasCamera(selector) }.getOrDefault(false)
        val front = has(CameraSelector.DEFAULT_FRONT_CAMERA)
        val back = has(CameraSelector.DEFAULT_BACK_CAMERA)
        hasBothSides = front && back
        val selector = when {
            front && (setup.isFront || !back) -> CameraSelector.DEFAULT_FRONT_CAMERA
            back -> CameraSelector.DEFAULT_BACK_CAMERA
            else -> null
        }
        if (selector == null) {
            release()
            status = CameraStatus.MISSING
            return
        }
        release()
        status = CameraStatus.STARTING
        if (hasLooks && processor == null) processor = newProcessor()
        val bound = processor?.let { attach(provider, owner, surfaces, setup, selector, it) }
            // The camera of this phone may not give one picture for both the screen and the file.
            ?: attach(provider, owner, surfaces, setup, selector, null)?.also { if (hasLooks) goPlain() }
        if (bound == null) {
            status = CameraStatus.BROKEN
            return
        }
        hasLight = bound.cameraInfo.hasFlashUnit()
        processor?.times?.isBootTime = hasBootTime(bound)
        bound.cameraInfo.zoomState.value?.let { zoomRange = it.minZoomRatio..it.maxZoomRatio }
        // A turn of the phone keeps it. On the other camera it would mean something else.
        zoomTo(if (selector == lastSide) zoom else 1f)
        lastSide = selector
        watch(bound, owner)
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun hasBootTime(camera: Camera): Boolean = runCatching {
        Camera2CameraInfo.from(camera.cameraInfo).getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE)
    }.getOrNull() == CameraMetadata.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME

    private fun attach(
        provider: ProcessCameraProvider, owner: LifecycleOwner, surfaces: Preview.SurfaceProvider, setup: CameraSetup, selector: CameraSelector,
        live: LiveProcessor?
    ): Camera? {
        val sides = when {
            setup.shortSide >= 1080 -> Size(1920, 1080) to Quality.FHD
            setup.shortSide >= 720 -> Size(1280, 720) to Quality.HD
            else -> Size(960, 540) to Quality.SD
        }
        // Not larger than what is recorded, because every picture is drawn at this size.
        val size = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO))
            .setResolutionStrategy(ResolutionStrategy(sides.first, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()
        val preview = Preview.Builder().setTargetRotation(setup.rotation).setResolutionSelector(size).build()
        val recorder = newRecorder(sides.second)
        // The file shows what the person saw, also in the front camera, where that is a mirror.
        val capture = VideoCapture.Builder(recorder).setTargetRotation(setup.rotation).setMirrorMode(MirrorMode.MIRROR_MODE_ON_FRONT_ONLY).build()
        val group = UseCaseGroup.Builder().addUseCase(preview).addUseCase(capture)
            .setViewPort(ViewPort.Builder(CameraFrame.shape(setup.aspect).let { (w, h) -> Rational(w, h) }, setup.rotation).build())
            .apply { if (live != null) addEffect(live.effect) }.build()
        return runCatching {
            preview.surfaceProvider = surfaces
            provider.bindToLifecycle(owner, selector, group)
        }.onSuccess {
            camera = it
            this.preview = preview
            this.capture = capture
        }.onFailure { why ->
            Log.w(TAG, "The camera does not start" + if (live != null) " with live looks" else "", why)
            runCatching { provider.unbind(preview, capture) }
        }.getOrNull()
    }

    private fun newProcessor(): LiveProcessor {
        lateinit var made: LiveProcessor
        made = LiveProcessor(context.assets, newFaceStage, newBackdropStage) { main.post { if (processor === made) rescue() } }
        made.speed = speed
        made.isPlain = isPlain
        made.show(look.first, look.second)
        return made
    }

    /** The live picture stopped. A recording that runs ends here and is kept. */
    fun rescue() {
        if (isClosed || !hasLooks) return
        val how = Rescue.after(drawn, restarts)
        release()
        dropProcessor()
        if (how == Rescue.START_AGAIN) restarts++ else goPlain()
        attempt++
    }

    private fun goPlain() {
        hasLooks = false
        dropProcessor()
    }

    private fun dropProcessor() {
        processor?.close()
        processor = null
    }

    fun retry() {
        status = CameraStatus.STARTING
        attempt++
    }

    private fun watch(camera: Camera, owner: LifecycleOwner) {
        val observer = Observer<CameraState> { state ->
            status = when (state.error?.code) {
                null -> when (state.type) {
                    CameraState.Type.OPEN -> CameraStatus.OPEN
                    // It waits for its turn.
                    CameraState.Type.PENDING_OPEN -> CameraStatus.BUSY
                    else -> CameraStatus.STARTING
                }
                CameraState.ERROR_CAMERA_IN_USE, CameraState.ERROR_MAX_CAMERAS_IN_USE, CameraState.ERROR_OTHER_RECOVERABLE_ERROR ->
                    if (state.type == CameraState.Type.OPEN) CameraStatus.OPEN else CameraStatus.BUSY
                CameraState.ERROR_CAMERA_DISABLED, CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> CameraStatus.BLOCKED
                else -> CameraStatus.BROKEN
            }
        }
        watcher = observer
        watched = camera.cameraInfo.cameraState.also { it.observe(owner, observer) }
    }

    fun zoomTo(ratio: Float) {
        val kept = ratio.coerceIn(zoomRange.start, zoomRange.endInclusive)
        zoom = kept
        runCatching { camera?.cameraControl?.setZoomRatio(kept) }
    }

    /** [share] goes from darkest at 0 to brightest at 1. */
    fun setBrightness(share: Float) {
        val camera = camera ?: return
        val range = camera.cameraInfo.exposureState.exposureCompensationRange
        if (range.lower < range.upper) runCatching {
            camera.cameraControl.setExposureCompensationIndex((range.lower + (range.upper - range.lower) * share).roundToInt())
        }
    }

    fun setLight(isOn: Boolean) {
        if (hasLight) runCatching { camera?.cameraControl?.enableTorch(isOn) }
    }

    fun focus(point: MeteringPoint) {
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
        runCatching { camera?.cameraControl?.startFocusAndMetering(action) }
    }

    /**
     * Records into [file] for at most [longestMs]. False if it did not start. [song] begins as soon as there is a picture in the
     * file: what was recorded until it is heard is cut off afterwards, so that the clip begins exactly with it.
     */
    @SuppressLint("MissingPermission")
    fun record(file: File, hasSound: Boolean, longestMs: Long, song: LiveSong? = null): Boolean {
        val capture = capture
        if (capture == null || !canRecord) {
            song?.end()
            return false
        }
        val clipSpeed = speed
        val times = processor?.times
        times?.restart()
        // The first picture was in the file at each of these moments, less what was recorded since.
        var firstBeforeNs = Long.MAX_VALUE
        val options = FileOutputOptions.Builder(file).setDurationLimitMillis(if (song == null) longestMs else longestMs + BEFORE_SONG_MS).build()
        this.song = song
        recordedMs = 0L
        isSilenced = false
        return runCatching {
            val pending = capture.output.prepareRecording(context, options)
            if (hasSound) pending.withAudioEnabled()
            recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                when (event) {
                    is VideoRecordEvent.Status -> {
                        val recordedNs = event.recordingStats.recordedDurationNanos
                        if (event.recordingStats.numBytesRecorded > 0) {
                            firstBeforeNs = minOf(firstBeforeNs, System.nanoTime() - recordedNs)
                            song?.begin()
                        }
                        val ms = song?.playedMs ?: TimeUnit.NANOSECONDS.toMillis(recordedNs)
                        if (song != null && ms >= longestMs) stop()
                        // The time and the ring do not need every picture.
                        if (ms - recordedMs >= 50L) recordedMs = ms
                        isSilenced = hasSound && event.recordingStats.audioStats.audioState in SILENT
                    }
                    is VideoRecordEvent.Finalize -> {
                        recording = null
                        isRecording = false
                        recordedMs = 0L
                        val take = song?.end().let { heardNs ->
                            if (song == null) null
                            else SongTake(heardNs, times?.taken(SystemClock.elapsedRealtimeNanos() - System.nanoTime()) ?: LongArray(0), firstBeforeNs)
                        }
                        this.song = null
                        isSilenced = false
                        val end = RecordingEnd.of(event.error, event.recordingStats.numBytesRecorded > 0 && file.length() > 0)
                        if (event.hasError()) Log.i(TAG, "The recording ended: $end, ${event.error}", event.cause)
                        onRecorded(Recorded(file.takeIf { end in KEPT && it.length() > 0 }, end, clipSpeed, take, longestMs))
                        if (end !in KEPT) file.delete()
                    }
                    else -> Unit
                }
            }
            isRecording = true
        }.onFailure {
            Log.w(TAG, "The recording does not start", it)
            recording = null
            isRecording = false
            song?.end()
            this.song = null
        }.isSuccess
    }

    /** The clip comes to [onRecorded] a moment later. */
    fun stop() {
        isRecording = false
        recording?.stop()
        song?.end()
    }

    private fun release() {
        stop()
        watcher?.let { watched?.removeObserver(it) }
        watched = null
        watcher = null
        camera = null
        preview?.let { preview -> capture?.let { capture -> runCatching { provider?.unbind(preview, capture) } } }
        preview = null
        capture = null
    }

    /** What is being recorded still comes to [onRecorded]. */
    override fun close() {
        isClosed = true
        release()
        dropProcessor()
    }

    internal companion object {
        /** It works on CameraX's own threads: writing the file on the main thread would hold up the screen and the sound. */
        // The library marks setRequiredFreeStorageBytes as for tests, but it is the only way to say how much room to leave on the phone.
        @SuppressLint("RestrictedApi")
        fun newRecorder(quality: Quality): Recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(quality, FallbackStrategy.higherQualityOrLowerThan(quality)))
            .setRequiredFreeStorageBytes(RecordingRules.FREE_BYTES).build()

        private const val TAG = "TrinityCamera"
        /** More than any phone needs until a song is heard. Bluetooth headphones take the longest. */
        private const val BEFORE_SONG_MS = 3_000L
        private val KEPT = setOf(RecordingEnd.DONE, RecordingEnd.CUT_SHORT, RecordingEnd.STORAGE_FULL)
        private val SILENT = setOf(AudioStats.AUDIO_STATE_SOURCE_SILENCED, AudioStats.AUDIO_STATE_SOURCE_ERROR, AudioStats.AUDIO_STATE_ENCODER_ERROR)
    }
}
