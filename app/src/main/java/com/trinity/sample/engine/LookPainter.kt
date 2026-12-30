package com.trinity.sample.engine

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Build
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.style.AlignmentSpan
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TextSide
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Draws a text in a [TextLook]. Everything is worked out on a canvas whose shorter side is
 * [SIDE], and only then scaled, so that lines end at the same word in the preview, on a small
 * tile and in the saved video.
 */
internal object LookPainter {
    private const val SIDE = 1080f
    /** Share of the canvas that a title may cover. */
    private const val ROOM = 0.94f
    /** A single long word gets this much smaller before it is broken. */
    private const val LEAST_FOR_WORD = 0.4f

    /** [left] and [right] are where the letters begin and end in [layout], which can be wider. */
    private class Plan(
        val layout: StaticLayout, val marks: Marks, val look: TextLook, val size: Float, val left: Float, val right: Float,
        val padX: Float, val padY: Float, val scale: Float
    ) {
        val width get() = right - left + padX * 2
        val height get() = layout.height + padY * 2
        val edge get() = if (look.edgeHex != null) look.edge * size else 0f
        val glow get() = if (look.glowHex != null) look.glow * size else 0f
        val shadow get() = if (look.shadowHex != null) look.shadow * size else 0f
        val blur get() = shadow * look.shadowBlur * 1.5f
        /** Room outside the frame, in real pixels. Slanted and written letters reach out too. */
        val bleed get() = ceil(maxOf(size * 0.35f, edge / 2 + glow * 2f, edge / 2 + shadow + blur * 2f) * scale).toInt()
    }

    fun measure(picture: Picture.Text, look: TextLook, canvasW: Int, canvasH: Int): Pair<Int, Int> = plan(picture, look, canvasW, canvasH).let(::sizeOf)

    private fun sizeOf(plan: Plan) = ceil(plan.width * plan.scale).toInt().coerceAtLeast(1) to ceil(plan.height * plan.scale).toInt().coerceAtLeast(1)

    fun paint(picture: Picture.Text, look: TextLook, canvasW: Int, canvasH: Int): Bitmap {
        val plan = plan(picture, look, canvasW, canvasH)
        val (width, height) = sizeOf(plan)
        val bitmap = Bitmap.createBitmap(width + plan.bleed * 2, height + plan.bleed * 2, Bitmap.Config.ARGB_8888)
        if (picture.letters <= 0 || picture.text.isBlank()) return bitmap
        val canvas = Canvas(bitmap)
        canvas.translate(plan.bleed.toFloat(), plan.bleed.toFloat())
        canvas.scale(plan.scale, plan.scale)
        look.backHex?.let { canvas.drawPath(back(plan), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Scene.parseColor(it); alpha = (look.backOpacity * 255).toInt() }) }
        canvas.translate(plan.padX - plan.left, plan.padY)

        val letters = plan.layout.paint
        val color = Scene.parseColor(picture.color)
        // What the glow and the shadow come from: the letters with their edge.
        letters.color = look.edgeHex?.let(Scene::parseColor) ?: color
        if (plan.edge > 0) {
            letters.style = Paint.Style.FILL_AND_STROKE
            letters.strokeWidth = plan.edge
            letters.strokeJoin = Paint.Join.ROUND
        }
        if (plan.glow > 0) {
            // Close and strong, then wide and soft, as light from a tube.
            val light = Scene.parseColor(look.glowHex!!)
            for (radius in listOf(plan.glow, plan.glow * 0.4f)) {
                letters.setShadowLayer(radius, 0f, 0f, light)
                plan.marks.draw(canvas)
            }
        }
        if (plan.shadow > 0) {
            val away = plan.shadow * 0.707f
            letters.setShadowLayer(maxOf(plan.blur, 0.01f), away, away, Scene.parseColor(look.shadowHex!!))
            plan.marks.draw(canvas)
        }
        letters.clearShadowLayer()
        if (plan.edge > 0) plan.marks.draw(canvas)
        letters.style = Paint.Style.FILL
        letters.color = color
        look.colorEndHex?.let { letters.shader = blend(plan, color, Scene.parseColor(it)) }
        plan.marks.isFilling = true
        plan.marks.draw(canvas)
        return bitmap
    }

    /** From the top of the capitals to the line they stand on, again on every line. */
    private fun blend(plan: Plan, top: Int, bottom: Int): Shader {
        val height = plan.layout.height.toFloat().coerceAtLeast(1f)
        val stops = (0 until plan.layout.lineCount).flatMap { line ->
            val foot = plan.layout.getLineBaseline(line).toFloat()
            listOf(plan.layout.getLineTop(line) to top, foot - plan.size * 0.72f to top, foot to bottom, plan.layout.getLineBottom(line) to bottom)
                .map { (y, color) -> y.toFloat() / height to color }
        }
        var last = 0f
        val places = FloatArray(stops.size) { i -> stops[i].first.coerceIn(last, 1f).also { last = it } }
        return LinearGradient(0f, 0f, 0f, height, IntArray(stops.size) { stops[it].second }, places, Shader.TileMode.CLAMP)
    }

    private fun back(plan: Plan): Path {
        val layout = plan.layout
        val path = Path()
        if (!plan.look.backFollowsLines || layout.lineCount == 1) {
            val radius = plan.look.backRound * minOf(plan.height / 2, plan.size)
            path.addRoundRect(0f, 0f, plan.width, plan.height, radius, radius, Path.Direction.CW)
            return path
        }
        for (line in 0 until layout.lineCount) {
            val left = layout.getLineLeft(line)
            val right = layout.getLineRight(line)
            if (right - left < 1f) continue
            val foot = layout.getLineBaseline(line)
            val top = (foot + layout.getLineAscent(line)).toFloat()
            // Reaches the next line, also when the lines are far apart, so that it stays one shape.
            val bottom = (if (line == layout.lineCount - 1) foot + layout.getLineDescent(line) else layout.getLineBottom(line)) + plan.padY * 2
            val radius = plan.look.backRound * minOf((bottom - top) / 2, plan.size)
            val piece = Path().apply { addRoundRect(left - plan.left, top, right - plan.left + plan.padX * 2, bottom, radius, radius, Path.Direction.CW) }
            path.op(piece, Path.Op.UNION)
        }
        return path
    }

    private fun plan(picture: Picture.Text, look: TextLook, canvasW: Int, canvasH: Int): Plan {
        val scale = minOf(canvasW, canvasH) / SIDE
        val roomW = canvasW / scale * ROOM
        val roomH = canvasH / scale * ROOM
        val text = if (look.isUpperCase) Letters.capitals(picture.text) else picture.text
        val visible = if (look.isUpperCase) Letters.inCapitals(picture.text, picture.letters) else picture.letters
        val marks = Marks(picture, text, visible, Letters.emoji(text))
        val isJoined = Letters.hasJoined(text)

        val wanted = SIDE * picture.size
        val letters = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
            hinting = Paint.HINTING_OFF
            typeface = TextFonts.typeface(look.fontId)
            textSize = wanted
            // Space between joined letters would break the word apart.
            letterSpacing = if (isJoined) 0f else look.letterSpacing
            textSkewX = if (look.isItalic) -0.2f else 0f
        }
        val padX = if (look.backHex != null) 0.45f else 0.2f
        val padY = if (look.backHex != null) 0.25f else 0.1f
        val widest = Letters.unbreakable(text).maxOfOrNull { Layout.getDesiredWidth(it, letters) } ?: 0f
        // A little less than all, because the layout only takes whole pixels.
        val fitting = (roomW - 2f) / (widest * 1.002f / wanted + padX * 2)
        var size = minOf(wanted, maxOf(fitting, wanted * LEAST_FOR_WORD)).coerceAtLeast(1f)
        var layout = layout(marks, letters, size, roomW - padX * 2 * size, look)
        repeat(12) {
            val height = layout.height + padY * 2 * size
            if (height <= roomH || size < 8f) return@repeat
            // Half the letter size takes about a quarter of the height.
            size *= sqrt(roomH / height).coerceIn(0.4f, 0.97f)
            layout = layout(marks, letters, size, roomW - padX * 2 * size, look)
        }
        val lines = (0 until layout.lineCount).filter { abs(layout.getLineRight(it) - layout.getLineLeft(it)) >= 1f }
        val left = lines.minOfOrNull(layout::getLineLeft) ?: 0f
        // Before Android 15 the space after the last letter counts as part of the line.
        val spare = if (Build.VERSION.SDK_INT < 35) letters.letterSpacing * size else 0f
        val right = ((lines.maxOfOrNull(layout::getLineRight) ?: 0f) - spare).coerceAtLeast(left)
        return Plan(layout, marks, look, size, left, right, padX * size, padY * size, scale)
    }

    /** Lint knows only the newer name of the same break strategy. */
    @SuppressLint("WrongConstant")
    private fun layout(marks: Marks, letters: TextPaint, size: Float, room: Float, look: TextLook): StaticLayout {
        letters.textSize = size
        return marks.lay { marked ->
            val text = if (look.side == TextSide.CENTER) marked else sided(marked, look.side)
            StaticLayout.Builder.obtain(text, 0, text.length, letters, room.toInt().coerceAtLeast(1))
                .setAlignment(if (look.side == TextSide.CENTER) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setLineSpacing(0f, look.lineSpacing)
                .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
                .apply { if (Build.VERSION.SDK_INT >= 28) setUseLineSpacingFromFallbacks(true) }
                .build()
        }
    }

    /** Left is left in every language, while Android only knows the side where a paragraph begins. */
    private fun sided(text: CharSequence, side: TextSide): Spannable {
        val result = if (text is Spannable) text else SpannableString(text)
        var from = 0
        while (from < result.length) {
            val to = (result.indexOf('\n', from) + 1).takeIf { it > 0 } ?: result.length
            val startsLeft = !TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(result, from, to - from)
            val alignment = if (startsLeft == (side == TextSide.LEFT)) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE
            result.setSpan(AlignmentSpan.Standard(alignment), from, to, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
            from = to
        }
        return result
    }
}
