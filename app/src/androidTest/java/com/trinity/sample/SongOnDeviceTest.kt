package com.trinity.sample

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.ImageReader
import android.media.MediaMetadataRetriever
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trinity.sample.camera.CameraSession
import com.trinity.sample.camera.CameraSetup
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FaceStage
import com.trinity.sample.camera.FrameTimes
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.camera.LiveSong
import com.trinity.sample.camera.Recorded
import com.trinity.sample.camera.RecordingEnd
import com.trinity.sample.camera.SongPlan
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.SoundMixer
import com.trinity.sample.engine.mixClips
import java.io.File
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.FutureTask
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records to a song and checks that the clip begins where the song was heard. Every picture shows in black and white bars when
 * it was taken, so the file itself says so. When the song was heard is what the phone reports: on an emulator, which has
 * no speaker, that is a clock and not a sound, so the way through a real speaker or headphone is not tested here.
 */
@RunWith(AndroidJUnit4::class)
class SongOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val dir = File(context.cacheDir, "song_test")
    private val cache = PcmCache(context)
    private val toClose = mutableListOf<() -> Unit>()
    private lateinit var song: SoundItem

    @Before
    fun makeSong() {
        dir.deleteRecursively()
        dir.mkdirs()
        // A short tone at every half second.
        val file = File(dir, "song.wav")
        val samples = ShortArray(SECONDS * RATE) { i -> if (i % (RATE / 2) < TONE) (12_000 * sin(2 * PI * 440 * i / RATE)).toInt().toShort() else 0 }
        val bytes = ByteBuffer.allocate(44 + samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(36 + samples.size * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(samples.size * 2)
        bytes.asShortBuffer().put(samples)
        file.writeBytes(bytes.array())
        song = SoundItem(id = "song", path = file.path, sourceDurationMs = SECONDS * 1000L, trimStartMs = 2_000L, trimEndMs = SECONDS * 1000L)
    }

    @After
    fun clear() {
        toClose.asReversed().forEach { it() }
        dir.deleteRecursively()
    }

    /** It has no real sound output and takes seconds to start one. */
    private val isEmulator = android.os.Build.HARDWARE in setOf("ranchu", "goldfish")

    private fun project(usedMs: Long) =
        EditorSnapshot(clips = if (usedMs > 0) listOf(MediaClip(path = "/none", durationMs = usedMs, isMuted = true)) else emptyList(), sounds = listOf(song))

    // --- The pace ---

    /** Each tone must be heard, while recording, at the moment that the editor later plays it with that picture. */
    @Test
    fun theSongFitsTheSpeedOfTheClip() {
        val pcm = mapOf(song.path to runBlocking { cache.pcm(song.path) }!!)
        val inEditor = tones(project(3_300L).mixClips(), pcm, 3_300L, 4_000L)
        assertTrue("there is something to compare: $inEditor", inEditor.size >= 7)
        for (speed in listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 4f)) {
            val plan = SongPlan.of(project(3_300L), speed, 30_000L)!!
            val whileRecording = tones(plan.clips, pcm, plan.fromMs, (4_000 * speed).toLong()).map { it / speed }
            Log.i(TAG, "$speed: $whileRecording, in the editor $inEditor")
            assertEquals("tones at $speed", inEditor.size, whileRecording.size)
            val most = inEditor.zip(whileRecording) { a, b -> abs(a - b) }.max()
            assertTrue("at $speed the song is $most ms out", most < if (speed == 1f) 2.0 else 35.0)
        }
    }

    /** Where tones begin, in milliseconds. */
    private fun tones(clips: List<com.trinity.sample.engine.MixClip>, pcm: Map<String, String>, fromMs: Long, lengthMs: Long): List<Double> = SoundMixer().use { mixer ->
        assertEquals(0, mixer.setClips(clips, pcm))
        val out = ShortArray((lengthMs * SoundMixer.FRAMES_PER_MS).toInt() * SoundMixer.CHANNELS)
        val block = ShortArray(960 * SoundMixer.CHANNELS)
        for (at in 0 until out.size / block.size) {
            mixer.render(fromMs * SoundMixer.FRAMES_PER_MS + at * 960L, block, 960)
            block.copyInto(out, at * block.size)
        }
        var quiet = 0
        buildList {
            for (i in out.indices step SoundMixer.CHANNELS) {
                if (abs(out[i].toInt()) < 3_000) quiet++ else {
                    // Longer than any gap inside a tone.
                    if (quiet > 480 * 2) add(i / SoundMixer.CHANNELS / 48.0)
                    quiet = 0
                }
            }
        }
    }

    // --- The camera ---

    @Test
    fun aClipBeginsWhereTheSongWasHeard() = record(0L, 1f)

    @Test
    fun theNextClipGoesOnInTheSong() = record(3_300L, 2f)

    private fun record(usedMs: Long, speed: Float) {
        val screen = Screen()
        main { screen.session.speed = speed }
        val plan = SongPlan.of(project(usedMs), speed, 30_000L)!!
        val file = File(dir, "clip.mp4")
        val recorded = record(screen, plan, file) { screen.session.recordedMs >= 3_000L }
        assertEquals(RecordingEnd.DONE, recorded.end)
        val take = recorded.song!!
        val heardNs = take.heardAtNs!!
        val fileUs = MediaUtils.pictureTimes(file, 90)
        assertNotNull("the first picture is found by its time: ${fileUs.take(8)} in ${take.sentNs.take(20)}", FrameTimes.firstOf(fileUs, take.sentNs))
        val whole = MediaUtils.inspectVideoFile(file.path, "Clip", isFromCamera = true, speed = speed)!!
        val clip = take.place(whole, fileUs, recorded.longestMs)!!
        Log.i(TAG, "used $usedMs at $speed: ${clip.trimStartMs} ms before the song, ${clip.effectiveDurationMs} ms on the timeline")
        assertTrue("the song is heard soon: ${clip.trimStartMs}", clip.trimStartMs < if (isEmulator) 30_000L else 1_500L)

        val asleepNs = SystemClock.elapsedRealtimeNanos() - System.nanoTime()
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(file.path)
            val wrong = mutableListOf<Double>()
            for (at in fileUs.indices.filter { fileUs[it] / 1000 >= clip.trimStartMs }.filterIndexed { i, _ -> i % 7 == 0 }.take(6)) {
                val picture = reader.getFrameAtTime(fileUs[at] + 1, MediaMetadataRetriever.OPTION_CLOSEST) ?: continue
                // From where the clip begins to this picture, by the file and by the clocks.
                val inFile = fileUs[at] / 1000.0 - clip.trimStartMs
                val taken = readTime(picture)
                val inLife = listOf(0L, asleepNs / 1_000_000).map { asleep -> (taken - asleep - heardNs / 1_000_000).mod(WRAP_MS).let { if (it > WRAP_MS / 2) it - WRAP_MS else it } }
                    .minBy { abs(it - inFile) }
                wrong += inLife - inFile
            }
            Log.i(TAG, "picture and song are apart by $wrong ms")
            assertTrue("enough pictures could be read", wrong.size >= 3)
            assertTrue("picture and song are apart by $wrong ms", wrong.all { abs(it) <= 4.0 })
        } finally {
            reader.release()
        }
    }

    @Test
    fun itEndsByItselfWhenTheVideoIsFull() {
        val screen = Screen()
        val plan = SongPlan.of(project(0L), 1f, 1_500L)!!
        val file = File(dir, "full.mp4")
        val recorded = record(screen, plan, file, 1_500L) { !screen.session.isRecording }
        assumeTrue("the emulator took too long to start the song", !isEmulator || recorded.song!!.heardAtNs != null)
        val whole = MediaUtils.inspectVideoFile(file.path, "Clip", isFromCamera = true)!!
        val clip = recorded.song!!.place(whole, MediaUtils.pictureTimes(file, 90), recorded.longestMs)!!
        assertTrue("${clip.effectiveDurationMs} ms", clip.effectiveDurationMs in 1_300L..1_500L)
    }

    @Test
    fun aSongThatIsGoneSaysSo() {
        File(song.path).delete()
        val (made, trouble) = main { SongPlan.of(project(0L), 1f, 30_000L)!! }.let { open(it) {} }
        assertNull(made)
        assertEquals(LiveSong.Trouble.BROKEN, trouble)
    }

    private fun open(plan: SongPlan, onLost: () -> Unit) = runBlocking { LiveSong.open(context, cache, plan, true, onLost) }

    private fun record(screen: Screen, plan: SongPlan, file: File, longestMs: Long = 20_000L, until: () -> Boolean): Recorded {
        val (song, trouble) = open(plan) { Log.i(TAG, "The song was lost") }
        assertNull("the emulator plays sound", trouble)
        assertTrue(main { screen.session.record(file, false, longestMs, song) })
        waitFor("the recording", until)
        main { screen.session.stop() }
        return screen.recorded.poll(WAIT_S, TimeUnit.SECONDS) ?: throw AssertionError("the clip never came")
    }

    /** Draws the time of the picture as [BITS] bars, the highest bit on the left. */
    private fun clockStage(): FaceStage = Proxy.newProxyInstance(FaceStage::class.java.classLoader, arrayOf(FaceStage::class.java)) { _, method, values ->
        if (method.name != "draw") return@newProxyInstance null
        val width = values!![1] as Int
        val height = values[2] as Int
        val ms = (values[3] as Long) / 1_000_000 % WRAP_MS
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, values.last() as Int)
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
        for (bit in 0 until BITS) {
            val light = if (ms shr (BITS - 1 - bit) and 1L == 1L) 1f else 0f
            GLES20.glScissor(width * bit / BITS, 0, width / BITS + 1, height)
            GLES20.glClearColor(light, light, light, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        }
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        true
    } as FaceStage

    private fun readTime(picture: Bitmap): Long = (0 until BITS).fold(0L) { time, bit ->
        time * 2 + if (Color.green(picture.getPixel((picture.width * (bit + 0.5) / BITS).toInt(), picture.height / 2)) > 127) 1 else 0
    }

    private inner class Screen : LifecycleOwner {
        val recorded = LinkedBlockingQueue<Recorded>()
        private val life = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = life
        val session: CameraSession
        private val drain = Handler(HandlerThread("PreviewTest").also { made -> made.start(); toClose += { made.quitSafely() } }.looper)

        init {
            val answer = instrumentation.uiAutomation.executeShellCommand("pm grant ${context.packageName} ${Manifest.permission.CAMERA}")
            ParcelFileDescriptor.AutoCloseInputStream(answer).use { it.readBytes() }
            val provider = ProcessCameraProvider.getInstance(context).get(WAIT_S, TimeUnit.SECONDS)
            assumeTrue("this device has no camera", provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA))
            session = main { CameraSession(context, ::clockStage) { recorded += it } }
            main {
                session.show(LiveLook(faces = FaceLook(smooth = 0.5f)), null)
                life.currentState = Lifecycle.State.RESUMED
                session.bind(this, { request ->
                    val reader = ImageReader.newInstance(request.resolution.width, request.resolution.height, PixelFormat.RGBA_8888, 3)
                    reader.setOnImageAvailableListener({ from -> runCatching { from.acquireLatestImage()?.close() } }, drain)
                    request.provideSurface(reader.surface, ContextCompat.getMainExecutor(context)) { drain.post { reader.close() } }
                }, CameraSetup(false, 540, 9f / 16f, Surface.ROTATION_0))
            }
            toClose += {
                main {
                    session.close()
                    life.currentState = Lifecycle.State.DESTROYED
                }
            }
            waitFor("the camera opens") { session.canRecord && session.drawn > 5 }
        }
    }

    private fun <T> main(work: () -> T): T {
        val task = FutureTask(work)
        instrumentation.runOnMainSync(task)
        return task.get()
    }

    private fun waitFor(what: String, isTrue: () -> Boolean) {
        val until = SystemClock.uptimeMillis() + WAIT_S * 1000
        while (!main(isTrue)) {
            if (SystemClock.uptimeMillis() > until) throw AssertionError("waited too long: $what")
            SystemClock.sleep(50)
        }
    }

    private companion object {
        const val TAG = "SongOnDeviceTest"
        const val RATE = 48_000
        const val SECONDS = 40
        /** Samples of one tone. */
        const val TONE = 4_800
        const val WAIT_S = 90L
        const val BITS = 14
        const val WRAP_MS = 1L shl BITS
    }
}
