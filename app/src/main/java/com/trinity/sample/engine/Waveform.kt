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

    /** The value at each of [count] evenly spaced places between two shares of the sound. */
    fun slice(levels: List<Float>, from: Float, to: Float, count: Int): List<Float> {
        if (levels.isEmpty() || count <= 0) return emptyList()
        return List(count) { i ->
            val share = from + (to - from) * (i + 0.5f) / count
            abs(levels[(share * levels.size - 0.5f).roundToInt().coerceIn(levels.indices)])
        }
    }
}
