package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.SpeedCurvePreset
import kotlin.math.abs

/** Evaluated transform at a specific playhead time within a clip. */
data class EvaluatedKeyframe(
    val scale: Float = 1.0f,
    val offsetX: Float = 0.0f,
    val offsetY: Float = 0.0f,
    val rotationDeg: Float = 0.0f,
    val opacity: Float = 1.0f
)

/** Normalized UV / NDC scale factors for drawing video inside a target canvas. */
data class CanvasFitTransform(
    val scaleX: Float,
    val scaleY: Float
)

/**
 * Pure Kotlin math helpers for speed curves, keyframes, canvas scaling, and beat-marker snapping.
 * Shared across live GL preview, timeline logic, baked export, and JVM unit tests.
 */
object InterpolationEngine {

    /**
     * Evaluates instantaneous playback speed multiplier along [preset] for normalized [progress] in 0..1.
     */
    fun evaluateSpeedCurve(preset: SpeedCurvePreset, progress: Float, fallbackSpeed: Float = 1.0f): Float {
        if (preset == SpeedCurvePreset.NONE) return fallbackSpeed.coerceIn(0.25f, 4.0f)
        val pts = preset.points
        if (pts.isEmpty()) return fallbackSpeed.coerceIn(0.25f, 4.0f)
        val t = progress.coerceIn(0f, 1f)
        if (t <= pts.first().first) return pts.first().second.coerceIn(0.25f, 4.0f)
        if (t >= pts.last().first) return pts.last().second.coerceIn(0.25f, 4.0f)

        for (i in 0 until pts.lastIndex) {
            val (t0, v0) = pts[i]
            val (t1, v1) = pts[i + 1]
            if (t in t0..t1) {
                val span = (t1 - t0).coerceAtLeast(1e-5f)
                val localT = (t - t0) / span
                val eased = smoothStep(localT)
                return (v0 + (v1 - v0) * eased).coerceIn(0.25f, 4.0f)
            }
        }
        return fallbackSpeed.coerceIn(0.25f, 4.0f)
    }

    /**
     * Evaluates clip-level keyframe transform at [localTimeOffsetMs] (relative to effective clip start).
     * Handles empty list, single pin, unsorted pins, and clamping before/after first/last keyframe.
     */
    fun evaluateKeyframes(keyframes: List<KeyframeItem>, localTimeOffsetMs: Long): EvaluatedKeyframe {
        if (keyframes.isEmpty()) return EvaluatedKeyframe()
        val sorted = keyframes.sortedBy { it.timeOffsetMs }
        if (sorted.size == 1) {
            val k = sorted.first()
            return EvaluatedKeyframe(k.scale, k.offsetX, k.offsetY, k.rotationDeg, k.opacity)
        }
        if (localTimeOffsetMs <= sorted.first().timeOffsetMs) {
            val k = sorted.first()
            return EvaluatedKeyframe(k.scale, k.offsetX, k.offsetY, k.rotationDeg, k.opacity)
        }
        if (localTimeOffsetMs >= sorted.last().timeOffsetMs) {
            val k = sorted.last()
            return EvaluatedKeyframe(k.scale, k.offsetX, k.offsetY, k.rotationDeg, k.opacity)
        }
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (localTimeOffsetMs in a.timeOffsetMs..b.timeOffsetMs) {
                val span = (b.timeOffsetMs - a.timeOffsetMs).coerceAtLeast(1L).toFloat()
                val u = smoothStep((localTimeOffsetMs - a.timeOffsetMs) / span)
                return EvaluatedKeyframe(
                    scale = lerp(a.scale, b.scale, u),
                    offsetX = lerp(a.offsetX, b.offsetX, u),
                    offsetY = lerp(a.offsetY, b.offsetY, u),
                    rotationDeg = lerp(a.rotationDeg, b.rotationDeg, u),
                    opacity = lerp(a.opacity, b.opacity, u).coerceIn(0f, 1f)
                )
            }
        }
        return EvaluatedKeyframe()
    }

    /**
     * Computes NDC quad scale factors (scaleX, scaleY) to render a video of aspect
     * [videoWidth]/[videoHeight] inside a canvas viewport of aspect [canvasWidth]/[canvasHeight]
     * using [mode].
     * - FILL crops the overflowing axis so the entire canvas is filled seamlessly.
     * - FIT & BLUR_BG foreground preserve full frame inside canvas (letterbox/pillarbox).
     */
    fun computeCanvasFitTransform(
        videoWidth: Int,
        videoHeight: Int,
        canvasWidth: Int,
        canvasHeight: Int,
        mode: CanvasScaleMode
    ): CanvasFitTransform {
        val vw = videoWidth.coerceAtLeast(1).toFloat()
        val vh = videoHeight.coerceAtLeast(1).toFloat()
        val cw = canvasWidth.coerceAtLeast(1).toFloat()
        val ch = canvasHeight.coerceAtLeast(1).toFloat()
        val videoAspect = vw / vh
        val canvasAspect = cw / ch

        return when (mode) {
            CanvasScaleMode.FILL -> {
                if (videoAspect > canvasAspect) {
                    CanvasFitTransform(scaleX = videoAspect / canvasAspect, scaleY = 1f)
                } else {
                    CanvasFitTransform(scaleX = 1f, scaleY = canvasAspect / videoAspect)
                }
            }
            CanvasScaleMode.FIT, CanvasScaleMode.BLUR_BG -> {
                if (videoAspect > canvasAspect) {
                    CanvasFitTransform(scaleX = 1f, scaleY = canvasAspect / videoAspect)
                } else {
                    CanvasFitTransform(scaleX = videoAspect / canvasAspect, scaleY = 1f)
                }
            }
        }
    }

    /**
     * Snaps [targetMs] to the nearest beat marker within [thresholdMs], or returns [targetMs].
     */
    fun snapToNearestBeat(targetMs: Long, beatMarkersMs: List<Long>, thresholdMs: Long = 160L): Long {
        if (beatMarkersMs.isEmpty() || thresholdMs <= 0L) return targetMs
        var best = targetMs
        var bestDist = thresholdMs + 1L
        for (marker in beatMarkersMs) {
            val d = abs(marker - targetMs)
            if (d <= thresholdMs && d < bestDist) {
                bestDist = d
                best = marker
            }
        }
        return best
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothStep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}
