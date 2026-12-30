package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.LoopPreset
import com.trinity.sample.data.model.Motion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** What a [Motion] changes at one moment. Offsets are shares of the canvas. */
data class MotionPose(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    /** Share of the letters that can be seen. */
    val reveal: Float = 1f
)

/** Ready movements for clips, titles, stickers and pictures. The choices on screen are drawn with it too. */
object MotionMath {
    const val LOOP_MS = 1600.0

    /** [timeMs] is measured from the start of the item, which is [lengthMs] long. */
    fun at(motion: Motion, timeMs: Double, lengthMs: Double): MotionPose {
        if (motion.isDefault) return MotionPose()
        // Both ends together never take more than the whole item.
        val wanted = (if (motion.enter == EnterPreset.NONE) 0L else motion.enterMs) + (if (motion.leave == EnterPreset.NONE) 0L else motion.leaveMs)
        val fit = if (wanted > lengthMs && wanted > 0) lengthMs / wanted else 1.0
        val comeIn = if (motion.enter == EnterPreset.NONE) 1.0 else share(timeMs, motion.enterMs * fit)
        val stay = if (motion.leave == EnterPreset.NONE) 1.0 else share(lengthMs - timeMs, motion.leaveMs * fit)
        val a = pose(motion.enter, comeIn.toFloat())
        val b = leaving(motion.leave, stay.toFloat())
        val c = loop(motion.loop, ((timeMs / LOOP_MS) % 1.0).toFloat())
        return MotionPose(
            a.scale * b.scale * c.scale, a.offsetX + b.offsetX + c.offsetX, a.offsetY + b.offsetY + c.offsetY,
            a.rotationDeg + b.rotationDeg + c.rotationDeg, a.opacity * b.opacity * c.opacity, minOf(a.reveal, b.reveal)
        )
    }

    private fun share(ms: Double, of: Double) = if (of <= 0) 1.0 else (ms / of).coerceIn(0.0, 1.0)

    /** [p] is 0 when the item is away and 1 when it is in place. */
    fun pose(preset: EnterPreset, p: Float): MotionPose {
        if (p >= 1f) return MotionPose()
        val soft = 1f - (1f - p).pow(3)
        val away = 1f - soft
        val seen = (p * 2.5f).coerceAtMost(1f)
        return when (preset) {
            EnterPreset.NONE -> MotionPose()
            EnterPreset.FADE -> MotionPose(opacity = p)
            EnterPreset.SLIDE_LEFT -> MotionPose(offsetX = away)
            EnterPreset.SLIDE_RIGHT -> MotionPose(offsetX = -away)
            EnterPreset.SLIDE_UP -> MotionPose(offsetY = away)
            EnterPreset.SLIDE_DOWN -> MotionPose(offsetY = -away)
            EnterPreset.GROW -> MotionPose(scale = 0.3f + 0.7f * soft, opacity = seen)
            EnterPreset.SHRINK -> MotionPose(scale = 1f + 0.8f * away, opacity = seen)
            EnterPreset.POP -> MotionPose(scale = overshoot(p).coerceAtLeast(0.01f), opacity = (p * 5f).coerceAtMost(1f))
            EnterPreset.SPIN -> MotionPose(scale = 0.2f + 0.8f * soft, rotationDeg = -180f * away, opacity = seen)
            EnterPreset.DROP -> MotionPose(offsetY = -(1f - bounce(p)))
            EnterPreset.TYPE -> MotionPose(reveal = p)
        }
    }

    /** The way out. [p] is 1 when the item is in place and 0 when it is gone. Things go on in the direction of their name. */
    fun leaving(preset: EnterPreset, p: Float): MotionPose = when (preset) {
        EnterPreset.SLIDE_LEFT, EnterPreset.SLIDE_RIGHT, EnterPreset.SLIDE_UP, EnterPreset.SLIDE_DOWN ->
            pose(preset, p).let { it.copy(offsetX = -it.offsetX, offsetY = -it.offsetY) }
        EnterPreset.DROP -> MotionPose(offsetY = (1f - p).coerceAtLeast(0f).pow(2))
        else -> pose(preset, p)
    }

    /** [p] goes from 0 to 1 again and again; both ends are the same. */
    fun loop(preset: LoopPreset, p: Float): MotionPose {
        val wave = sin(p * 2 * PI).toFloat()
        return when (preset) {
            LoopPreset.NONE -> MotionPose()
            LoopPreset.PULSE -> MotionPose(scale = 1f + 0.06f * wave)
            LoopPreset.SWING -> MotionPose(rotationDeg = 7f * wave)
            LoopPreset.FLOAT -> MotionPose(offsetY = 0.015f * wave)
            LoopPreset.SHAKE -> MotionPose(offsetX = 0.008f * sin(p * 16 * PI).toFloat(), rotationDeg = 1.2f * sin(p * 12 * PI).toFloat())
            LoopPreset.BLINK -> MotionPose(opacity = 0.25f + 0.75f * abs(sin((p + 0.5) * PI)).toFloat())
            LoopPreset.TURN -> MotionPose(rotationDeg = 360f * p)
        }
    }

    private fun overshoot(p: Float): Float {
        val t = p - 1f
        return 1f + 2.7f * t * t * t + 1.7f * t * t
    }

    private fun bounce(p: Float): Float {
        val n = 7.5625f
        return when {
            p < 1 / 2.75f -> n * p * p
            p < 2 / 2.75f -> n * (p - 1.5f / 2.75f).pow(2) + 0.75f
            p < 2.5f / 2.75f -> n * (p - 2.25f / 2.75f).pow(2) + 0.9375f
            else -> n * (p - 2.625f / 2.75f).pow(2) + 0.984375f
        }
    }
}
