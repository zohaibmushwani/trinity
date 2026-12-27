package com.trinity.sample.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.trinity.sample.ui.theme.StudioBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lights the screen with the colours of [picture], a frame of the user's own video, and fades to
 * the dark studio at the bottom, where the controls are. Works on every Android version, because
 * the blur is made once on a tiny copy and not on the screen.
 */
@Composable
fun GlowBackdrop(picture: Bitmap?, modifier: Modifier = Modifier, strength: Float = 0.75f, fadeFrom: Float = 0.3f) {
    var glow by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(picture) {
        glow = picture?.let { withContext(Dispatchers.Default) { runCatching { softened(it.asImageBitmap()) }.getOrNull() } }
    }
    Box(modifier.fillMaxSize().background(StudioBackground)) {
        Crossfade(glow, animationSpec = tween(700), label = "glow") { shown ->
            Canvas(Modifier.fillMaxSize()) {
                if (shown != null) {
                    // Wider than the screen, so that the soft edges stay outside it.
                    val scale = maxOf(size.width / shown.width, size.height / shown.height) * 1.15f
                    val w = shown.width * scale
                    val h = shown.height * scale
                    drawImage(
                        shown, dstOffset = IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()),
                        dstSize = IntSize(w.toInt(), h.toInt()), alpha = strength, filterQuality = FilterQuality.High
                    )
                } else {
                    drawRect(Brush.radialGradient(listOf(Color(0xFF3B2A78), Color.Transparent), Offset(size.width * 0.1f, 0f), size.width * 1.1f))
                    drawRect(Brush.radialGradient(listOf(Color(0xFF7A2A5E), Color.Transparent), Offset(size.width, size.height * 0.28f), size.width))
                    drawRect(Brush.radialGradient(listOf(Color(0x99A85A1C), Color.Transparent), Offset(size.width * 0.2f, size.height * 0.6f), size.width * 0.9f))
                }
                drawRect(
                    Brush.verticalGradient(
                        0f to StudioBackground.copy(alpha = 0.45f), fadeFrom * 0.6f to StudioBackground.copy(alpha = 0.12f),
                        fadeFrom to StudioBackground.copy(alpha = 0.25f), fadeFrom + (1f - fadeFrom) * 0.55f to StudioBackground.copy(alpha = 0.9f),
                        1f to StudioBackground
                    )
                )
            }
        }
    }
}

private const val GLOW_WIDTH = 24

/** A tiny, strongly blurred and slightly richer copy. It is stretched over the whole screen. */
private fun softened(source: ImageBitmap): ImageBitmap {
    val w = GLOW_WIDTH
    val h = (w * source.height / source.width.coerceAtLeast(1)).coerceIn(12, 60)
    val small = ImageBitmap(w, h)
    val paint = Paint().apply { filterQuality = FilterQuality.Medium }
    Canvas(small).drawImageRect(source, dstSize = IntSize(w, h), paint = paint)
    val pixels = IntArray(w * h).also { small.readPixels(it) }
    val result = blurred(pixels, w, h, radius = 3, rounds = 3)
    val out = ImageBitmap(w, h)
    val canvas = Canvas(out)
    val dot = Paint()
    for (y in 0 until h) for (x in 0 until w) {
        dot.color = Color(result[y * w + x])
        canvas.drawRect(Rect(x.toFloat(), y.toFloat(), x + 1f, y + 1f), dot)
    }
    return out
}

/** Several rounds of averaging with the neighbours, which looks like a smooth blur. Colours are opaque. */
internal fun blurred(pixels: IntArray, width: Int, height: Int, radius: Int, rounds: Int): IntArray {
    var from = pixels.copyOf()
    repeat(rounds) {
        for (vertical in listOf(false, true)) {
            val to = IntArray(from.size)
            for (y in 0 until height) for (x in 0 until width) {
                var r = 0
                var g = 0
                var b = 0
                for (step in -radius..radius) {
                    val sx = if (vertical) x else (x + step).coerceIn(0, width - 1)
                    val sy = if (vertical) (y + step).coerceIn(0, height - 1) else y
                    val pixel = from[sy * width + sx]
                    r += pixel shr 16 and 255
                    g += pixel shr 8 and 255
                    b += pixel and 255
                }
                val n = radius * 2 + 1
                to[y * width + x] = (255 shl 24) or (r / n shl 16) or (g / n shl 8) or b / n
            }
            from = to
        }
    }
    return from
}
