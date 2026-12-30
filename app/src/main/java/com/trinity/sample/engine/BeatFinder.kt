package com.trinity.sample.engine

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Finds the beats that people tap along to. First how much new sound begins at each moment, over the
 * whole range of tones; then the pace that repeats best; then the row of moments that keeps that pace
 * and meets most of the new sound (the way of Ellis, "Beat Tracking by Dynamic Programming").
 */
internal object BeatFinder {
    private const val RATE = SoundMixer.SAMPLE_RATE / 2
    private const val WINDOW = 1024
    private const val HOP = 256
    private const val PER_SECOND = RATE / HOP.toDouble()
    private const val BANDS = 32
    private const val LOWEST_HZ = 30.0
    private const val HIGHEST_HZ = 10_000.0

    private const val SLOWEST = 55.0
    private const val FASTEST = 200.0
    /** Of two paces that fit, people tap the one nearer to this, in beats a minute. */
    private const val USUAL = 120.0
    /** How hard it is to leave the pace. */
    private const val STEADY = 300.0
    /** Songs reach 0.2 and more, speech and nature stay below 0.07. */
    private const val CLEAR = 0.14

    /** Moments in milliseconds, or none if there is no clear beat. [input] is decoded sound as [PcmCache] keeps it. */
    fun find(input: InputStream, check: () -> Unit = {}): List<Long> = track(attacks(input, check))

    /** How much new sound begins, [PER_SECOND] values for each second. */
    private fun attacks(input: InputStream, check: () -> Unit): FloatArray {
        val shape = FloatArray(WINDOW) { (0.5 - 0.5 * cos(2 * PI * it / WINDOW)).toFloat() }
        val bandOf = IntArray(WINDOW / 2 + 1) { bin ->
            val hz = bin * RATE / WINDOW.toDouble()
            if (hz < LOWEST_HZ || hz >= HIGHEST_HZ) -1
            else (BANDS * ln(hz / LOWEST_HZ) / ln(HIGHEST_HZ / LOWEST_HZ)).toInt().coerceAtMost(BANDS - 1)
        }
        val fourier = Fourier(WINDOW)
        // Half a window of silence first, so that each value stands for the middle of its window.
        val recent = FloatArray(WINDOW)
        val bytes = ByteArray(HOP * 2 * SoundMixer.CHANNELS * 2)
        val real = FloatArray(WINDOW)
        val imaginary = FloatArray(WINDOW)
        var before = FloatArray(BANDS)
        var now = FloatArray(BANDS)
        var attacks = FloatArray(4096)
        var count = 0
        var left = WINDOW / 2 / HOP
        var pieces = 0
        while (left > 0) {
            if (pieces % 256 == 0) check()
            val got = fill(input, bytes)
            if (got < bytes.size) {
                bytes.fill(0, got)
                left--
            }
            System.arraycopy(recent, HOP, recent, 0, WINDOW - HOP)
            val samples = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            for (i in 0 until HOP) {
                recent[WINDOW - HOP + i] = (samples[i * 4] + samples[i * 4 + 1] + samples[i * 4 + 2] + samples[i * 4 + 3]) / (4f * 32768f)
            }
            if (++pieces < WINDOW / 2 / HOP) continue
            for (i in 0 until WINDOW) real[i] = recent[i] * shape[i]
            imaginary.fill(0f)
            fourier.run(real, imaginary)
            now.fill(0f)
            for (bin in bandOf.indices) if (bandOf[bin] >= 0) now[bandOf[bin]] += real[bin] * real[bin] + imaginary[bin] * imaginary[bin]
            var rise = 0f
            for (band in 0 until BANDS) {
                // Close to how loud it is to the ear.
                now[band] = sqrt(sqrt(now[band]))
                if (count > 0) rise += maxOf(0f, now[band] - before[band])
            }
            if (count == attacks.size) attacks = attacks.copyOf(count * 2)
            attacks[count++] = rise
            before = now.also { now = before }
        }
        return attacks.copyOf(count)
    }

    private fun fill(input: InputStream, bytes: ByteArray): Int {
        var got = 0
        while (got < bytes.size) {
            val n = input.read(bytes, got, bytes.size - got)
            if (n < 0) break
            got += n
        }
        return got
    }

    private fun track(attacks: FloatArray): List<Long> {
        val strength = clean(attacks) ?: return emptyList()
        val pace = pace(strength) ?: return emptyList()
        val step = pace.roundToInt()
        val near = FloatArray(2 * step + 1) { exp(-0.5 * ((it - step) * 32.0 / step).pow(2)).toFloat() }
        val fit = FloatArray(strength.size) { i ->
            var sum = 0f
            for (k in near.indices) sum += near[k] * strength.getOrElse(i + k - step) { 0f }
            sum
        }
        // The best row of beats that ends at each moment.
        val total = DoubleArray(fit.size)
        val previous = IntArray(fit.size) { -1 }
        val cost = DoubleArray(2 * step + 1) { if (it < step / 2) 0.0 else STEADY * ln(it / pace).pow(2) }
        for (i in fit.indices) {
            var best = 0.0
            for (back in step / 2..2 * step) {
                val at = i - back
                if (at < 0) break
                val value = total[at] - cost[back]
                if (previous[i] < 0 || value > best) {
                    best = value
                    previous[i] = at
                }
            }
            total[i] = fit[i] + best
        }
        val beats = mutableListOf<Int>()
        var at = (maxOf(0, total.size - step) until total.size).maxBy { total[it] }
        while (at >= 0) {
            beats += at
            at = previous[at]
        }
        beats.reverse()
        // Before the music starts and after it ends there are none.
        val least = 0.5 * sqrt(beats.sumOf { fit[it].toDouble() * fit[it] } / beats.size)
        val heard = beats.dropWhile { fit[it] < least }.dropLastWhile { fit[it] < least }
        return heard.map { (it * 1000 / PER_SECOND).toLong() }
    }

    /** Only what stands out from the second around it, on a scale that does not depend on how loud the song is. */
    private fun clean(attacks: FloatArray): FloatArray? {
        if (attacks.isEmpty()) return null
        val reach = (PER_SECOND / 2).toInt()
        val sums = DoubleArray(attacks.size + 1)
        for (i in attacks.indices) sums[i + 1] = sums[i] + attacks[i]
        val clean = FloatArray(attacks.size) { i ->
            val from = maxOf(0, i - reach)
            val to = minOf(attacks.size, i + reach + 1)
            maxOf(0.0, attacks[i] - (sums[to] - sums[from]) / (to - from)).toFloat()
        }
        val mean = clean.average()
        val spread = sqrt(clean.sumOf { (it - mean) * (it - mean) } / clean.size)
        if (spread < 1e-6) return null
        return FloatArray(clean.size) { (clean[it] / spread).toFloat() }
    }

    /** Values between two beats, or null if nothing repeats clearly. */
    private fun pace(strength: FloatArray): Double? {
        val slowest = PER_SECOND * 60 / SLOWEST
        val most = minOf(strength.size - 2, (slowest * 8).toInt() + 2)
        if (most < slowest) return null
        val mean = strength.average().toFloat()
        val alike = DoubleArray(most + 1) { lag ->
            var sum = 0.0
            for (i in 0 until strength.size - lag) sum += (strength[i] - mean) * (strength[i + lag] - mean)
            // Fewer values overlap at a long distance.
            sum / (strength.size - lag + strength.size * 0.1)
        }
        val own = alike[0]
        fun likeness(at: Double): Double {
            val i = at.toInt().coerceIn(1, most - 2)
            val u = at - i
            fun soft(k: Int) = (alike[k - 1] + 2 * alike[k] + alike[k + 1]) / 4
            return (soft(i) * (1 - u) + soft(i + 1) * u) / own
        }
        var best = 0.0
        var clear = 0.0
        var pace = 0.0
        var lag = PER_SECOND * 60 / FASTEST
        while (lag <= slowest) {
            // Bars are made of two and four beats, so the right pace is also found at a distance of those.
            val at = listOf(1, 2, 4, 8).map { it * lag }.filter { it < most - 1 }
            val found = at.sumOf(::likeness) / at.size
            val octaves = log2(60 * PER_SECOND / lag / USUAL)
            val value = found * exp(-0.5 * octaves * octaves)
            if (value > best) {
                best = value
                clear = found
                pace = lag
            }
            lag += 0.1
        }
        return pace.takeIf { clear >= CLEAR }
    }

    /** The usual fast Fourier transform, for one [size], a power of two. */
    private class Fourier(private val size: Int) {
        private val cosines = FloatArray(size / 2) { cos(2 * PI * it / size).toFloat() }
        private val sines = FloatArray(size / 2) { sin(2 * PI * it / size).toFloat() }

        fun run(real: FloatArray, imaginary: FloatArray) {
            var j = 0
            for (i in 1 until size) {
                var bit = size shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j or bit
                if (i < j) {
                    real[i] = real[j].also { real[j] = real[i] }
                    imaginary[i] = imaginary[j].also { imaginary[j] = imaginary[i] }
                }
            }
            var length = 2
            while (length <= size) {
                val half = length / 2
                val step = size / length
                for (from in 0 until size step length) for (k in 0 until half) {
                    val c = cosines[k * step]
                    val s = sines[k * step]
                    val a = from + k
                    val b = a + half
                    val r = real[b] * c + imaginary[b] * s
                    val m = imaginary[b] * c - real[b] * s
                    real[b] = real[a] - r
                    imaginary[b] = imaginary[a] - m
                    real[a] += r
                    imaginary[a] += m
                }
                length *= 2
            }
        }
    }
}
