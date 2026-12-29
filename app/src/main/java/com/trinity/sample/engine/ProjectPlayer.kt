package com.trinity.sample.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.Surface
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import kotlin.concurrent.thread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Plays a project: every video, picture, title and sound. The project may change while it
 * plays. All public functions can be called from the main thread and return at once.
 */
class ProjectPlayer(context: Context, private val pcmCache: PcmCache) : AutoCloseable {
    private val assets = context.applicationContext.assets
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val videoThread = HandlerThread("TrinityPreview").apply { start() }
    private val video = Handler(videoThread.looper)
    private val mixer = SoundMixer()

    private val _positionMs = MutableStateFlow(0L)
    private val _isPlaying = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)
    val positionMs: StateFlow<Long> = _positionMs
    val isPlaying: StateFlow<Boolean> = _isPlaying
    /** Set when the preview cannot be drawn at all. */
    val error: StateFlow<String?> = _error

    private var sound: Playback? = null
    private var soundJob: Job? = null
    private var pcm = emptyMap<String, String>()
    private var mixClips = emptyList<MixClip>()
    private var closed = false
    private var restMs = 0L

    // Used on the video thread only.
    private var egl: EglCore? = null
    private var renderer: FrameRenderer? = null
    private var width = 0
    private var height = 0
    private var drawQueued = false

    @Volatile private var scene = Scene(EditorSnapshot(), emptyList())
    @Volatile private var clock: Playback? = null
    /** Where [playPart] ends. */
    @Volatile private var stopAtMs = Long.MAX_VALUE

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val playing = clock ?: return
            val at = playing.positionMs()
            if (at >= minOf(stopAtMs, scene.durationMs)) {
                scope.launch { finish(playing) }
                return
            }
            _positionMs.value = at.toLong()
            render(at, PLAY_WAIT_MS)
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun setProject(project: EditorSnapshot, filters: List<FilterPreset>) {
        if (closed) return
        scene = Scene(project, filters)
        val clips = project.mixClips()
        if (clips != mixClips) {
            mixClips = clips
            mixer.setClips(clips, pcm)
            loadSound()
        }
        if (_positionMs.value > scene.durationMs) _positionMs.value = scene.durationMs
        if (clock == null) queueDraw()
    }

    private fun loadSound() {
        soundJob?.cancel()
        soundJob = scope.launch {
            for (path in mixClips.map { it.path }.distinct()) {
                if (path in pcm) continue
                val decoded = pcmCache.pcm(path) ?: continue
                pcm = pcm + (path to decoded)
                mixer.setClips(mixClips, pcm)
            }
        }
    }

    /** Plays only a part, and then rests at [restMs]. */
    fun playPart(fromMs: Long, toMs: Long, restMs: Long) {
        pause()
        seekTo(fromMs)
        play()
        if (clock == null) return
        stopAtMs = toMs
        this.restMs = restMs
    }

    /** [silent] shows the video without its sound, for recording a voice to it. */
    fun play(silent: Boolean = false) {
        if (closed || clock != null || scene.durationMs <= 0) return
        val from = _positionMs.value.takeIf { it < scene.durationMs - 50 } ?: 0L
        @Suppress("DEPRECATION")
        audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        val playback = Playback(mixer, from, silent)
        sound = playback
        clock = playback
        _isPlaying.value = true
        video.post { Choreographer.getInstance().postFrameCallback(frame) }
    }

    fun pause() {
        val playback = sound ?: return
        clock = null
        sound = null
        stopAtMs = Long.MAX_VALUE
        _positionMs.value = playback.positionMs().toLong().coerceIn(0L, scene.durationMs)
        playback.stop()
        _isPlaying.value = false
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(focusListener)
        queueDraw()
    }

    private fun finish(playback: Playback) {
        if (sound !== playback) return
        val isPart = stopAtMs < scene.durationMs
        pause()
        if (isPart) seekTo(restMs) else _positionMs.value = scene.durationMs
    }

    fun seekTo(ms: Long) {
        if (closed) return
        val wasPlaying = clock != null
        if (wasPlaying) pause()
        _positionMs.value = ms.coerceIn(0L, scene.durationMs)
        if (wasPlaying) play() else queueDraw()
    }

    /** Null when the view goes away. Waits until the old surface is no longer used. */
    fun setSurface(surface: Surface?, width: Int, height: Int) {
        if (closed) return
        val done = java.util.concurrent.CountDownLatch(1)
        video.post {
            runCatching {
                this.width = width
                this.height = height
                if (surface != null && egl == null) egl = EglCore()
                egl?.setWindow(surface)
                if (surface == null) {
                    // Frees the video decoders, which saving a video needs.
                    renderer?.close()
                    renderer = null
                }
                if (surface != null && renderer == null) renderer = FrameRenderer(assets)
            }.onFailure { _error.value = it.message ?: it.javaClass.simpleName }
            done.countDown()
            if (surface != null) render(_positionMs.value.toDouble(), SEEK_WAIT_MS)
        }
        if (surface == null) done.await(1, java.util.concurrent.TimeUnit.SECONDS)
    }

    private fun queueDraw() {
        video.post {
            if (drawQueued) return@post
            drawQueued = true
            // Behind other waiting work, so a fast scrub draws only the newest position.
            video.post {
                drawQueued = false
                if (clock == null) render(_positionMs.value.toDouble(), SEEK_WAIT_MS)
            }
        }
    }

    private fun render(atMs: Double, waitMs: Long) {
        val target = egl?.takeIf { it.hasWindow } ?: return
        val drawer = renderer ?: return
        runCatching {
            val complete = drawer.draw(scene, atMs, width, height, waitMs)
            target.swap()
            if (!complete && clock == null) video.postDelayed({ queueDraw() }, 50)
        }.onFailure { _error.value = it.message ?: it.javaClass.simpleName }
    }

    override fun close() {
        if (closed) return
        pause()
        closed = true
        scope.cancel()
        mixer.close()
        video.post {
            renderer?.close()
            renderer = null
            egl?.close()
            egl = null
            videoThread.quitSafely()
        }
    }

    /** Sound for one run of playing. It is also the clock that the picture follows. */
    private class Playback(private val mixer: SoundMixer, private val fromMs: Long, silent: Boolean) {
        @Volatile private var running = true
        private val track: AudioTrack
        private val startedNs = System.nanoTime()
        private var lastFrames = 0L

        init {
            val smallest = AudioTrack.getMinBufferSize(
                SoundMixer.SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT
            )
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build()
                )
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(SoundMixer.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()
                )
                .setBufferSizeInBytes(maxOf(smallest, BLOCK * 4 * 4))
                .build()
            // The speaker would be heard by the microphone.
            if (silent) track.setVolume(0f)
            thread(name = "TrinitySound", priority = Thread.MAX_PRIORITY) { run() }
        }

        private fun run() {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
            val block = ShortArray(BLOCK * SoundMixer.CHANNELS)
            var at = fromMs * SoundMixer.FRAMES_PER_MS
            runCatching {
                track.play()
                while (running) {
                    mixer.render(at, block, BLOCK)
                    if (track.write(block, 0, block.size) < 0) break
                    at += BLOCK
                }
            }
            synchronized(track) { track.release() }
        }

        @Synchronized
        fun positionMs(): Double {
            val frames = synchronized(track) {
                if (running && track.state == AudioTrack.STATE_INITIALIZED) {
                    track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                } else lastFrames
            }
            lastFrames = maxOf(lastFrames, frames)
            // Without working sound output the picture still has to move.
            val waitedMs = (System.nanoTime() - startedNs) / 1e6
            if (lastFrames == 0L && waitedMs > NO_SOUND_MS && running) return fromMs + waitedMs - NO_SOUND_MS
            return fromMs + lastFrames.toDouble() / SoundMixer.FRAMES_PER_MS
        }

        fun stop() {
            running = false
            synchronized(track) {
                if (track.state == AudioTrack.STATE_INITIALIZED) runCatching { track.pause(); track.flush() }
            }
        }
    }

    private companion object {
        const val PLAY_WAIT_MS = 12L
        const val SEEK_WAIT_MS = 400L
        const val BLOCK = 960
        const val NO_SOUND_MS = 1_000.0
    }
}
