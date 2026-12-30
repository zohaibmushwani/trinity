package com.trinity.sample.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaRecorder
import com.trinity.sample.engine.Waveform
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Records a voice as a WAV file. It reads the microphone itself, because then it is known when the
 * first sample was heard, which puts the voice exactly where the picture was.
 * The caller makes sure that RECORD_AUDIO is granted.
 */
class VoiceoverRecorder(private val context: Context) {
    /** [firstFrameNs] is when the first sample was heard, on the clock of [System.nanoTime]. */
    class Take(val file: File, val firstFrameNs: Long, val lengthMs: Long)

    private class Running(val microphone: AudioRecord, val file: File) {
        @Volatile var stopped = false
        @Volatile var frames = 0L
        @Volatile var firstFrameNs = 0L
        lateinit var thread: Thread
    }

    private var running: Running? = null
    val isRecording: Boolean get() = running != null

    /** [onLevel] gets the loudness 20 times a second, on another thread. */
    @SuppressLint("MissingPermission")
    fun start(onLevel: (Float) -> Unit): Result<Unit> = runCatching {
        check(running == null) { "Already recording" }
        val smallest = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        check(smallest > 0) { "No microphone" }
        val microphone = AudioRecord(
            MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(smallest * 2, WINDOW * 2 * 8)
        )
        val file = File(MediaUtils.mediaDir(context), "vo_${UUID.randomUUID()}.wav")
        val now = Running(microphone, file)
        try {
            check(microphone.state == AudioRecord.STATE_INITIALIZED) { "The microphone is busy" }
            microphone.startRecording()
            check(microphone.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "The microphone is busy" }
        } catch (e: IllegalStateException) {
            microphone.release()
            throw e
        }
        now.thread = thread(name = "TrinityVoice", priority = Thread.MAX_PRIORITY) { record(now, onLevel) }
        running = now
    }

    private fun record(now: Running, onLevel: (Float) -> Unit) {
        val samples = ShortArray(WINDOW)
        val bytes = ByteBuffer.allocate(WINDOW * 2).order(ByteOrder.LITTLE_ENDIAN)
        val timestamp = AudioTimestamp()
        runCatching {
            RandomAccessFile(now.file, "rw").use { out ->
                out.write(wavHeader(0))
                try {
                    while (!now.stopped) {
                        val n = now.microphone.read(samples, 0, WINDOW)
                        if (n <= 0) break
                        // Until the phone can say when a sample was heard, the time of arrival has to do.
                        val exact = now.microphone.getTimestamp(timestamp, AudioTimestamp.TIMEBASE_MONOTONIC) == AudioRecord.SUCCESS
                        if (exact) now.firstFrameNs = timestamp.nanoTime - timestamp.framePosition * 1_000_000_000 / RATE
                        else if (now.frames == 0L) now.firstFrameNs = System.nanoTime() - n * 1_000_000_000L / RATE
                        bytes.clear()
                        bytes.asShortBuffer().put(samples, 0, n)
                        out.write(bytes.array(), 0, n * 2)
                        now.frames += n
                        onLevel(Waveform.level(samples, n))
                    }
                } finally {
                    // Also after a full disk: what was said so far is kept.
                    out.seek(0)
                    out.write(wavHeader(now.frames * 2))
                }
            }
        }
        runCatching { now.microphone.stop() }
        now.microphone.release()
    }

    /** Ends the recording. Null when nothing was recorded. */
    suspend fun stop(): Take? {
        val now = running ?: return null
        running = null
        now.stopped = true
        return withContext(Dispatchers.IO) {
            now.thread.join(2_000)
            val length = now.frames * 1000 / RATE
            if (length >= SHORTEST_MS) Take(now.file, now.firstFrameNs, length) else {
                now.file.delete()
                null
            }
        }
    }

    fun cancel() {
        val now = running ?: return
        running = null
        now.stopped = true
        thread {
            now.thread.join(2_000)
            now.file.delete()
        }
    }

    companion object {
        const val RATE = 48_000
        /** One window of [Waveform], in samples of one channel. */
        private const val WINDOW = RATE / Waveform.PER_SECOND
        private const val SHORTEST_MS = 300L

        /** The 44 bytes before the sound in a WAV file: one channel, 16 bits. */
        internal fun wavHeader(dataBytes: Long): ByteArray = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt((36 + dataBytes).toInt()).put("WAVE".toByteArray())
            put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
            put("data".toByteArray()).putInt(dataBytes.toInt())
        }.array()
    }
}
