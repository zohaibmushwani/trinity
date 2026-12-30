package com.trinity.sample.engine

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.trinity.sample.data.repository.SoundSource
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What came of reading the sound of a media file. */
sealed interface DecodedSound {
    /** Raw sound in the file at [path]. */
    data class Ready(val path: String) : DecodedSound
    /** The file was read, and there is nothing to hear in it. */
    data object None : DecodedSound
    /** There may be sound, but it could not be read, or the phone is full. */
    data class Failed(val isPhoneFull: Boolean) : DecodedSound
}

/**
 * Decoded sound of media files, kept on disk as raw 48 kHz stereo so that the mixer can read
 * any part at once. The files can be made again, so they live in the cache folder.
 */
class PcmCache(private val context: Context, private val mostBytes: Long = 800L * 1024 * 1024) {
    private val dir = File(context.cacheDir, "pcm")
    private val lock = Mutex()
    /** Media files whose sound must stay, and for how many users. */
    private val held = HashMap<String, Int>()

    /** Lets a test do without the decoders of a phone. */
    internal var decoder: suspend (SoundSource, OutputStream) -> Unit = ::decode

    /** Path of the decoded sound, or null if the file has no sound that can be read. */
    suspend fun pcm(mediaPath: String): String? = (sound(mediaPath) as? DecodedSound.Ready)?.path

    /** Until this is closed, the sound of these files is not deleted to make room for others. */
    fun hold(mediaPaths: Collection<String>): AutoCloseable {
        val paths = mediaPaths.toSet()
        synchronized(held) { paths.forEach { held[it] = (held[it] ?: 0) + 1 } }
        return AutoCloseable {
            synchronized(held) {
                paths.forEach { path -> held[path]?.let { if (it > 1) held[path] = it - 1 else held -= path } }
            }
        }
    }

    /** Free space that [sound] needs for a file of this length. Nothing if it is decoded already or has no sound. */
    suspend fun spaceNeeded(mediaPath: String, durationMs: Long): Long = withContext(Dispatchers.IO) {
        if (fileFor(File(mediaPath)).exists() || !mayHaveSound(mediaPath)) 0L else SizeEstimate.decodedSound(durationMs)
    }

    private fun mayHaveSound(mediaPath: String): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(mediaPath)
            extractor.findSound() != null
        } catch (_: Exception) {
            true
        } finally {
            extractor.release()
        }
    }

    private fun fileFor(media: File) =
        File(dir, "v3_${media.path.hashCode().toUInt().toString(16)}_${media.length()}_${media.lastModified()}.pcm")

    /** Decodes the sound of a file, unless that was done before. */
    suspend fun sound(mediaPath: String): DecodedSound = withContext(Dispatchers.IO) {
        val media = File(mediaPath)
        if (!media.exists()) return@withContext DecodedSound.Failed(isPhoneFull = false)
        val out = fileFor(media)
        // One at a time: phones have few decoders and the video needs them too.
        lock.withLock {
            if (!out.exists()) {
                dir.mkdirs()
                makeRoom()
                val part = File(dir, "${out.nameWithoutExtension}.part")
                try {
                    part.outputStream().buffered(1 shl 16).use { decoder(SoundSource.Stored(mediaPath), it) }
                    if (!part.renameTo(out)) throw IOException("Could not store decoded sound")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext DecodedSound.Failed(isPhoneFull = "No space left" in e.message.orEmpty())
                } finally {
                    part.delete()
                }
            }
            out.setLastModified(System.currentTimeMillis())
        }
        if (out.length() > 0) DecodedSound.Ready(out.path) else DecodedSound.None
    }

    /** Beats of a song in milliseconds. See [BeatFinder]. */
    suspend fun beats(mediaPath: String): List<Long> = withContext(Dispatchers.Default) {
        val path = pcm(mediaPath) ?: return@withContext emptyList()
        File(path).inputStream().buffered(1 shl 16).use { input -> BeatFinder.find(input) { ensureActive() } }
    }

    /** Loudness of the whole file for drawing it. See [Waveform]. */
    suspend fun levels(mediaPath: String): List<Float> = withContext(Dispatchers.IO) {
        val path = pcm(mediaPath) ?: return@withContext emptyList()
        val meter = LevelMeter { }
        val buffer = ByteArray(1 shl 16)
        File(path).inputStream().use { input ->
            while (true) {
                coroutineContext.ensureActive()
                val n = input.read(buffer)
                if (n < 0) break
                meter.write(buffer, 0, n)
            }
        }
        meter.finish()
    }

    /** The same for a sound that is only listened to. It writes nothing, and tells [onPart] what it has so far. */
    suspend fun levels(source: SoundSource, onPart: (List<Float>) -> Unit): List<Float> = withContext(Dispatchers.IO) {
        val meter = LevelMeter(onPart)
        runCatching { decode(source, meter) }.onFailure { if (it is CancellationException) throw it }
        meter.finish()
    }

    /** Takes sound in pieces of any size and keeps only its loudness. */
    internal class LevelMeter(private val onPart: (List<Float>) -> Unit) : OutputStream() {
        private val bytes = ByteArray(Waveform.WINDOW_FRAMES * SoundMixer.CHANNELS * 2)
        private val samples = ShortArray(bytes.size / 2)
        private val levels = mutableListOf<Float>()
        private var filled = 0

        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

        override fun write(b: ByteArray, off: Int, len: Int) {
            var at = off
            while (at < off + len) {
                val n = minOf(bytes.size - filled, off + len - at)
                System.arraycopy(b, at, bytes, filled, n)
                filled += n
                at += n
                if (filled < bytes.size) return
                add()
                if (levels.size % (Waveform.PER_SECOND * 10) == 0) onPart(levels.toList())
            }
        }

        fun finish(): List<Float> {
            if (filled > 0) add()
            return levels
        }

        private fun add() {
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
            levels += Waveform.level(samples, filled / 2)
            filled = 0
        }
    }

    private fun makeRoom() {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        val needed = synchronized(held) { held.keys.map { fileFor(File(it)) }.toSet() }
        var used = 0L
        files.forEach {
            used += it.length()
            // Deleting a file the mixer has open is safe: it keeps its view of the data.
            if (used > mostBytes && it !in needed) it.delete()
        }
    }

    private suspend fun decode(source: SoundSource, out: OutputStream) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            source.openIn(context, extractor)
            val track = extractor.findSound() ?: return
            extractor.selectTrack(track)
            val firstSampleUs = extractor.sampleTime
            val format = extractor.getTrackFormat(track)
            if (format.containsKey(ENCODER_DELAY) && format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                val delay = SoundDelay.fileDelay(format.getInteger(ENCODER_DELAY), format.getInteger(MediaFormat.KEY_SAMPLE_RATE))
                format.setInteger(ENCODER_DELAY, delay)
            }
            codec = Decoders.open(format, null)
            val info = MediaCodec.BufferInfo()
            var resampler: Resampler? = null
            var channels = 2
            var isFloat = false
            var inputDone = false
            while (true) {
                coroutineContext.ensureActive()
                if (!inputDone) inputDone = codec.feed(extractor, 10_000) == Fed.ENDED
                val index = codec.dequeueOutputBuffer(info, 10_000)
                if (index < 0) continue
                if (info.size > 0) {
                    var converter = resampler
                    if (converter == null) {
                        val actual = codec.outputFormat
                        channels = actual.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        isFloat = actual.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            actual.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        converter = Resampler(actual.getInteger(MediaFormat.KEY_SAMPLE_RATE), channels)
                        resampler = converter
                        // Sound that starts later than the picture must stay later. Older phones add the
                        // delay of the encoder, already cut off here, to the time of the first buffer.
                        val startUs = minOf(info.presentationTimeUs, firstSampleUs)
                        val silent = (startUs.coerceIn(0, 10_000_000) * SoundMixer.SAMPLE_RATE / 1_000_000).toInt()
                        out.write(ByteArray(silent * SoundMixer.CHANNELS * 2))
                    }
                    val buffer = codec.getOutputBuffer(index)!!
                    buffer.position(info.offset).limit(info.offset + info.size)
                    val samples = readSamples(buffer.order(ByteOrder.nativeOrder()), isFloat)
                    out.writeSamples(converter.process(samples, samples.size / channels))
                }
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            resampler?.let { out.writeSamples(it.finish()) }
        } finally {
            codec?.release()
            extractor.release()
        }
    }

    private fun readSamples(buffer: ByteBuffer, isFloat: Boolean): ShortArray {
        if (!isFloat) return ShortArray(buffer.remaining() / 2).also { buffer.asShortBuffer().get(it) }
        val floats = buffer.asFloatBuffer()
        return ShortArray(floats.remaining()) { (floats.get(it).coerceIn(-1f, 1f) * 32767).toInt().toShort() }
    }

    private fun OutputStream.writeSamples(samples: ShortArray) {
        val bytes = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bytes.asShortBuffer().put(samples)
        write(bytes.array())
    }

    private companion object {
        /** MediaFormat.KEY_ENCODER_DELAY, which has a name only since Android 11. */
        const val ENCODER_DELAY = "encoder-delay"
    }
}

internal enum class Fed { NO_ROOM, SENT, ENDED }

/** Moves one sample from the file to the decoder. */
internal fun MediaCodec.feed(extractor: MediaExtractor, waitUs: Long): Fed {
    val index = dequeueInputBuffer(waitUs)
    if (index < 0) return Fed.NO_ROOM
    val size = extractor.readSampleData(getInputBuffer(index)!!, 0)
    if (size < 0) {
        queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        return Fed.ENDED
    }
    queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
    extractor.advance()
    return Fed.SENT
}
