package com.trinity.sample.camera

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.StringRes
import com.trinity.sample.R
import com.trinity.sample.engine.MediaImages
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** A place or a colour to stand in front of, drawn by the app itself for any shape of picture. */
internal class Backdrop(val id: String, @param:StringRes val label: Int, private val draw: Easel.() -> Unit) {
    fun paint(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { Easel(Canvas(it), width.toFloat(), height.toFloat()).draw() }
}

/** What the backdrops are drawn with. [unit] is the short side. */
internal class Easel(val canvas: Canvas, val w: Float, val h: Float) {
    val unit = minOf(w, h)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    private fun fresh() = paint.apply { reset(); flags = Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG }

    /** Colours from the top to the bottom, each with its place 0..1. */
    fun sky(vararg stops: Pair<Float, Int>) {
        canvas.drawRect(0f, 0f, w, h, fresh().apply { shader = down(0f, h, *stops) })
    }

    fun down(from: Float, to: Float, vararg stops: Pair<Float, Int>) =
        LinearGradient(0f, from, 0f, to, IntArray(stops.size) { stops[it].second }, FloatArray(stops.size) { stops[it].first }, Shader.TileMode.CLAMP)

    /** Light that fades out from the middle. */
    fun glow(x: Float, y: Float, radius: Float, color: Int, tall: Float = 1f) {
        // Eased, because a straight fade shows where it ends.
        val steps = 8
        val colors = IntArray(steps + 1) { i -> fade(color, (cos(PI * i / steps).toFloat() * 0.5f + 0.5f).pow(1.4f)) }
        val shade = RadialGradient(0f, 0f, radius, colors, null, Shader.TileMode.CLAMP)
        shade.setLocalMatrix(Matrix().apply { setScale(1f, tall); postTranslate(x, y) })
        canvas.drawRect(x - radius, y - radius * tall, x + radius, y + radius * tall, fresh().apply { shader = shade })
    }

    fun disc(x: Float, y: Float, radius: Float, color: Int, soft: Float = 0f) = canvas.drawCircle(x, y, radius, soft(color, soft))

    fun shape(path: Path, color: Int, soft: Float = 0f, shade: Shader? = null) = canvas.drawPath(path, soft(color, soft).apply { shader = shade })

    fun line(path: Path, color: Int, wide: Float, soft: Float = 0f) =
        canvas.drawPath(path, soft(color, soft).apply { style = Paint.Style.STROKE; strokeWidth = wide; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })

    private fun soft(color: Int, soft: Float) = fresh().apply { this.color = color; if (soft > 0f) maskFilter = BlurMaskFilter(soft, BlurMaskFilter.Blur.NORMAL) }

    companion object {
        fun fade(color: Int, share: Float) = Color.argb((Color.alpha(color) * share).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}

internal object Backdrops {
    val places = listOf(
        Backdrop("sunset", R.string.backdrop_sunset) { sunset() }, Backdrop("light", R.string.backdrop_light) { light() },
        Backdrop("city", R.string.backdrop_city) { city() }, Backdrop("clouds", R.string.backdrop_clouds) { clouds() },
        Backdrop("neon", R.string.backdrop_neon) { neon() }, Backdrop("studio", R.string.backdrop_studio) { studio() }
    )
    val colours = listOf(
        plain("white", R.string.backdrop_white, 0xFFFFFFFF, 0xFFECEAF0), plain("dark", R.string.backdrop_dark, 0xFF2B2733, 0xFF121016),
        plain("peach", R.string.backdrop_peach, 0xFFFFC98F, 0xFFF2698B), plain("ocean", R.string.backdrop_ocean, 0xFF7FE3E0, 0xFF2D6FD8),
        plain("violet", R.string.backdrop_violet, 0xFFC79BFF, 0xFF5B34D6)
    )
    val all = places + colours

    /** Null for what this version does not know. */
    fun find(id: String?): Backdrop? = all.find { it.id == id }

    /** The person's own picture, the right way up, cut to fill. Null if it is gone or is no picture. */
    fun photo(path: String, width: Int, height: Int): Bitmap? {
        val (w, h) = MediaImages.size(path) ?: return null
        val scale = max(width / w.toFloat(), height / h.toFloat())
        // A panorama is read larger than it is shown, but never so large that the memory is not enough.
        val longest = (max(w, h) * minOf(scale, 1f)).toInt().coerceIn(1, 4096)
        val picture = MediaImages.load(path, longest) ?: return null
        val cut = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val fill = max(width / picture.width.toFloat(), height / picture.height.toFloat())
        val left = (width - picture.width * fill) / 2
        val top = (height - picture.height * fill) / 2
        // What is clear in the picture is white and not black.
        cut.eraseColor(Color.WHITE)
        Canvas(cut).drawBitmap(picture, null, RectF(left, top, left + picture.width * fill, top + picture.height * fill), Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
        picture.recycle()
        return cut
    }

    private fun plain(id: String, @StringRes label: Int, top: Long, bottom: Long) = Backdrop(id, label) { sky(0f to top.toInt(), 1f to bottom.toInt()) }

    private fun c(argb: Long) = argb.toInt()

    /** Hills behind hills in the last sun. */
    private fun Easel.sunset() {
        sky(0f to c(0xFF4B3A86), 0.28f to c(0xFFB4568F), 0.48f to c(0xFFF98A6B), 0.62f to c(0xFFFFC77A), 1f to c(0xFFFFE0A3))
        val sunX = w * 0.7f
        val sunY = h * 0.5f
        glow(sunX, sunY, unit * 0.95f, c(0xB0FFE3A1))
        disc(sunX, sunY, unit * 0.12f, c(0xFFFFF4D2), unit * 0.012f)
        // Thin clouds, lit from below.
        val random = Random(7)
        repeat(9) {
            val y = h * (0.1f + 0.036f * it)
            glow(w * random.nextFloat(), y, unit * (0.3f + 0.3f * random.nextFloat()), c(0x50FFD0B0), 0.05f)
        }
        val hills = listOf(0.60f to c(0xFFD9738A), 0.67f to c(0xFFA6538A), 0.75f to c(0xFF6E3D7C), 0.86f to c(0xFF3B2558))
        hills.forEachIndexed { i, (level, color) ->
            val path = Path().apply {
                moveTo(0f, h)
                var x = 0f
                while (x <= w + 4f) {
                    val at = x / unit
                    val wave = sin(at * (2.3f + i * 0.8f) + i * 2.1f) * 0.055f + sin(at * (5.9f + i) + i) * 0.02f + sin(at * 13f + i * 3f) * 0.005f
                    lineTo(x, h * level - wave * unit)
                    x += 4f
                }
                lineTo(w, h)
                close()
            }
            // Mist lies in the valleys.
            shape(path, Color.WHITE, 0f, down(h * level - unit * 0.07f, h * level + unit * 0.3f, 0f to color, 1f to mix(color, c(0xFFFFB98C), 0.35f - i * 0.08f)))
        }
    }

    /** Morning sun through a window onto a wall, with the shadow of a palm. */
    private fun Easel.light() {
        sky(0f to c(0xFFD9BFA6), 1f to c(0xFFC4A58B))
        glow(w * 0.35f, h * 0.35f, max(w, h) * 0.75f, c(0x55FFF0DC))
        val lean = 0.32f
        val pane = unit * 0.46f
        canvas.save()
        canvas.translate(w * 0.5f, h * 0.42f)
        for (row in -1..1) for (column in -1..0) {
            val left = column * (pane + unit * 0.05f) + unit * 0.03f
            val top = (row - 0.5f) * (pane * 1.15f + unit * 0.05f)
            val path = Path().apply {
                moveTo(left, top + left * lean); lineTo(left + pane, top + (left + pane) * lean)
                lineTo(left + pane, top + pane * 1.15f + (left + pane) * lean); lineTo(left, top + pane * 1.15f + left * lean); close()
            }
            shape(path, c(0xC8FFEFD2), unit * 0.012f)
        }
        canvas.restore()
        frond(w * 1.02f, h * 0.86f, -2.25f, unit * 1.05f)
        frond(w * 0.98f, h * 0.98f, -2.75f, unit * 0.85f)
        frond(w * 0.02f, h * 0.02f, 0.75f, unit * 0.7f)
    }

    /** The shadow of a palm leaf that grows from a place in a direction. */
    private fun Easel.frond(x: Float, y: Float, turn: Float, long: Float) {
        val path = Path()
        for (i in 2..22) {
            val at = i / 22f
            val bend = turn + at * 0.5f
            val stemX = x + cos(bend) * long * at
            val stemY = y + sin(bend) * long * at
            val leaf = long * 0.42f * sin((at * 0.86f + 0.1f) * PI.toFloat())
            for (side in intArrayOf(-1, 1)) {
                val way = bend + side * (1.05f - at * 0.55f)
                val tipX = stemX + cos(way) * leaf
                val tipY = stemY + sin(way) * leaf + leaf * 0.12f
                val wide = long * 0.017f
                val acrossX = -sin(way) * wide
                val acrossY = cos(way) * wide
                val midX = (stemX + tipX) / 2
                val midY = (stemY + tipY) / 2
                path.moveTo(stemX, stemY)
                path.quadTo(midX + acrossX, midY + acrossY, tipX, tipY)
                path.quadTo(midX - acrossX, midY - acrossY, stemX, stemY)
            }
        }
        shape(path, c(0x70694A38), unit * 0.008f)
    }

    /** Lights of a town at night, far out of focus. */
    private fun Easel.city() {
        sky(0f to c(0xFF0B1030), 0.5f to c(0xFF25204F), 0.8f to c(0xFF4A2A5C), 1f to c(0xFF1A1430))
        glow(w * 0.3f, h * 0.7f, max(w, h) * 0.55f, c(0x70FF8A5C))
        glow(w * 0.85f, h * 0.6f, max(w, h) * 0.4f, c(0x553FA0FF))
        val random = Random(21)
        val lights = longArrayOf(0xFFFFB45C, 0xFFFFD28A, 0xFFFF7A6B, 0xFF6FB8FF, 0xFFFFE9C4, 0xFFC58BFF, 0xFF62E0D0)
        val count = (130 * (w * h) / (unit * unit * 1.78f)).toInt()
        repeat(count) {
            // More and smaller ones near the horizon.
            val spread = random.nextFloat()
            val away = 0.02f * (random.nextFloat() - 0.5f) + 0.5f * spread * spread * (if (random.nextFloat() < 0.6f) -1f else 0.62f)
            val y = h * (0.64f + away)
            val radius = unit * (0.012f + 0.075f * spread * (0.35f + 0.65f * random.nextFloat()))
            val color = lights[random.nextInt(lights.size)].toInt()
            val x = w * random.nextFloat()
            val bright = 0.16f + 0.5f * random.nextFloat() * (1.1f - spread)
            disc(x, y, radius, Easel.fade(color, bright), radius * 0.07f)
            // A lens draws its discs brighter at the rim.
            val rim = Path().apply { addCircle(x, y, radius * 0.93f, Path.Direction.CW) }
            line(rim, Easel.fade(color, bright * 0.7f), radius * 0.09f, radius * 0.05f)
        }
    }

    /** Above the clouds in the evening. */
    private fun Easel.clouds() {
        sky(0f to c(0xFF5E93DE), 0.4f to c(0xFFA3C2F0), 0.68f to c(0xFFF5CBDA), 1f to c(0xFFFFE0CC))
        glow(w * 0.76f, h * 0.3f, unit * 0.9f, c(0xB0FFF0D2))
        val random = Random(11)
        // From far and small to near and large. The tops are lit, the feet lie in the mist.
        val banks = listOf(Triple(0.47f, 0.55f, 0xFFF7D9E2), Triple(0.60f, 0.8f, 0xFFFBE6E8), Triple(0.75f, 1.1f, 0xFFFFF1EC), Triple(0.92f, 1.5f, 0xFFFFFBF8))
        for ((level, size, lit) in banks) {
            val path = Path()
            var x = -unit * 0.1f
            while (x < w + unit * 0.1f) {
                val heap = (sin(x / unit * 4.4f / size + level * 23f) * 0.5f + 0.5f).pow(1.5f)
                val radius = unit * (0.05f + 0.07f * heap + 0.03f * random.nextFloat()) * size
                path.addCircle(x, h * level - unit * 0.13f * heap * size, radius, Path.Direction.CW)
                path.addCircle(x + radius * 0.4f, h * level + radius * 0.3f, radius * 1.3f, Path.Direction.CW)
                x += radius * 0.8f
            }
            path.addRect(-unit, h * level, w + unit, h + unit, Path.Direction.CW)
            val top = h * level - unit * 0.24f * size
            shape(path, Color.WHITE, unit * 0.013f * size, down(top, top + unit * 0.6f * size, 0f to lit.toInt(), 0.45f to mix(lit.toInt(), c(0xFFE2A9C6), 0.55f), 1f to c(0xFFC9B4E4)))
        }
    }

    /** Glowing tubes on a dark wall. */
    private fun Easel.neon() {
        sky(0f to c(0xFF1B0F33), 0.6f to c(0xFF2A1145), 1f to c(0xFF0D0820))
        glow(w * 0.18f, h * 0.35f, max(w, h) * 0.55f, c(0x80FF3D9A))
        glow(w * 0.88f, h * 0.55f, max(w, h) * 0.55f, c(0x7030C8FF))
        fun tube(path: Path, color: Int) {
            line(path, Easel.fade(color, 0.35f), unit * 0.09f, unit * 0.05f)
            line(path, Easel.fade(color, 0.85f), unit * 0.026f, unit * 0.012f)
            line(path, mix(color, Color.WHITE, 0.75f), unit * 0.011f)
        }
        val x = w * 0.5f
        val y = max(h * 0.36f, unit * 0.47f)
        tube(Path().apply { addArc(RectF(x - unit * 0.4f, y - unit * 0.4f, x + unit * 0.4f, y + unit * 0.4f), 120f, 318f) }, c(0xFFFF4FA8))
        tube(Path().apply { addArc(RectF(x - unit * 0.33f, y - unit * 0.33f, x + unit * 0.33f, y + unit * 0.33f), 300f, 215f) }, c(0xFF45D4FF))
        for ((side, color) in listOf(0.07f to c(0xFF9B6BFF), 0.93f to c(0xFFFF4FA8))) {
            tube(Path().apply { moveTo(w * side, h * 0.12f); lineTo(w * side, h * 0.72f) }, color)
        }
        // The floor shines.
        canvas.drawRect(0f, h * 0.8f, w, h, Paint().apply { shader = down(h * 0.8f, h, 0f to c(0xFF1C0D30), 0.08f to c(0xFF35164F), 1f to c(0xFF100820)); isDither = true })
        glow(w * 0.3f, h * 0.84f, unit * 0.6f, c(0x66FF4FA8), 0.12f)
        glow(w * 0.75f, h * 0.86f, unit * 0.5f, c(0x5545D4FF), 0.12f)
    }

    /** A paper roll in a photographer's room, with one lamp on it. */
    private fun Easel.studio() {
        sky(0f to c(0xFF6B5A72), 0.7f to c(0xFF836C82), 0.8f to c(0xFF947A8B), 1f to c(0xFF75606F))
        glow(w * 0.5f, h * 0.36f, unit * 1.05f, c(0xD0E8C9C6), 1.15f)
        glow(w * 0.5f, h * 0.92f, unit * 0.9f, c(0x70F3DAD0), 0.2f)
        // Darker to the corners, as with a real lamp.
        val far = max(w, h) * 0.78f
        val shade = RadialGradient(w * 0.5f, h * 0.42f, far, intArrayOf(0, 0, c(0x7A1E1524)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, Paint().apply { shader = shade; isDither = true })
    }

    private fun mix(a: Int, b: Int, share: Float): Int {
        val s = share.coerceIn(0f, 1f)
        fun part(from: Int, to: Int) = (from + (to - from) * s).toInt()
        return Color.rgb(part(Color.red(a), Color.red(b)), part(Color.green(a), Color.green(b)), part(Color.blue(a), Color.blue(b)))
    }
}
