package com.trinity.sample.data.repository

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Extracts real PCM amplitude peaks from audio files (MP3, M4A, AAC, WAV) via
 * MediaExtractor + MediaCodec for timeline waveform rendering and beat suggestions.
 */
object AudioWaveformExtractor {

    suspend fun extractPeaks(audioPath: String, bucketCount: Int = 72): List<Float> = withContext(Dispatchers.IO) {
        val file = File(audioPath)
        if (!file.exists() || file.length() == 0L || bucketCount <= 0) return@withContext emptyList()

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(audioPath)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = fmt
                    break
                }
            }
            if (trackIndex < 0 || format == null) return@withContext emptyList()

            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext emptyList()
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else 10_000_000L

            // Cap decode window at 45s to stay ultra snappy on mobile
            val maxUs = durationUs.coerceAtMost(45_000_000L).coerceAtLeast(500_000L)
            val bucketDurationUs = maxUs / bucketCount
            val energySums = DoubleArray(bucketCount)
            val sampleCounts = IntArray(bucketCount)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var iterations = 0

            while (!outputDone && iterations++ < 4000) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        val sampleTime = extractor.sampleTime
                        if (sampleSize < 0 || sampleTime > maxUs) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
                if (outIdx >= 0) {
                    if (info.size > 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null) {
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)
                            val bucket = ((info.presentationTimeUs / bucketDurationUs).toInt()).coerceIn(0, bucketCount - 1)
                            val shorts = info.size / 2
                            var sumSq = 0.0
                            val step = (shorts / 32).coerceAtLeast(1)
                            var readCount = 0
                            var s = 0
                            while (s < shorts && outBuf.remaining() >= 2) {
                                outBuf.position(info.offset + s * 2)
                                if (outBuf.remaining() >= 2) {
                                    val v = outBuf.short.toDouble() / 32768.0
                                    sumSq += v * v
                                    readCount++
                                }
                                s += step
                            }
                            if (readCount > 0) {
                                energySums[bucket] += sumSq / readCount
                                sampleCounts[bucket] += 1
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    break
                }
            }

            val rms = energySums.mapIndexed { idx, sum ->
                val c = sampleCounts[idx]
                if (c > 0) sqrt(sum / c).toFloat() else 0.05f
            }
            val peak = rms.maxOrNull()?.coerceAtLeast(0.01f) ?: 1f
            rms.map { (it / peak).coerceIn(0.08f, 1.0f) }
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Detects simple prominent energy transients across extracted waveform peaks to suggest
     * beat marker timestamps across [totalDurationMs].
     */
    fun suggestBeatMarkers(peaks: List<Float>, totalDurationMs: Long, minSpacingMs: Long = 550L): List<Long> {
        if (peaks.size < 6 || totalDurationMs < 1000L) return emptyList()
        val avg = peaks.average().toFloat()
        val threshold = (avg * 1.24f).coerceAtLeast(0.55f)
        val markers = mutableListOf<Long>()
        var lastMs = -minSpacingMs
        for (i in 1 until peaks.lastIndex) {
            val v = peaks[i]
            if (v >= threshold && v >= peaks[i - 1] && v >= peaks[i + 1]) {
                val ms = ((i.toFloat() / peaks.size) * totalDurationMs).toLong()
                if (abs(ms - lastMs) >= minSpacingMs) {
                    markers += ms
                    lastMs = ms
                }
            }
        }
        return markers
    }
}
