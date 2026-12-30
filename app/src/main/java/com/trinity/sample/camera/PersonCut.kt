package com.trinity.sample.camera

import android.graphics.Bitmap
import android.graphics.Color
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Cuts the person out of one small picture, for the choices that show themselves behind them. */
internal object PersonCut {
    /** Null if nobody is in [picture]. */
    fun of(picture: Bitmap, makeFinder: () -> PersonFinder): Bitmap? {
        val side = PersonFinder.SIDE
        val small = Bitmap.createScaledBitmap(picture, side, side, true).let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
        val pixels = ByteBuffer.allocateDirect(side * side * 4).order(ByteOrder.nativeOrder())
        small.copyPixelsToBuffer(pixels)
        val mask = ByteBuffer.allocateDirect(side * side)
        makeFinder().use { it.find(pixels, 0L, mask) }
        val colors = IntArray(side * side)
        small.getPixels(colors, 0, side, 0, 0, side, side)
        var count = 0
        for (i in colors.indices) {
            val sure = ((mask.get(i).toInt() and 0xFF) / 255f - 0.35f) / 0.5f
            val alpha = (sure.coerceIn(0f, 1f) * 255).toInt()
            if (alpha > 127) count++
            colors[i] = Color.argb(alpha, Color.red(colors[i]), Color.green(colors[i]), Color.blue(colors[i]))
        }
        if (count < side * side / 100) return null
        val cut = Bitmap.createBitmap(colors, side, side, Bitmap.Config.ARGB_8888)
        return Bitmap.createScaledBitmap(cut, picture.width, picture.height, true)
    }
}
