package com.trinity.sample.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.annotation.StringRes
import androidx.core.graphics.PathParser
import com.trinity.sample.R
import kotlin.math.ceil

/** Stickers that are drawn here, so that they stay sharp at any size and take any colour. */
object ShapePainter {
    /** [glyph] is saved in the project. The [lines] are drawn [line] thick; the [body] is filled. Both are [width] wide and 100 high. */
    class Shape(
        val glyph: String, @StringRes val label: Int, val width: Float,
        internal val body: String? = null, internal val lines: String? = null, internal val line: Float = 11f, internal val opacity: Float = 1f
    )

    private const val HIGH = 100f
    /** Dark line around everything, so that a shape can be seen on any video. */
    private const val EDGE = 3.5f
    private const val MARGIN = 9f
    private val EdgeColor = Color.argb(235, 26, 18, 38)

    val all = listOf(
        Shape("shape:arrow", R.string.shape_arrow, 150f, body = "M12,38 L84,38 L84,12 Q84,6 89,10 L138,46 Q142,50 138,54 L89,90 Q84,94 84,88 L84,62 L12,62 Q6,62 6,56 L6,44 Q6,38 12,38 Z"),
        Shape("shape:arrow_curve", R.string.shape_arrow_curve, 130f, lines = "M10,16 C46,4 104,18 104,82 M80,64 L104,90 L122,58"),
        Shape("shape:arrow_loop", R.string.shape_arrow_loop, 160f, lines = "M10,70 C40,92 96,84 92,44 C90,16 56,18 58,44 C60,74 110,72 146,34 M118,28 L148,32 L142,62", line = 9f),
        Shape("shape:arrow_both", R.string.shape_arrow_both, 170f, lines = "M14,50 L156,50 M40,22 L12,50 L40,78 M130,22 L158,50 L130,78", line = 12f),
        Shape("shape:circle", R.string.shape_circle, 160f, lines = "M96,12 C40,2 8,26 10,54 C12,86 60,96 98,90 C138,84 156,62 148,38 C140,14 88,6 52,18", line = 7f),
        Shape("shape:underline", R.string.shape_underline, 240f, body = "M6,54 C70,36 160,32 232,40 Q238,42 232,47 C176,46 130,50 92,58 C130,56 160,58 184,63 Q188,67 182,69 C124,66 76,70 34,76 Q26,76 32,70 C44,64 58,60 72,56 C50,58 28,62 10,64 Q0,62 6,54 Z"),
        Shape("shape:wave", R.string.shape_wave, 240f, lines = "M10,58 C24,30 38,30 52,52 S82,74 96,52 S126,30 140,52 S170,74 184,52 S214,30 230,48", line = 10f),
        Shape("shape:marker", R.string.shape_marker, 260f, body = "M10,22 L246,14 L252,30 L248,48 L254,66 L246,82 L14,88 L8,70 L14,54 L6,38 Z", opacity = 0.55f),
        Shape("shape:frame", R.string.shape_frame, 100f, lines = "M10,34 L10,10 L34,10 M66,10 L90,10 L90,34 M90,66 L90,90 L66,90 M34,90 L10,90 L10,66", line = 8f),
        Shape("shape:check", R.string.shape_check, 116f, lines = "M12,54 L42,84 L104,16", line = 17f),
        Shape("shape:cross", R.string.shape_cross, 100f, lines = "M16,16 L84,84 M84,16 L16,84", line = 17f),
        Shape("shape:bubble", R.string.shape_bubble, 150f, body = "M24,8 L126,8 Q142,8 142,24 L142,56 Q142,72 126,72 L66,72 L34,94 Q30,96 31,91 L36,72 L24,72 Q8,72 8,56 L8,24 Q8,8 24,8 Z"),
        Shape("shape:bubble_round", R.string.shape_bubble_round, 140f, body = "M70,6 C108,6 134,22 134,44 C134,66 108,82 70,82 C62,82 55,81 48,80 C38,90 26,94 14,95 C22,88 26,80 26,72 C13,65 6,55 6,44 C6,22 32,6 70,6 Z"),
        Shape("shape:bubble_think", R.string.shape_bubble_think, 140f, body = "M42,16 C52,4 74,4 82,12 C98,4 118,12 118,28 C134,32 136,56 118,60 C112,74 92,76 82,68 C70,78 50,76 46,66 C28,72 10,60 18,44 C6,30 22,12 42,16 Z M34,76 a8,8 0 1,0 0.1,0 Z M16,88 a5,5 0 1,0 0.1,0 Z"),
        Shape("shape:bubble_shout", R.string.shape_bubble_shout, 150f, body = "M34,22 L30,4 L56,16 L74,2 L88,16 L116,4 L114,22 L146,22 L126,40 L146,56 L118,60 L122,80 L94,70 L80,84 L64,72 L26,96 L38,68 L6,70 L22,50 L4,32 Z"),
        Shape("shape:burst", R.string.shape_burst, 100f, body = "M50,3 L59,18 L74,9 L75,26 L92,26 L83,41 L97,50 L83,59 L92,74 L75,74 L74,91 L59,82 L50,97 L41,82 L26,91 L25,74 L8,74 L17,59 L3,50 L17,41 L8,26 L25,26 L26,9 L41,18 Z"),
        Shape("shape:star", R.string.shape_star, 104f, body = "M52,5 Q55,5 57,10 L67,33 L92,36 Q101,37 95,43 L76,60 L82,86 Q84,95 76,91 L52,77 L28,91 Q20,95 22,86 L28,60 L9,43 Q3,37 12,36 L37,33 L47,10 Q49,5 52,5 Z"),
        Shape("shape:sparkle", R.string.shape_sparkle, 110f, body = "M44,8 Q50,48 88,54 Q50,60 44,98 Q38,60 4,54 Q38,48 44,8 Z M88,4 Q91,19 106,22 Q91,25 88,40 Q85,25 70,22 Q85,19 88,4 Z"),
        Shape("shape:heart", R.string.shape_heart, 112f, body = "M56,94 C24,70 6,52 6,31 C6,14 18,5 31,5 C42,5 51,11 56,21 C61,11 70,5 81,5 C94,5 106,14 106,31 C106,52 88,70 56,94 Z"),
        Shape("shape:bolt", R.string.shape_bolt, 80f, body = "M46,4 L10,54 Q7,59 13,59 L34,59 L24,94 Q24,99 29,95 L70,42 Q73,37 67,37 L46,37 L54,8 Q53,-1 46,4 Z"),
        Shape("shape:crown", R.string.shape_crown, 130f, body = "M12,28 Q12,20 19,25 L42,44 L60,12 Q65,5 70,12 L88,44 L111,25 Q118,20 118,28 L108,82 Q107,88 101,88 L29,88 Q23,88 22,82 Z")
    )

    private val byGlyph = all.associateBy { it.glyph }

    fun find(glyph: String): Shape? = byGlyph[glyph]

    /** Only for stickers: a title can say anything. */
    internal fun find(picture: Picture.Text): Shape? = if (picture.look == null) byGlyph[picture.text] else null

    internal fun measure(shape: Shape, size: Float, canvasW: Int, canvasH: Int): Pair<Int, Int> {
        val scale = scale(shape, size, canvasW, canvasH)
        return ceil((shape.width + MARGIN * 2) * scale).toInt() to ceil((HIGH + MARGIN * 2) * scale).toInt()
    }

    private fun scale(shape: Shape, size: Float, canvasW: Int, canvasH: Int): Float =
        // Wide ones are lower, so that all look equally big beside each other.
        minOf(canvasW, canvasH) * size * 1.15f / HIGH * minOf(1f, 150f / shape.width).coerceAtLeast(0.7f)

    internal fun paint(shape: Shape, size: Float, color: Int, canvasW: Int, canvasH: Int): Bitmap {
        val (width, height) = measure(shape, size, canvasW, canvasH)
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = scale(shape, size, canvasW, canvasH)
        canvas.scale(scale, scale)
        canvas.translate(MARGIN, MARGIN)
        val body = shape.body?.let(PathParser::createPathFromPathData)
        val lines = shape.lines?.let(PathParser::createPathFromPathData)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        if (shape.opacity == 1f) {
            paint.color = EdgeColor
            // One soft shadow lifts it off the video.
            paint.setShadowLayer(4f, 0f, 2.5f, Color.argb(110, 0, 0, 0))
            draw(canvas, body, lines, shape.line, paint, EDGE)
            paint.clearShadowLayer()
        }
        paint.color = color
        paint.alpha = (Color.alpha(color) * shape.opacity).toInt()
        draw(canvas, body, lines, shape.line, paint, 0f)
        return bitmap
    }

    private fun draw(canvas: Canvas, body: Path?, lines: Path?, line: Float, paint: Paint, edge: Float) {
        if (body != null) {
            paint.style = if (edge > 0) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
            paint.strokeWidth = edge * 2
            canvas.drawPath(body, paint)
        }
        if (lines != null) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = line + edge * 2
            canvas.drawPath(lines, paint)
        }
    }
}
