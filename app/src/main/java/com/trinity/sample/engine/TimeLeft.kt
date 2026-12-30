package com.trinity.sample.engine

import kotlin.math.abs
import kotlin.math.ceil

/** Works out how long something still takes, in steps that do not jump around. Times are milliseconds. */
class TimeLeft {
    private class Point(val atMs: Long, val progress: Float)

    private val points = ArrayDeque<Point>()
    private var startMs = -1L
    /** When it should be finished, as it was last told to the user. */
    private var endMs = 0L

    /** Seconds left, 0 when it is nearly done, or null while it is too early to say. [progress] is 0..1. */
    fun update(progress: Float, nowMs: Long): Int? {
        // Another encoder started again from the beginning.
        if (points.isNotEmpty() && progress < points.last().progress) reset()
        if (startMs < 0) startMs = nowMs
        if (points.isEmpty() || nowMs - points.last().atMs >= STEP_MS) points.addLast(Point(nowMs, progress))
        while (points.size > 2 && nowMs - points[1].atMs > MEMORY_MS) points.removeFirst()
        val first = points.first()
        val gained = progress - first.progress
        val lasted = nowMs - first.atMs
        if (nowMs - startMs < WAIT_MS || gained < 0.01f || lasted <= 0) return null
        val end = nowMs + ((1f - progress) / gained * lasted).toLong()
        val told = endMs - nowMs
        val found = end - nowMs
        // What was said keeps counting down. It is only corrected when it is clearly wrong.
        if (endMs == 0L || abs(found - told) > maxOf(told, found) / 5 + 2_000) endMs = end
        val left = (endMs - nowMs).coerceAtLeast(0) / 1000.0
        return when {
            left < 6 -> 0
            left < 60 -> ceil(left / 5).toInt() * 5
            else -> ceil(left / 60).toInt() * 60
        }
    }

    private fun reset() {
        points.clear()
        startMs = -1
        endMs = 0L
    }

    private companion object {
        const val WAIT_MS = 4_000L
        const val STEP_MS = 500L
        /** The speed of the last while counts, because some parts of a video are slower than others. */
        const val MEMORY_MS = 25_000L
    }
}
