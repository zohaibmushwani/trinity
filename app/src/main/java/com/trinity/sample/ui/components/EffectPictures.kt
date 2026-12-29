package com.trinity.sample.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** What an effect does, shown on the user's own picture. [phase] runs from 0 to 1 again and again. */
@Composable
fun EffectPicture(effect: GlEffectType, frame: ImageBitmap?, modifier: Modifier = Modifier, phase: () -> Float = { 0.35f }) {
    Canvas(modifier) {
        // Read while drawing, so that moving cards are only redrawn, not recomposed.
        val p = phase()
        val beat = sin(p * PI.toFloat())
        val swing = sin(p * 2 * PI.toFloat())
        when (effect) {
            GlEffectType.NONE -> picture(frame)
            GlEffectType.FLASH_WHITE -> {
                picture(frame)
                drawRect(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0.25f)), radius = size.width * 0.8f), alpha = beat * beat)
            }
            GlEffectType.SPLIT_2 -> grid(frame, 1, 2)
            GlEffectType.SPLIT_3 -> grid(frame, 1, 3)
            GlEffectType.SPLIT_4 -> grid(frame, 2, 2)
            GlEffectType.SPLIT_6 -> grid(frame, 2, 3)
            GlEffectType.SPLIT_9 -> grid(frame, 3, 3)
            GlEffectType.MONO_SPLIT -> {
                grid(frame, 1, 3)
                for (top in listOf(0f, size.height * 2 / 3)) {
                    clipRect(0f, top, size.width, top + size.height / 3) {
                        picture(frame, area = Size(size.width, size.height / 3), at = Offset(0f, top), look = grey)
                    }
                }
            }
            GlEffectType.BLUR_SPLIT -> bands(frame) {
                // A few shifted copies look like a blur at this size.
                for (i in 0..8) picture(frame, dx = (i % 3 - 1) * size.width * 0.05f, dy = (i / 3 - 1) * size.width * 0.05f, alpha = 0.35f)
            }
            GlEffectType.SOUL_SCALE -> {
                picture(frame)
                picture(frame, scale = 1f + 0.65f * p, alpha = 0.65f * (1 - p))
            }
            GlEffectType.SHAKE -> {
                picture(frame, dx = -size.width * 0.07f * beat, scale = 1f + 0.16f * beat)
                picture(frame, dx = size.width * 0.07f * beat, dy = size.height * 0.03f * beat, scale = 1f + 0.16f * beat, alpha = 0.5f)
            }
            GlEffectType.GLITCH -> {
                channels(frame, size.width * 0.05f)
                val jump = if ((p * 6).toInt() % 2 == 0) 1f else -0.6f
                for ((top, shift) in listOf(0.2f to 0.12f, 0.48f to -0.16f, 0.72f to 0.09f)) {
                    clipRect(0f, size.height * top, size.width, size.height * (top + 0.09f)) { channels(frame, size.width * 0.05f, size.width * shift * jump) }
                }
            }
            GlEffectType.ZOOM_IN_OUT -> picture(frame, scale = 1f + 0.35f * (0.5f - 0.5f * cos(p * 2 * PI.toFloat())))
            GlEffectType.VINTAGE_70S -> {
                picture(frame, look = sepia)
                lines(0.18f)
                drawRect(Color.White, alpha = 0.05f * beat)
            }
            GlEffectType.X_SIGNAL -> {
                picture(frame, look = grey)
                lines(0.45f)
            }
            GlEffectType.RED_BLUE_VERTIGO -> channels(frame, size.width * (0.07f + 0.05f * swing))
        }
    }
}

private val grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private val sepia = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.5f, 0.6f, 0.2f, 0f, 12f,
            0.4f, 0.5f, 0.15f, 0f, 4f,
            0.25f, 0.4f, 0.2f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

/** The middle of [frame], filling the space. */
private fun DrawScope.picture(
    frame: ImageBitmap?, dx: Float = 0f, dy: Float = 0f, scale: Float = 1f, alpha: Float = 1f,
    look: ColorFilter? = null, blend: BlendMode = BlendMode.SrcOver, area: Size = size, at: Offset = Offset.Zero
) {
    if (frame == null) {
        drawRect(Brush.linearGradient(listOf(VideoBlue, TextPrimary)), at, area, alpha = alpha, colorFilter = look, blendMode = blend)
        return
    }
    val fit = maxOf(area.width / frame.width, area.height / frame.height) * scale
    val w = frame.width * fit
    val h = frame.height * fit
    clipRect(at.x, at.y, at.x + area.width, at.y + area.height) {
        drawImage(
            frame,
            dstOffset = IntOffset((at.x + (area.width - w) / 2 + dx).roundToInt(), (at.y + (area.height - h) / 2 + dy).roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha, colorFilter = look, blendMode = blend
        )
    }
}

private fun DrawScope.grid(frame: ImageBitmap?, columns: Int, rows: Int) {
    val cell = Size(size.width / columns, size.height / rows)
    val line = size.width * 0.015f
    for (row in 0 until rows) for (column in 0 until columns) {
        picture(
            frame, area = Size(cell.width - line, cell.height - line),
            at = Offset(column * cell.width + line / 2, row * cell.height + line / 2)
        )
    }
}

/** The picture in the middle, with [outside] above and below it. */
private fun DrawScope.bands(frame: ImageBitmap?, outside: DrawScope.() -> Unit) {
    outside()
    clipRect(0f, size.height * 0.3f, size.width, size.height * 0.7f) { picture(frame) }
}

private fun DrawScope.channels(frame: ImageBitmap?, apart: Float, dx: Float = 0f) {
    drawRect(Color.Black)
    picture(frame, dx = dx - apart, look = ColorFilter.tint(Color.Red, BlendMode.Modulate), blend = BlendMode.Plus)
    picture(frame, dx = dx + apart, look = ColorFilter.tint(Color.Cyan, BlendMode.Modulate), blend = BlendMode.Plus)
}

private fun DrawScope.lines(strength: Float) {
    val step = size.height / 16
    for (i in 0 until 16) drawRect(Color.Black.copy(alpha = strength), Offset(0f, i * step), Size(size.width, step * 0.45f))
}
