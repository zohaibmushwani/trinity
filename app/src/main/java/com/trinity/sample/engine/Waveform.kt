package com.trinity.sample.engine

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Loudness of a whole sound, [PER_SECOND] values for each second, 0..1. */
object Waveform {
    const val PER_SECOND = 20
    const val WINDOW_FRAMES = SoundMixer.SAMPLE_RATE / PER_SECOND

    /** Loudness of one window of interleaved stereo samples. */
    fun level(samples: ShortArray, count: Int): Float {
        if (count == 0) return 0f
        var sum = 0.0
        for (i in 0 until count) sum += samples[i].toDouble() * samples[i]
        return (sqrt(sum / count) / 32768 * 3).toFloat().coerceAtMost(1f)
    }

    /** Moments, in source milliseconds, where the sound jumps up the way a drum hit does. */
    fun findBeats(levels: List<Float>, shortestGapMs: Long = 280L): List<Long> {
        val rises = levels.indices.map { i -> if (i == 0) levels[0] else (levels[i] - levels[i - 1]).coerceAtLeast(0f) }
        val beats = mutableListOf<Long>()
        for (i in rises.indices) {
            val near = rises.subList(maxOf(0, i - PER_SECOND), minOf(rises.size, i + PER_SECOND + 1))
            val isTop = rises[i] >= (rises.getOrNull(i - 1) ?: 0f) && rises[i] > (rises.getOrNull(i + 1) ?: 0f)
            val at = i * 1000L / PER_SECOND
            if (isTop && rises[i] > 0.04f && rises[i] > near.average() * 2 && at - (beats.lastOrNull() ?: -shortestGapMs) >= shortestGapMs) {
                beats += at
            }
        }
        return beats
    }

    /** The value at each of [count] evenly spaced places between two shares of the sound. */
    fun slice(levels: List<Float>, from: Float, to: Float, count: Int): List<Float> {
        if (levels.isEmpty() || count <= 0) return emptyList()
        return List(count) { i ->
            val share = from + (to - from) * (i + 0.5f) / count
            abs(levels[(share * levels.size - 0.5f).roundToInt().coerceIn(levels.indices)])
        }
    }
}
