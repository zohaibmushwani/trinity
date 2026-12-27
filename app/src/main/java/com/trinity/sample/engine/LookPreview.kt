package com.trinity.sample.engine

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.trinity.sample.data.model.FilterPreset
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Small pictures of the user's own video with a filter on, for choosing a filter. */
object LookPreview {
    private const val SIDE = 220

    suspend fun render(assets: AssetManager, frame: Bitmap, filter: FilterPreset): Bitmap? = withContext(Dispatchers.Default) {
        runCatching {
            val scale = SIDE.toFloat() / minOf(frame.width, frame.height)
            val small = Bitmap.createScaledBitmap(
                frame, (frame.width * scale).toInt().coerceAtLeast(1), (frame.height * scale).toInt().coerceAtLeast(1), true
            )
            val pixels = IntArray(small.width * small.height)
            small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
            val table = filter.lutAssetPath?.let { path ->
                val lut = assets.open(path).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false }) }
                lut?.takeIf { it.width == 512 && it.height == 512 }?.let { bitmap ->
                    IntArray(512 * 512).also { bitmap.getPixels(it, 0, 512, 0, 0, 512, 512) }
                }.also { lut?.recycle() }
            }
            apply(pixels, table, filter)
            Bitmap.createBitmap(pixels, small.width, small.height, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    /** The same colours as in shaders.h, to the nearest step of the table. */
    fun apply(pixels: IntArray, table: IntArray?, filter: FilterPreset) {
        for (i in pixels.indices) {
            val r = pixels[i] shr 16 and 255
            val g = pixels[i] shr 8 and 255
            val b = pixels[i] and 255
            pixels[i] = if (table != null) {
                val slice = (b * 63 / 255f).roundToInt()
                val x = slice % 8 * 64 + (r * 63 / 255f).roundToInt()
                val y = slice / 8 * 64 + (g * 63 / 255f).roundToInt()
                table[y * 512 + x] or (255 shl 24)
            } else {
                fun tint(c: Int, by: Float) = (c / 255f * by + filter.brightness - 0.5f) * filter.contrast + 0.5f
                val red = tint(r, filter.tintRed)
                val green = tint(g, filter.tintGreen)
                val blue = tint(b, filter.tintBlue)
                val grey = red * 0.299f + green * 0.587f + blue * 0.114f
                fun out(c: Float) = ((grey + (c - grey) * filter.saturation).coerceIn(0f, 1f) * 255).roundToInt()
                (255 shl 24) or (out(red) shl 16) or (out(green) shl 8) or out(blue)
            }
        }
    }
}
