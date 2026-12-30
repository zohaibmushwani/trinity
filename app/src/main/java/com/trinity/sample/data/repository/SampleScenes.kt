package com.trinity.sample.data.repository

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import java.io.File
import kotlin.math.sin

/** Pictures for someone who wants to try the editor without a video of their own. The app paints them itself. */
object SampleScenes {
    enum class Scene { MORNING, SEA, NIGHT }

    private const val WIDTH = 720
    private const val HEIGHT = 1280

    /** Writes the pictures into [dir] and returns them in the order of [Scene]. */
    fun write(dir: File): List<File> = Scene.entries.map { scene ->
        File(dir, "sample_${scene.name.lowercase()}.jpg").also { file ->
            if (file.length() == 0L) {
                val picture = paint(scene)
                file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                picture.recycle()
            }
        }
    }

    fun paint(scene: Scene, width: Int = WIDTH, height: Int = HEIGHT): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(width / WIDTH.toFloat(), height / HEIGHT.toFloat())
        when (scene) {
            Scene.MORNING -> morning(canvas)
            Scene.SEA -> sea(canvas)
            Scene.NIGHT -> night(canvas)
        }
        return bitmap
    }

    private fun morning(canvas: Canvas) {
        sky(canvas, 0xFF3D2A6E, 0xFFE5668A, 0xFFFFC46B)
        light(canvas, 470f, 620f, 420f, 0xFFFFF1C2)
        canvas.drawCircle(470f, 620f, 92f, fill(0xFFFFF4D6))
        hills(canvas, 760f, 70f, 190f, 0.4f, 0xFFB4567F)
        hills(canvas, 880f, 60f, 150f, 2.1f, 0xFF7A3D74)
        hills(canvas, 1010f, 48f, 120f, 0.9f, 0xFF43285C)
        for (i in 0..8) tree(canvas, 30f + i * 86f, 1120f + 26f * sin(i * 1.9f), 74f + 34f * (i % 3), 0xFF24183F)
        hills(canvas, 1150f, 20f, 210f, 0f, 0xFF24183F)
    }

    private fun sea(canvas: Canvas) {
        sky(canvas, 0xFF1583B8, 0xFF6CD0DE, 0xFFFFE9B8)
        light(canvas, 220f, 330f, 340f, 0xFFFFFFFF)
        canvas.drawCircle(220f, 330f, 66f, fill(0xFFFFFDF2))
        val colours = longArrayOf(0xFF1FA3B5, 0xFF14879F, 0xFF0D6C88, 0xFF0A526E, 0xFF083E57)
        colours.forEachIndexed { i, colour -> hills(canvas, 690f + i * 96f, 16f + i * 5f, 70f + i * 16f, i * 1.3f, colour) }
        // A small boat.
        canvas.drawPath(shape(430f to 700f, 430f to 540f, 540f to 690f), fill(0xFFFFFFFF))
        canvas.drawPath(shape(416f to 700f, 416f to 580f, 346f to 692f), fill(0xFFFF8A6B))
        canvas.drawPath(shape(330f to 706f, 556f to 706f, 520f to 752f, 366f to 752f), fill(0xFF23405C))
        hills(canvas, 748f, 12f, 60f, 0.4f, 0xFF14879F)
        hills(canvas, 882f, 24f, 90f, 2.6f, 0xFF0D6C88)
        hills(canvas, 978f, 30f, 110f, 3.9f, 0xFF0A526E)
        hills(canvas, 1080f, 34f, 130f, 5.2f, 0xFF083E57)
    }

    private fun night(canvas: Canvas) {
        sky(canvas, 0xFF0B1038, 0xFF3B2A80, 0xFFB04A9A)
        for (i in 0 until 70) canvas.drawCircle(i * 97 % 720f, i * 53 % 560f, 1.5f + i % 3, fill(0xFFFFFFFF, 90 + i * 37 % 150))
        light(canvas, 540f, 250f, 230f, 0xFFFFF3CF)
        canvas.drawCircle(540f, 250f, 70f, fill(0xFFFFF8E4))
        val lit = longArrayOf(0xFFFFD166, 0xFFFF9F6B, 0xFF7FD8FF)
        for (row in 0..1) for (i in 0..7) {
            val left = i * 100f - 20f + row * 40f
            val top = 620f + row * 190f + (i * 131 + row * 71) % 230
            canvas.drawRect(left, top, left + 92f, 1280f, fill(if (row == 0) 0xFF2B2260 else 0xFF140F33))
            for (floor in 0..11) for (window in 0..2) {
                if ((i * 7 + floor * 5 + window * 3 + row) % 4 == 0) continue
                val x = left + 14f + window * 25f
                val y = top + 20f + floor * 42f
                canvas.drawRect(x, y, x + 14f, y + 20f, fill(lit[(i + floor + window) % 3], if (row == 0) 120 else 230))
            }
        }
    }

    private fun sky(canvas: Canvas, top: Long, middle: Long, bottom: Long) = canvas.drawRect(0f, 0f, 720f, 1280f, Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, 900f, intArrayOf(top.toInt(), middle.toInt(), bottom.toInt()), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    })

    private fun light(canvas: Canvas, x: Float, y: Float, radius: Float, colour: Long) = canvas.drawCircle(x, y, radius, Paint().apply {
        shader = RadialGradient(x, y, radius, colour.toInt() and 0xFFFFFF or (0xB0 shl 24), colour.toInt() and 0xFFFFFF, Shader.TileMode.CLAMP)
    })

    private fun hills(canvas: Canvas, y: Float, high: Float, wide: Float, shift: Float, colour: Long) {
        val path = Path().apply {
            moveTo(0f, HEIGHT.toFloat())
            for (x in 0..WIDTH step 6) lineTo(x.toFloat(), y + high * sin(x / wide + shift) + high * 0.4f * sin(x / wide * 2.3f + shift * 2))
            lineTo(WIDTH.toFloat(), HEIGHT.toFloat())
            close()
        }
        canvas.drawPath(path, fill(colour))
    }

    private fun tree(canvas: Canvas, x: Float, foot: Float, high: Float, colour: Long) {
        for (i in 0..2) {
            val y = foot - high * i * 0.42f
            canvas.drawPath(shape(x - high * (0.44f - i * 0.1f) to y, x + high * (0.44f - i * 0.1f) to y, x to y - high * 0.8f), fill(colour))
        }
    }

    private fun shape(vararg points: Pair<Float, Float>) = Path().apply {
        points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
        close()
    }

    private fun fill(colour: Long, alpha: Int = 255) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colour.toInt()
        this.alpha = alpha
    }
}
