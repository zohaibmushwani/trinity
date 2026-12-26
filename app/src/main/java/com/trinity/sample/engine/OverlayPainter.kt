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

/** Draws titles, captions and stickers. The editor also uses it to know how big they are. */
object OverlayPainter {
    private class Plan(val layout: StaticLayout, val width: Int, val height: Int, val padX: Float, val padY: Float)

    /** Size in pixels on a canvas of the given size. */
    fun measure(picture: Picture.Text, canvasW: Int, canvasH: Int): Pair<Int, Int> =
        plan(picture, canvasW, canvasH).let { it.width to it.height }

    fun paint(picture: Picture.Text, canvasW: Int, canvasH: Int): Bitmap {
        val plan = plan(picture, canvasW, canvasH)
        val bitmap = Bitmap.createBitmap(plan.width, plan.height, Bitmap.Config.ARGB_8888)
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
                plan.layout.draw(canvas)
                letters.style = Paint.Style.FILL
                letters.color = color
            }
            TextStylePreset.NEON -> {
                letters.setShadowLayer(size * 0.35f, 0f, 0f, color)
                letters.color = color
                plan.layout.draw(canvas)
                letters.clearShadowLayer()
                letters.color = Color.WHITE
            }
            else -> Unit
        }
        plan.layout.draw(canvas)
        return bitmap
    }

    private fun plan(picture: Picture.Text, canvasW: Int, canvasH: Int): Plan {
        val size = minOf(canvasW, canvasH) * picture.size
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
        val layout = StaticLayout.Builder.obtain(picture.text, 0, picture.text.length, letters, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .build()
        return Plan(layout, ceil(width + padX * 2).toInt(), ceil(layout.height + padY * 2).toInt(), padX, padY)
    }
}
