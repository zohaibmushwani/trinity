package com.trinity.sample.data.model

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** How slow and how fast a clip can play. speed_map.cc in the C++ engine keeps to the same ends. */
object SpeedLimits {
    const val SLOWEST = 0.1f
    const val FASTEST = 100f
    /** Fastest point of a speed curve. */
    const val CURVE_FASTEST = 10f
    /** No clip gets shorter than this on the timeline, however fast it plays. */
    const val SHORTEST_CLIP_MS = 100L

    /** The part of the ruler where nearly every video stays gets most of its room. */
    private val stops = listOf(0f to SLOWEST, 0.14f to 0.25f, 0.45f to 1f, 0.74f to 4f, 1f to FASTEST)

    fun clip(speed: Float): Float = if (speed.isFinite() && speed > 0f) speed.coerceIn(SLOWEST, FASTEST) else 1f
    fun point(speed: Float): Float = if (speed.isFinite() && speed > 0f) speed.coerceIn(SLOWEST, CURVE_FASTEST) else 1f

    /** Speed at [share] of the ruler, from 0 to 1. */
    fun atShare(share: Float): Float {
        val at = share.coerceIn(0f, 1f)
        val i = stops.indexOfFirst { it.first >= at }.coerceAtLeast(1)
        val (s0, v0) = stops[i - 1]
        val (s1, v1) = stops[i]
        return round(10f.pow(log10(v0) + (log10(v1) - log10(v0)) * (at - s0) / (s1 - s0)))
    }

    fun shareOf(speed: Float): Float {
        val v = clip(speed)
        val i = stops.indexOfFirst { it.second >= v }.coerceAtLeast(1)
        val (s0, v0) = stops[i - 1]
        val (s1, v1) = stops[i]
        return s0 + (s1 - s0) * (log10(v) - log10(v0)) / (log10(v1) - log10(v0))
    }

    /** To a number that is easy to read: 0.35, 1.05, 3.4, 27. */
    fun round(speed: Float): Float = when {
        speed < 2f -> (speed * 20).roundToInt() / 20f
        speed < 10f -> (speed * 10).roundToInt() / 10f
        else -> speed.roundToInt().toFloat()
    }.coerceIn(SLOWEST, FASTEST)
}
