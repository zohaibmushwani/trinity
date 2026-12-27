package com.trinity.sample.engine

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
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

/**
 * Decoded sound of media files, kept on disk as raw 48 kHz stereo so that the mixer can read
 * any part at once. The files can be made again, so they live in the cache folder.
 */
class PcmCache(context: Context) {
    private val dir = File(context.cacheDir, "pcm")
    private val lock = Mutex()

    /** Path of the decoded sound, or null if the file has no sound that can be read. */
    suspend fun pcm(mediaPath: String): String? = withContext(Dispatchers.IO) {
        val media = File(mediaPath)
        if (!media.exists()) return@withContext null
        val key = "v3_${mediaPath.hashCode().toUInt().toString(16)}_${media.length()}_${media.lastModified()}"
        val out = File(dir, "$key.pcm")
        // One at a time: phones have few decoders and the video needs them too.
        lock.withLock {
            if (!out.exists()) {
                dir.mkdirs()
                makeRoom()
                val part = File(dir, "$key.part")
                try {
                    part.outputStream().buffered(1 shl 16).use { decode(mediaPath, it) }
                    if (!part.renameTo(out)) throw IOException("Could not store decoded sound")
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    return@withContext null
                } finally {
                    part.delete()
                }
            }
            out.setLastModified(System.currentTimeMillis())
        }
        if (out.length() > 0) out.path else null
    }

    /** Loudness of the whole file for drawing it. See [Waveform]. */
    suspend fun levels(mediaPath: String): List<Float> = withContext(Dispatchers.IO) {
        val path = pcm(mediaPath) ?: return@withContext emptyList()
        val bytes = ByteArray(Waveform.WINDOW_FRAMES * SoundMixer.CHANNELS * 2)
        val samples = ShortArray(bytes.size / 2)
        val levels = mutableListOf<Float>()
        File(path).inputStream().use { input ->
            while (true) {
                coroutineContext.ensureActive()
                var filled = 0
                while (filled < bytes.size) {
                    val n = input.read(bytes, filled, bytes.size - filled)
                    if (n < 0) break
                    filled += n
                }
                if (filled == 0) break
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
                levels += Waveform.level(samples, filled / 2)
            }
        }
        levels
    }

    private fun makeRoom() {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var used = 0L
        files.forEach {
            used += it.length()
            // Deleting a file the mixer has open is safe: it keeps its view of the data.
            if (used > MAX_BYTES) it.delete()
        }
    }

    private suspend fun decode(path: String, out: OutputStream) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(path)
            val track = extractor.findTrack("audio/") ?: return
            extractor.selectTrack(track)
            val firstSampleUs = extractor.sampleTime
            val format = extractor.getTrackFormat(track)
            if (format.containsKey(ENCODER_DELAY) && format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                val delay = SoundDelay.fileDelay(format.getInteger(ENCODER_DELAY), format.getInteger(MediaFormat.KEY_SAMPLE_RATE))
                format.setInteger(ENCODER_DELAY, delay)
            }
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()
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
        const val MAX_BYTES = 800L * 1024 * 1024
    }
}

internal fun MediaExtractor.findTrack(mimePrefix: String): Int? = (0 until trackCount).firstOrNull {
    getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith(mimePrefix) == true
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
