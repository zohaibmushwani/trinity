package com.trinity.sample.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.trinity.sample.data.model.TextStylePreset
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Draws titles, captions and stickers. The editor also uses it to know how big they are.
 * A text with a look is drawn by [LookPainter], a drawn sticker by [ShapePainter], and the rest
 * here, exactly as in projects made before looks.
 */
object OverlayPainter {
    private class Plan(val layout: StaticLayout, val width: Int, val height: Int, val padX: Float, val padY: Float, val marks: Marks)

    /** Taller titles of older projects than this many canvases could not be drawn by the graphics chip. */
    private const val MOST_CANVASES = 2

    /**
     * Size in pixels on a canvas of the given size, for the frame around it and for touches. The
     * bitmap of [paint] has the same middle; it can be larger, by the same on all sides, for a glow or a shadow.
     */
    fun measure(picture: Picture.Text, canvasW: Int, canvasH: Int): Pair<Int, Int> {
        ShapePainter.find(picture)?.let { return ShapePainter.measure(it, picture.size, canvasW, canvasH) }
        picture.look?.let { return LookPainter.measure(picture, it, canvasW, canvasH) }
        return plan(picture, canvasW, canvasH).let { it.width to it.height }
    }

    fun paint(picture: Picture.Text, canvasW: Int, canvasH: Int): Bitmap {
        ShapePainter.find(picture)?.let { return ShapePainter.paint(it, picture.size, Scene.parseColor(picture.color), canvasW, canvasH) }
        picture.look?.let { return LookPainter.paint(picture, it, canvasW, canvasH) }
        val plan = plan(picture, canvasW, canvasH)
        val bitmap = Bitmap.createBitmap(plan.width, plan.height, Bitmap.Config.ARGB_8888)
        if (picture.letters <= 0) return bitmap
        val canvas = Canvas(bitmap)
        val letters = plan.layout.paint
        val size = letters.textSize
        val color = letters.color
        if (picture.style == TextStylePreset.PILL || picture.style == TextStylePreset.SUBTITLE) {
            val back = Paint(Paint.ANTI_ALIAS_FLAG)
            back.color = Color.argb(if (picture.style == TextStylePreset.PILL) 166 else 140, 0, 0, 0)
            val radius = size * if (picture.style == TextStylePreset.PILL) 0.7f else 0.2f
            canvas.drawRoundRect(0f, 0f, plan.width.toFloat(), plan.height.toFloat(), radius, radius, back)
        }
        canvas.translate(plan.padX, plan.padY)
        when (picture.style) {
            TextStylePreset.OUTLINE -> {
                letters.style = Paint.Style.STROKE
                letters.strokeWidth = size * 0.12f
                letters.strokeJoin = Paint.Join.ROUND
                letters.color = Color.BLACK
                plan.marks.draw(canvas)
                letters.style = Paint.Style.FILL
                letters.color = color
            }
            TextStylePreset.NEON -> {
                letters.setShadowLayer(size * 0.35f, 0f, 0f, color)
                letters.color = color
                plan.marks.draw(canvas)
                letters.clearShadowLayer()
                letters.color = Color.WHITE
            }
            else -> Unit
        }
        plan.marks.isFilling = true
        plan.marks.draw(canvas)
        return bitmap
    }

    private fun plan(picture: Picture.Text, canvasW: Int, canvasH: Int): Plan {
        val plan = plan(picture, canvasW, 1f, minOf(canvasW, canvasH))
        val most = canvasH * MOST_CANVASES
        if (plan.height <= most) return plan
        // Half the letter size takes about a quarter of the height.
        var share = 1f
        var smaller = plan
        repeat(12) {
            if (smaller.height <= most) return smaller
            share *= sqrt(most.toFloat() / smaller.height) * 0.98f
            smaller = plan(picture, canvasW, share, minOf(canvasW, canvasH))
        }
        return smaller
    }

    private fun plan(picture: Picture.Text, canvasW: Int, share: Float, side: Int): Plan {
        val size = side * picture.size * share
        val letters = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            color = Scene.parseColor(picture.color)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val padX = size * 0.5f
        val padY = size * 0.35f
        val longest = picture.text.split('\n').maxOf { Layout.getDesiredWidth(it, letters) }
        val room = canvasW * 0.94f - padX * 2
        val width = ceil(minOf(longest, room)).toInt().coerceAtLeast(1)
        val marks = Marks(picture, picture.text, picture.letters)
        val layout = marks.lay { text ->
            StaticLayout.Builder.obtain(text, 0, text.length, letters, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .build()
        }
        return Plan(layout, ceil(width + padX * 2).toInt(), ceil(layout.height + padY * 2).toInt(), padX, padY, marks)
    }
}
