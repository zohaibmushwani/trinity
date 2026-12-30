package com.trinity.sample.engine

import android.media.MediaCodec
import android.media.MediaFormat
import java.nio.ByteOrder
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * How to put sound exactly in time with the picture. Sound can only be cut off in whole packets, so
 * [silence] goes in first, which makes everything before the real start fill whole packets. Without it
 * the sound is up to 11 ms out. Both numbers are samples.
 */
internal data class SoundShift(val silence: Int, val earlier: Int) {
    companion object {
        const val PACKET = 1024

        /** [late] is how much later coded sound plays; [firstAt] is the time of the encoder's first packet. */
        fun of(late: Int, firstAt: Int = 0): SoundShift {
            val silence = (firstAt - late).mod(PACKET)
            return SoundShift(silence, late + silence)
        }
    }
}

/** Finds and corrects the small shifts in time that AAC coding adds to sound. */
internal object SoundDelay {
    private const val SIGNAL_FRAMES = 2048
    private const val SIGNAL_AT = 4096
    private const val TOTAL_FRAMES = 16_384
    private const val MAX_DELAY = 4096

    /** Longest delay that an AAC file can really ask for. */
    private const val MAX_FILE_DELAY = 4096

    /**
     * The number of samples to skip at the start of a file. Android 9 and older read the value of
     * some MP4 files as milliseconds instead of samples, and would skip a whole second.
     */
    fun fileDelay(reported: Int, sampleRate: Int): Int =
        if (reported <= MAX_FILE_DELAY || sampleRate <= 0) reported
        else (reported * 1000.0 / sampleRate).roundToInt()

    /**
     * Encodes and decodes a short noise and sees how much later it comes out. Encoders differ in whether
     * they already make up for this. Null if it is not clear.
     */
    fun measure(createEncoder: () -> MediaCodec): SoundShift? = runCatching {
        val random = Random(7)
        val signal = ShortArray(SIGNAL_FRAMES) { random.nextInt(-12_000, 12_000).toShort() }
        val (decoded, startUs) = roundTrip(createEncoder, signal)
        val start = (startUs * SoundMixer.SAMPLE_RATE / 1e6).roundToInt()
        find(signal, decoded, SIGNAL_AT - start, SIGNAL_AT - start + MAX_DELAY)?.let { found ->
            SoundShift.of((found + start - SIGNAL_AT).coerceIn(0, MAX_DELAY), start)
        }
    }.getOrNull()

    /** Where [signal] is in [sound], or null if nothing there looks like it. */
    fun find(signal: ShortArray, sound: ShortArray, from: Int, to: Int): Int? {
        var best = 0.0
        var bestAt: Int? = null
        val signalPower = signal.sumOf { it.toDouble() * it }
        for (at in maxOf(from, 0)..minOf(to, sound.size - signal.size)) {
            var match = 0.0
            var power = 0.0
            for (i in signal.indices) {
                val s = sound[at + i].toDouble()
                match += s * signal[i]
                power += s * s
            }
            val likeness = if (power > 0) match / sqrt(power * signalPower) else 0.0
            if (likeness > best) {
                best = likeness
                bestAt = at
            }
        }
        return bestAt?.takeIf { best > 0.4 }
    }

    /** Left channel after coding, and the time of its first sample. */
    private fun roundTrip(createEncoder: () -> MediaCodec, signal: ShortArray): Pair<ShortArray, Long> {
        val packets = mutableListOf<Pair<ByteArray, Long>>()
        val encoder = createEncoder()
        val format: MediaFormat
        try {
            encoder.start()
            val input = ShortArray(TOTAL_FRAMES * SoundMixer.CHANNELS) { signal.getOrElse(it / SoundMixer.CHANNELS - SIGNAL_AT) { 0 } }
            var sent = 0
            encoder.run(
                feed = { buffer ->
                    val count = minOf(input.size - sent, buffer.remaining() / 2)
                    buffer.asShortBuffer().put(input, sent, count)
                    val timeUs = sent / SoundMixer.CHANNELS * 1_000_000L / SoundMixer.SAMPLE_RATE
                    sent += count
                    count * 2 to timeUs
                },
                take = { bytes, info ->
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) packets += bytes to info.presentationTimeUs
                }
            )
            format = encoder.outputFormat
        } finally {
            encoder.release()
        }
        val decoder = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val left = ArrayList<Short>()
        try {
            decoder.configure(format, null, null, 0)
            decoder.start()
            var next = 0
            decoder.run(
                feed = { buffer ->
                    val packet = packets.getOrNull(next++)
                    packet?.let { buffer.put(it.first) }
                    (packet?.first?.size ?: 0) to (packet?.second ?: 0L)
                },
                take = { bytes, _ ->
                    val samples = java.nio.ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder()).asShortBuffer()
                    for (i in 0 until samples.remaining() step SoundMixer.CHANNELS) left += samples.get(i)
                }
            )
        } finally {
            decoder.release()
        }
        return left.toShortArray() to packets.first().second
    }

    /** Runs a codec until its end. [feed] returns the size and time of what it wrote, size 0 at the end. */
    private fun MediaCodec.run(
        feed: (java.nio.ByteBuffer) -> Pair<Int, Long>, take: (ByteArray, MediaCodec.BufferInfo) -> Unit
    ) {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var idle = 0
        while (idle < 200) {
            if (!inputDone) {
                val index = dequeueInputBuffer(5_000)
                if (index >= 0) {
                    val (size, timeUs) = feed(getInputBuffer(index)!!.order(ByteOrder.nativeOrder()))
                    inputDone = size == 0
                    queueInputBuffer(index, 0, size, timeUs, if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                }
            }
            val index = dequeueOutputBuffer(info, 5_000)
            if (index < 0) {
                idle++
                continue
            }
            idle = 0
            if (info.size > 0) {
                val buffer = getOutputBuffer(index)!!
                buffer.position(info.offset).limit(info.offset + info.size)
                take(ByteArray(info.size).also { buffer.get(it) }, info)
            }
            releaseOutputBuffer(index, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
        }
        error("The codec did not finish")
    }
}
