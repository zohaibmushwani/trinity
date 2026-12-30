package com.trinity.sample.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Build
import kotlin.math.sqrt

object MediaImages {
    private const val MOST_SAMPLE = 64

    /**
     * Loads a picture the right way up. A larger one is made smaller, until its longer side is [maxSide]
     * and it has no more than [maxPixels].
     */
    fun load(path: String, maxSide: Int, maxPixels: Long = Long.MAX_VALUE): Bitmap? {
        val bounds = bounds(path) ?: return null
        val share = share(bounds.outWidth, bounds.outHeight, maxSide, maxPixels)
        var sample = sample(share)
        while (true) {
            try {
                return load(path, sample, bounds.outWidth * share, bounds.outHeight * share)
            } catch (e: OutOfMemoryError) {
                // A softer picture is better than none.
                sample *= 2
                if (sample > MOST_SAMPLE) throw e
            }
        }
    }

    private fun load(path: String, sample: Int, width: Float, height: Float): Bitmap? {
        val bitmap = decode(path, sample) ?: return null
        val smaller = minOf(1f, maxOf(width / bitmap.width, height / bitmap.height))
        val change = upright(path).apply { preScale(smaller, smaller) }
        if (change.isIdentity) return bitmap
        try {
            val changed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, change, true)
            if (changed !== bitmap) bitmap.recycle()
            return changed
        } catch (e: OutOfMemoryError) {
            bitmap.recycle()
            throw e
        }
    }

    /** In the colours of ordinary screens, which is what the graphics chip is given. Phones save photos with wider ones. */
    private fun decode(path: String, sample: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        if (Build.VERSION.SDK_INT >= 26) options.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
        val bitmap = BitmapFactory.decodeFile(path, options) ?: return null
        if (bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        // Pictures with finer steps of colour can come in a form that cannot be uploaded.
        return bitmap.copy(Bitmap.Config.ARGB_8888, false).also { bitmap.recycle() }
    }

    /** How much smaller a picture has to be, 1 when it fits. */
    internal fun share(width: Int, height: Int, maxSide: Int, maxPixels: Long): Float = minOf(
        1f, maxSide.toFloat() / maxOf(width, height), sqrt(maxPixels.toDouble() / (width.toDouble() * height)).toFloat()
    )

    /** The decoder can leave out pixels in steps of two. Never so many that the picture has to be made larger again. */
    internal fun sample(share: Float): Int {
        var sample = 1
        while (sample * 2 * share <= 1f) sample *= 2
        return sample
    }

    /** Width and height of a picture the right way up, or null if it cannot be read. */
    fun size(path: String): Pair<Int, Int>? {
        val bounds = bounds(path) ?: return null
        val isOnItsSide = upright(path).run { FloatArray(9).also(::getValues)[Matrix.MSCALE_X] == 0f }
        return if (isOnItsSide) bounds.outHeight to bounds.outWidth else bounds.outWidth to bounds.outHeight
    }

    private fun bounds(path: String): BitmapFactory.Options? =
        BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(path, it) }
            .takeIf { it.outWidth > 0 && it.outHeight > 0 }

    /** Cameras save pictures as the sensor saw them, with a note on how to turn them. */
    private fun upright(path: String): Matrix {
        val note = runCatching { ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
        // Exact numbers instead of angles, so that a turned picture gets no soft edges.
        val (a, b, c, d) = when (note) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> listOf(-1f, 0f, 0f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> listOf(-1f, 0f, 0f, -1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> listOf(1f, 0f, 0f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> listOf(0f, 1f, 1f, 0f)
            ExifInterface.ORIENTATION_ROTATE_90 -> listOf(0f, -1f, 1f, 0f)
            ExifInterface.ORIENTATION_TRANSVERSE -> listOf(0f, -1f, -1f, 0f)
            ExifInterface.ORIENTATION_ROTATE_270 -> listOf(0f, 1f, -1f, 0f)
            else -> return Matrix()
        }
        return Matrix().apply { setValues(floatArrayOf(a, b, 0f, c, d, 0f, 0f, 0f, 1f)) }
    }
}
