package com.trinity.sample.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Turns 16-bit sound of any rate and channel count into 48 kHz stereo, piece by piece. */
class Resampler(inputRate: Int, private val channels: Int) {
    private val step = inputRate.toDouble() / SoundMixer.SAMPLE_RATE
    private val table: Array<FloatArray>? = if (inputRate == SoundMixer.SAMPLE_RATE) null else buildTable(minOf(1.0, 1 / step))
    private var left = FloatArray(HALF)
    private var right = FloatArray(HALF)
    /** Next output position, in input frames from the start of the kept samples. */
    private var position = HALF.toDouble()

    fun process(input: ShortArray, frames: Int): ShortArray {
        val l = FloatArray(frames)
        val r = FloatArray(frames)
        for (i in 0 until frames) {
            when (channels) {
                1 -> { l[i] = input[i].toFloat(); r[i] = l[i] }
                2 -> { l[i] = input[i * 2].toFloat(); r[i] = input[i * 2 + 1].toFloat() }
                else -> {
                    // Left, right, centre, and from 5.1 on: bass, back left, back right.
                    val at = i * channels
                    val centre = input[at + 2] * 0.5f
                    val backLeft = if (channels >= 6) input[at + 4] * 0.35f else 0f
                    val backRight = if (channels >= 6) input[at + 5] * 0.35f else 0f
                    l[i] = input[at] * 0.7f + centre + backLeft
                    r[i] = input[at + 1] * 0.7f + centre + backRight
                }
            }
        }
        return convert(l, r)
    }

    /** Sound still held back for the filter. Call once at the end. */
    fun finish(): ShortArray = if (table == null) ShortArray(0) else convert(FloatArray(HALF), FloatArray(HALF))

    private fun convert(l: FloatArray, r: FloatArray): ShortArray {
        val filters = table
        if (filters == null) return ShortArray(l.size * 2) { toShort(if (it % 2 == 0) l[it / 2] else r[it / 2]) }
        left += l
        right += r
        val out = ShortArray((((left.size - HALF - position) / step).toInt() + 2).coerceAtLeast(0) * 2)
        var n = 0
        while (position + HALF < left.size) {
            val base = position.toInt()
            val filter = filters[((position - base) * PHASES).toInt()]
            var sumL = 0f
            var sumR = 0f
            for (t in 0 until HALF * 2) {
                val at = base - HALF + 1 + t
                sumL += left[at] * filter[t]
                sumR += right[at] * filter[t]
            }
            out[n++] = toShort(sumL)
            out[n++] = toShort(sumR)
            position += step
        }
        val drop = (position.toInt() - HALF).coerceIn(0, left.size)
        left = left.copyOfRange(drop, left.size)
        right = right.copyOfRange(drop, right.size)
        position -= drop
        return out.copyOf(n)
    }

    private fun toShort(value: Float) = value.coerceIn(-32768f, 32767f).toInt().toShort()

    private fun buildTable(cutoff: Double) = Array(PHASES) { phase ->
        val offset = phase.toDouble() / PHASES
        val taps = DoubleArray(HALF * 2) { t ->
            val x = t - HALF + 1 - offset
            val sinc = if (x == 0.0) cutoff else sin(PI * x * cutoff) / (PI * x)
            val u = x / HALF
            sinc * (0.42 + 0.5 * cos(PI * u) + 0.08 * cos(2 * PI * u))
        }
        val sum = taps.sum()
        FloatArray(HALF * 2) { (taps[it] / sum).toFloat() }
    }

    private companion object {
        const val HALF = 12
        const val PHASES = 512
    }
}
