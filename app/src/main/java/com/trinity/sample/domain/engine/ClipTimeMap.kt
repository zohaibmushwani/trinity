package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SpeedLimits
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Converts between timeline time and source time inside one clip, both measured from the
 * clip's start. It follows the same rule as [MediaClip.effectiveDurationMs] and the C++
 * `SpeedMap`, so picture and sound stay together through speed curves.
 */
class ClipTimeMap(private val sourceMs: Double, points: List<Pair<Float, Float>>) {
    private val at = points.map { it.first.toDouble() * sourceMs }
    private val slowness = points.map { 1.0 / SpeedLimits.clip(it.second) }
    private val starts = DoubleArray(points.size).also { out ->
        for (i in 1 until points.size) {
            out[i] = out[i - 1] + (at[i] - at[i - 1]) * (slowness[i - 1] + slowness[i]) / 2
        }
    }

    val timelineMs: Double get() = starts.last()

    fun toSourceMs(timelineOffsetMs: Double): Double {
        if (timelineOffsetMs <= 0) return 0.0
        if (timelineOffsetMs >= timelineMs) return sourceMs
        val i = (1 until starts.size).first { timelineOffsetMs < starts[it] || it == starts.lastIndex }
        val span = at[i] - at[i - 1]
        if (span <= 0) return at[i]
        val w = slowness[i - 1]
        val k = (slowness[i] - w) / (2 * span)
        val dt = timelineOffsetMs - starts[i - 1]
        val x = if (abs(k) < 1e-15) dt / w else 2 * dt / (w + sqrt(max(0.0, w * w + 4 * k * dt)))
        return at[i - 1] + x.coerceIn(0.0, span)
    }

    /** Like [toSourceMs], but goes on before the start and after the end at the speed the clip has there. */
    fun toSourceMsBeyond(timelineOffsetMs: Double): Double = when {
        timelineOffsetMs < 0 -> timelineOffsetMs / slowness.first()
        timelineOffsetMs > timelineMs -> sourceMs + (timelineOffsetMs - timelineMs) / slowness.last()
        else -> toSourceMs(timelineOffsetMs)
    }

    fun toTimelineMs(sourceOffsetMs: Double): Double {
        if (sourceOffsetMs <= 0) return 0.0
        if (sourceOffsetMs >= sourceMs) return timelineMs
        val i = (1 until at.size).first { sourceOffsetMs < at[it] || it == at.lastIndex }
        val span = at[i] - at[i - 1]
        if (span <= 0) return starts[i]
        val x = sourceOffsetMs - at[i - 1]
        val w = slowness[i - 1]
        return starts[i - 1] + w * x + (slowness[i] - w) / (2 * span) * x * x
    }

    /** Like [toTimelineMs], but goes on before the start and after the end at the speed the clip has there. */
    fun toTimelineMsBeyond(sourceOffsetMs: Double): Double = when {
        sourceOffsetMs < 0 -> sourceOffsetMs * slowness.first()
        sourceOffsetMs > sourceMs -> timelineMs + (sourceOffsetMs - sourceMs) * slowness.last()
        else -> toTimelineMs(sourceOffsetMs)
    }

    companion object {
        fun of(clip: MediaClip): ClipTimeMap {
            return ClipTimeMap(clip.sourceSpanMs.toDouble(), clip.speedPoints)
        }
    }
}
