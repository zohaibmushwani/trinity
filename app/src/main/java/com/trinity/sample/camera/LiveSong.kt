package com.trinity.sample.camera

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRouting
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.SoundMixer
import kotlin.concurrent.thread
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The song that plays while one clip is recorded. It is mixed before, so that it can [begin] at once when the first picture is
 * in the file. [end] tells when it was heard. Use it from the main thread.
 *
 * [onLost] is called when it cannot go on as it was: a call, another app, or headphones that came or went. Another way out of
 * the phone also takes another time, so the rest of the clip would not fit any more.
 */
internal class LiveSong private constructor(
    context: Context, private val mixer: SoundMixer, plan: SongPlan, isAloud: Boolean, private val onLost: () -> Unit
) {
    enum class Trouble {
        /** The file of the song is gone or cannot be read. */
        BROKEN,
        /** A call or another app does not give the sound away. */
        BUSY
    }

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val main = Handler(Looper.getMainLooper())
    private val track: AudioTrack
    private val heard = HeardStart(SoundMixer.SAMPLE_RATE)
    private val block = ShortArray(BLOCK * SoundMixer.CHANNELS)
    private var nextFrame = plan.fromMs * SoundMixer.FRAMES_PER_MS
    /** Samples of [block] that still have to be written. */
    private var left = 0
    private var beganNs = 0L
    private var hasEnded = false
    private var firstWayOut: Int? = null
    @Volatile private var isRunning = false

    private val focus = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) lose()
    }
    private val wayOut = AudioRouting.OnRoutingChangedListener { routing ->
        val id = routing.routedDevice?.id ?: return@OnRoutingChangedListener
        val first = firstWayOut
        if (first == null) firstWayOut = id else if (first != id) lose()
    }

    init {
        val smallest = AudioTrack.getMinBufferSize(SoundMixer.SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(SoundMixer.SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()
            )
            // Half a second, because a gap would put the rest out of time. Nothing has to react quickly here.
            .setBufferSizeInBytes(maxOf(smallest, SoundMixer.SAMPLE_RATE * SoundMixer.CHANNELS))
            .build()
        if (!isAloud) track.setVolume(0f)
        // Filled up, so that it is heard soon after it begins.
        for (i in 0..track.bufferSizeInFrames / BLOCK) if (write(AudioTrack.WRITE_NON_BLOCKING) <= 0 || left > 0) break
    }

    /** Returns how much was written, or less than 0 if the sound is broken. */
    private fun write(mode: Int): Int {
        if (left == 0) {
            mixer.render(nextFrame, block, BLOCK)
            nextFrame += BLOCK
            left = block.size
        }
        return track.write(block, block.size - left, left, mode).also { if (it > 0) left -= it }
    }

    fun begin() {
        if (beganNs != 0L || hasEnded) return
        beganNs = System.nanoTime()
        isRunning = true
        track.addOnRoutingChangedListener(wayOut, main)
        thread(name = "TrinitySong", priority = Thread.MAX_PRIORITY) { play() }
    }

    private fun play() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val report = AudioTimestamp()
        val isWhole = runCatching {
            track.play()
            while (isRunning) {
                if (write(AudioTrack.WRITE_BLOCKING) < 0) return@runCatching false
                if (track.getTimestamp(report)) heard.add(report.nanoTime, report.framePosition)
            }
            true
        }.getOrDefault(false)
        if (!isWhole && isRunning) main.post(::lose)
        synchronized(track) { track.release() }
        mixer.close()
    }

    /** When the first moment was heard. Until the phone can say it, when it was asked for has to do. */
    private val startNs: Long? get() = heard.atNs ?: beganNs.takeIf { it != 0L }

    /** How long the song has been heard, in the time of the recording. */
    val playedMs: Long get() = startNs?.let { ((System.nanoTime() - it) / 1_000_000).coerceAtLeast(0L) } ?: 0L

    private fun lose() {
        if (!hasEnded) onLost()
    }

    /** Returns when the first moment was heard, or null if it never was. */
    fun end(): Long? {
        if (hasEnded) return startNs
        hasEnded = true
        if (heard.atNs == null && beganNs != 0L) Log.i("TrinityCamera", "The phone does not say when sound is heard")
        @Suppress("DEPRECATION")
        audio.abandonAudioFocus(focus)
        track.removeOnRoutingChangedListener(wayOut)
        if (isRunning) {
            isRunning = false
            synchronized(track) { if (track.state == AudioTrack.STATE_INITIALIZED) runCatching { track.pause(); track.flush() } }
        } else if (beganNs == 0L) {
            track.release()
            mixer.close()
        }
        return startNs
    }

    private fun askForSound(): Boolean {
        @Suppress("DEPRECATION")
        return audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    companion object {
        private const val BLOCK = 960

        /** [isAloud] false plays it without a sound, but in the same time. Exactly one of the two results is there. */
        suspend fun open(context: Context, cache: PcmCache, plan: SongPlan, isAloud: Boolean, onLost: () -> Unit): Pair<LiveSong?, Trouble?> {
            var made: LiveSong? = null
            try {
                made = withContext(Dispatchers.IO) {
                    val pcm = plan.clips.map { it.path }.distinct().associateWith { cache.pcm(it) ?: return@withContext null }
                    val mixer = SoundMixer()
                    runCatching {
                        check(mixer.setClips(plan.clips, pcm) == 0) { "The song is gone" }
                        LiveSong(context, mixer, plan, isAloud, onLost)
                    }.onFailure {
                        Log.w("TrinityCamera", "The song cannot be played", it)
                        mixer.close()
                    }.getOrNull().also { made = it }
                }
            } catch (stopped: CancellationException) {
                // The person did not wait for it.
                made?.end()
                throw stopped
            }
            val song = made ?: return null to Trouble.BROKEN
            if (song.askForSound()) return song to null
            song.end()
            return null to Trouble.BUSY
        }
    }
}
