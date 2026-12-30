package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip

/** Evaluated transform at a specific playhead time within a clip. */
data class EvaluatedKeyframe(
    val scale: Float = 1.0f,
    val offsetX: Float = 0.0f,
    val offsetY: Float = 0.0f,
    val rotationDeg: Float = 0.0f,
    val opacity: Float = 1.0f,
    val volume: Float = 1.0f
)

/** Normalized UV / NDC scale factors for drawing video inside a target canvas. */
data class CanvasFitTransform(
    val scaleX: Float,
    val scaleY: Float
)

/**
 * Pure Kotlin math helpers for keyframes and canvas scaling.
 * Shared across live GL preview, timeline logic, baked export, and JVM unit tests.
 */
object InterpolationEngine {

    /** Where a clip's picture is: moved by its keyframes, or at its own place when it has none. */
    fun poseOf(clip: MediaClip, localTimeOffsetMs: Long): EvaluatedKeyframe =
        if (clip.keyframes.isNotEmpty()) evaluateKeyframes(clip.keyframes, localTimeOffsetMs)
        else clip.place.let { EvaluatedKeyframe(it.scale, it.offsetX, it.offsetY, it.rotationDeg, it.opacity) }

    /**
     * Evaluates clip-level keyframe transform at [localTimeOffsetMs] (relative to effective clip start).
     * Handles empty list, single pin, unsorted pins, and clamping before/after first/last keyframe.
     */
    fun evaluateKeyframes(keyframes: List<KeyframeItem>, localTimeOffsetMs: Long): EvaluatedKeyframe {
        if (keyframes.isEmpty()) return EvaluatedKeyframe()
        val sorted = keyframes.sortedBy { it.timeOffsetMs }
        if (sorted.size == 1) {
            val k = sorted.first()
            return EvaluatedKeyframe(k.scale, k.offsetX, k.offsetY, k.rotationDeg, k.opacity, k.volume)
        }
        if (localTimeOffsetMs <= sorted.first().timeOffsetMs) {
            val k = sorted.first()
            return EvaluatedKeyframe(k.scale, k.offsetX, k.offsetY, k.rotationDeg, k.opacity, k.volume)
        }
        if (localTimeOffsetMs >= sorted.last().timeOffsetMs) {
            val k = sorted.last()
            return EvaluatedKeyframe(k.scale, k.offsetX, k.offsetY, k.rotationDeg, k.opacity, k.volume)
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
                    opacity = lerp(a.opacity, b.opacity, u).coerceIn(0f, 1f),
                    volume = lerp(a.volume, b.volume, u).coerceIn(0f, 1f)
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

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothStep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}
