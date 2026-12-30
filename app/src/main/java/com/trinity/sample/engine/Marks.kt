package com.trinity.sample.engine

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.UpdateAppearance
import kotlin.math.abs

/**
 * A text of which some letters are not typed yet or one word is being said. Only the paint of
 * those changes, never the size of a letter, so nothing moves.
 */
internal class Marks(private val picture: Picture.Text, val text: String, visible: Int, private val emoji: List<IntRange> = emptyList()) {
    private val visibleEnd = Letters.visibleEnd(text, visible)
    private val said = if (picture.wordColor == null) null else Letters.word(text, picture.word)

    /** Set for the last layer, the letters themselves. Edges, shadows and glows come before it. */
    var isFilling = false
    private var part = STILL

    private lateinit var layout: StaticLayout
    private var marked: StaticLayout? = null
    private var moves = emptyMap<Int, Float>()

    private class Change(val apply: (TextPaint) -> Unit) : CharacterStyle(), UpdateAppearance {
        override fun updateDrawState(paint: TextPaint) = apply(paint)
    }

    private fun SpannableString.mark(from: Int, to: Int, change: (TextPaint) -> Unit) = setSpan(Change(change), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

    /** Gives the layout of the whole text, for measuring. [build] has to give the same lines every time. */
    fun lay(build: (CharSequence) -> StaticLayout): StaticLayout {
        layout = build(if (emoji.isEmpty()) text else SpannableString(text).apply { markEmoji() })
        marked = null
        if (visibleEnd == text.length && said == null) return layout
        val letters = SpannableString(text).apply { markEmoji() }
        if (said != null) {
            val color = Scene.parseColor(picture.wordColor!!)
            letters.mark(said.first, said.last + 1) {
                if (isFilling) {
                    it.shader = null
                    it.color = color
                }
            }
        }
        if (visibleEnd < text.length) letters.mark(visibleEnd, text.length, ::hide)
        val other = build(letters)
        marked = other
        // Letters stand closer in pairs such as "AV". A mark between them takes that away, and
        // the line would jump with every letter. Such a line is drawn by itself, moved back.
        moves = (0 until minOf(other.lineCount, layout.lineCount)).associateWith { start(layout, it) - start(other, it) }.filterValues { abs(it) > 0.1f }
        if (moves.isNotEmpty()) for (line in 0 until other.lineCount) {
            val owner = if (line in moves) line else STILL
            val from = other.getLineStart(line)
            val to = other.getLineEnd(line)
            if (to > from) letters.mark(from, to) { if (part != owner) hide(it) }
        }
        return layout
    }

    fun draw(canvas: Canvas) {
        val letters = marked ?: return layout.draw(canvas)
        part = STILL
        letters.draw(canvas)
        for ((line, by) in moves) {
            part = line
            canvas.save()
            canvas.translate(by, 0f)
            letters.draw(canvas)
            canvas.restore()
        }
    }

    private fun start(layout: Layout, line: Int) =
        if (layout.getParagraphDirection(line) == Layout.DIR_RIGHT_TO_LEFT) layout.getLineRight(line) else layout.getLineLeft(line)

    /** They have their own colours, so edges, shadows and blends leave them alone. */
    private fun SpannableString.markEmoji() = emoji.forEach { range -> mark(range.first, range.last + 1) { if (isFilling) it.shader = null else hide(it) } }

    private fun hide(paint: TextPaint) {
        paint.clearShadowLayer()
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.alpha = 0
        paint.xfermode = Nothing
    }

    private companion object {
        /** All lines that are not drawn by themselves. */
        const val STILL = -1
        /** Keeps what is there already. */
        val Nothing = PorterDuffXfermode(PorterDuff.Mode.DST)
    }
}
