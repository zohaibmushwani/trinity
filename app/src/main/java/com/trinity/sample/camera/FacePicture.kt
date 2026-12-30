package com.trinity.sample.camera

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader

/** Draws effects without OpenGL, with the same parts at the same places: for the pictures in the panel. */
internal object FacePicture {
    /** [effect] on a calm drawn face, as large as a choice in the panel. */
    fun choice(effect: FaceEffect?, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { light(width, height) }
        val pose = FacePose().apply {
            x = 0.5f
            // Room for ears and crowns above, and for the name below.
            y = 0.5f * height / width
            size = 0.45f
            yaw = 0.16f
            roll = -0.05f
            turn()
        }
        val points = drawnPoints(pose)
        drawFace(canvas, points, pose, width.toFloat())
        if (effect != null) {
            val face = still(points)
            wear(canvas, effect, face, CHOICE_SECONDS, width, height, (width * 3).coerceAtMost(ArtSheet.SIDE))
        }
        return bitmap
    }

    /** [makeup] on the same face, near enough to see the eyes and the lips. */
    fun choice(makeup: Makeup?, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { light(width, height) }
        val pose = FacePose().apply {
            x = 0.5f
            y = 0.37f * height / width
            size = 0.72f
            yaw = 0.12f
            turn()
        }
        val points = drawnPoints(pose)
        drawFace(canvas, points, pose, width.toFloat(), wideEyes = 0.15f)
        if (makeup != null) {
            val mesh = MakeupMesh()
            mesh.add(makeup, still(points), 1f, height / width.toFloat())
            val places = FloatArray(mesh.count * 2) { mesh.corners[it / 2 * MakeupMesh.SIZE + it % 2] * if (it % 2 == 0) width else height }
            val colors = IntArray(mesh.count) {
                val at = it * MakeupMesh.SIZE
                fun part(c: Int) = ((1 + (mesh.corners[at + 4 + c] - 1) * mesh.corners[at + 2]) * 255).toInt().coerceIn(0, 255)
                Color.rgb(part(0), part(1), part(2))
            }
            canvas.drawVertices(
                Canvas.VertexMode.TRIANGLES, places.size, places, 0, null, 0, colors, 0, null, 0, 0,
                Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) }
            )
        }
        return bitmap
    }

    /** A light behind the head, so that dark hair and golden things both stand out. */
    private fun Canvas.light(width: Int, height: Int) = drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply {
        shader = RadialGradient(
            width * 0.5f, height * 0.36f, height * 0.75f, intArrayOf(0xFFA9C4E8.toInt(), 0xFF6E86C4.toInt(), 0xFF3B3672.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
    })

    /** The points that the finder would give for the calm face in [pose]. [mouth] opens it, 0..1. */
    fun drawnPoints(pose: FacePose, mouth: Float = 0f): FloatArray {
        val calm = FaceMap.calmFace
        val points = FloatArray(calm.size)
        for (i in 0 until FaceMap.COUNT) {
            // The lower lip and the jaw go down.
            val isLow = i == FaceMap.LOWER_LIP || i in FaceMap.MOUTH_RIGHT + 1 until FaceMap.lips.last + 1 || i in FaceMap.CHIN - 6..FaceMap.CHIN + 6
            val hy = calm[i * 3 + 1] + if (isLow) 0.2f * mouth else 0f
            points[i * 3] = pose.pictureX(calm[i * 3], hy, calm[i * 3 + 2])
            points[i * 3 + 1] = pose.pictureY(calm[i * 3], hy, calm[i * 3 + 2])
            points[i * 3 + 2] = pose.pictureZ(calm[i * 3], hy, calm[i * 3 + 2])
        }
        return points
    }

    /** A tracked face that stands still. */
    fun still(points: FloatArray): TrackedFace = TrackedFace().apply {
        val colors = floatArrayOf(0.89f, 0.72f, 0.61f, 0.79f, 0.38f, 0.37f)
        start(1, points, colors, 0L, 0L)
        for (ns in 100_000_000L..700_000_000L step 100_000_000L) {
            found(points, colors, ns)
            moveTo(ns)
        }
    }

    /** Draws [effect] on [face] in a picture of [width] x [height]. */
    fun wear(canvas: Canvas, effect: FaceEffect, face: TrackedFace, seconds: Float, width: Int, height: Int, sheetSide: Int = ArtSheet.SIDE) {
        val sheet = effect.sheet.paint(sheetSide)
        val mesh = StickerMesh()
        mesh.add(effect, face, seconds, 1f, height / width.toFloat())
        val places = FloatArray(mesh.corners * 2) { mesh.places[it] * if (it % 2 == 0) width else height }
        val pictures = FloatArray(mesh.corners * 2) { mesh.pictures[it] * sheetSide }
        val colors = IntArray(mesh.corners) {
            val light = (mesh.tones[it * 2 + 1] * 255).toInt().coerceIn(0, 255)
            Color.argb((mesh.tones[it * 2] * 255).toInt().coerceIn(0, 255), light, light, light)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(sheet, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(Matrix()) }
        }
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, places.size, places, 0, pictures, 0, colors, 0, null, 0, 0, paint)
        sheet.recycle()
    }

    /** A plain, friendly face from [points], whose places are in widths of the picture, [scale] pixels each. */
    fun drawFace(canvas: Canvas, points: FloatArray, pose: FacePose, scale: Float, wideEyes: Float = 1.3f) {
        fun x(i: Int) = points[i * 3] * scale
        fun y(i: Int) = points[i * 3 + 1] * scale
        val size = pose.size * scale
        fun head(hx: Float, hy: Float, hz: Float) = pose.pictureX(hx, hy, hz) * scale to pose.pictureY(hx, hy, hz) * scale

        /** A smooth closed line through points. */
        fun ring(range: IntRange, grow: Float = 0f, growDown: Float = grow): Path {
            val n = range.last - range.first + 1
            val cx = range.sumOf { x(it).toDouble() }.toFloat() / n
            val cy = range.sumOf { y(it).toDouble() }.toFloat() / n
            fun px(i: Int) = x(range.first + (i + n) % n).let { it + (it - cx) * grow }
            fun py(i: Int) = y(range.first + (i + n) % n).let { it + (it - cy) * growDown }
            return Path().apply {
                moveTo((px(0) + px(1)) / 2, (py(0) + py(1)) / 2)
                for (i in 1..n) quadTo(px(i), py(i), (px(i) + px(i + 1)) / 2, (py(i) + py(i + 1)) / 2)
                close()
            }
        }

        val skin = 0xFFE3B79B.toInt()
        val skinDark = 0xFFB97F66.toInt()
        val hair = 0xFF3B2A45.toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun fill(path: Path, color: Int = Color.BLACK, shader: Shader? = null, blur: Float = 0f) {
            paint.color = color
            paint.shader = shader
            paint.maskFilter = if (blur > 0f) BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) else null
            canvas.drawPath(path, paint)
        }

        // Hair behind, neck and shoulders.
        val (hairX, hairY) = head(0f, 0.12f, 0.35f)
        fill(Path().apply { addOval(hairX - size * 0.66f, hairY - size * 0.74f, hairX + size * 0.66f, hairY + size * 0.86f, Path.Direction.CW) }, hair)
        val chinX = x(FaceMap.CHIN)
        val chinY = y(FaceMap.CHIN)
        fill(Path().apply {
            moveTo(hairX - size * 0.26f, hairY + size * 0.3f); lineTo(hairX + size * 0.26f, hairY + size * 0.3f)
            lineTo(hairX + size * 0.24f, chinY + size * 0.4f); lineTo(hairX - size * 0.24f, chinY + size * 0.4f); close()
        }, shader = LinearGradient(0f, chinY - size * 0.1f, 0f, chinY + size * 0.4f, skinDark, skin, Shader.TileMode.CLAMP))
        fill(Path().apply {
            moveTo(hairX - size * 0.95f, chinY + size * 1.5f)
            cubicTo(hairX - size * 0.95f, chinY + size * 0.4f, hairX - size * 0.4f, chinY + size * 0.3f, hairX - size * 0.24f, chinY + size * 0.2f)
            quadTo(hairX, chinY + size * 0.42f, hairX + size * 0.24f, chinY + size * 0.2f)
            cubicTo(hairX + size * 0.4f, chinY + size * 0.3f, hairX + size * 0.95f, chinY + size * 0.4f, hairX + size * 0.95f, chinY + size * 1.5f)
            close()
        }, shader = LinearGradient(0f, chinY + size * 0.2f, 0f, chinY + size, 0xFF8F7BC8.toInt(), 0xFF5A4A92.toInt(), Shader.TileMode.CLAMP))

        // Ears, on the side that can be seen.
        for (side in listOf(-1, 1)) {
            val (ex, ey) = head(side * 0.5f, 0.12f, 0.36f)
            fill(Path().apply { addOval(ex - size * 0.075f, ey - size * 0.13f, ex + size * 0.075f, ey + size * 0.13f, Path.Direction.CW) }, skinDark)
        }

        val face = ring(FaceMap.oval, 0.02f)
        fill(face, shader = RadialGradient(
            x(FaceMap.NOSE_TIP) - size * 0.12f, y(FaceMap.BRIDGE), size * 0.95f, intArrayOf(0xFFF6D3BA.toInt(), skin, skinDark), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        ))
        canvas.save()
        canvas.clipPath(face)
        for (i in listOf(FaceMap.LEFT_CHEEK, FaceMap.RIGHT_CHEEK)) {
            fill(Path().apply { addCircle(x(i), y(i) + size * 0.05f, size * 0.12f, Path.Direction.CW) }, 0x40E0705E, blur = size * 0.06f)
        }
        canvas.restore()

        // Hair in front, parted at the side.
        fill(Path().apply {
            moveTo(x(FaceMap.oval.first + 8), y(8))
            for (i in listOf(6, 5, 4)) lineTo(x(i), y(i))
            val (partX, partY) = head(0.16f, -0.29f, -0.12f)
            quadTo(x(2), y(3), partX, partY)
            val (lockX, lockY) = head(-0.3f, -0.2f, 0f)
            quadTo(lockX, lockY, x(30), y(30))
            lineTo(x(28), y(28))
            val (leftX, leftY) = head(-0.64f, -0.3f, 0.3f)
            val (topLeftX, topLeftY) = head(-0.42f, -0.7f, 0.2f)
            val (topX, topY) = head(0f, -0.7f, 0.2f)
            val (topRightX, topRightY) = head(0.42f, -0.7f, 0.2f)
            val (rightX, rightY) = head(0.64f, -0.3f, 0.3f)
            cubicTo(leftX, leftY, topLeftX, topLeftY, topX, topY)
            cubicTo(topRightX, topRightY, rightX, rightY, x(8), y(8))
            close()
        }, shader = LinearGradient(0f, hairY - size * 0.75f, 0f, hairY + size * 0.2f, 0xFF6E5380.toInt(), hair, Shader.TileMode.CLAMP))

        // Eyes.
        for ((ringOf, iris) in listOf(FaceMap.leftEye to FaceMap.LEFT_IRIS, FaceMap.rightEye to FaceMap.RIGHT_IRIS)) {
            val eye = ring(ringOf, 0.23f * wideEyes, wideEyes)
            fill(eye, 0x66703A30, blur = size * 0.02f)
            fill(eye, 0xFFFFFBF7.toInt())
            canvas.save()
            canvas.clipPath(eye)
            fill(Path().apply { addCircle(x(iris), y(iris), size * 0.05f, Path.Direction.CW) }, 0xFF6A4630.toInt())
            fill(Path().apply { addCircle(x(iris), y(iris), size * 0.026f, Path.Direction.CW) }, 0xFF1A0F14.toInt())
            fill(Path().apply { addCircle(x(iris) - size * 0.014f, y(iris) - size * 0.014f, size * 0.01f, Path.Direction.CW) }, Color.WHITE)
            canvas.restore()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = size * 0.012f
            fill(eye, 0xFF4A2A2A.toInt())
            paint.style = Paint.Style.FILL
        }
        fill(ring(FaceMap.leftBrow, -0.12f), hair)
        fill(ring(FaceMap.rightBrow, -0.12f), hair)

        // Nose and mouth.
        val nostrils = FaceMap.LEFT_NOSTRIL to FaceMap.RIGHT_NOSTRIL
        fill(Path().apply {
            moveTo(x(nostrils.first), y(nostrils.first))
            quadTo(x(FaceMap.NOSE_BASE), y(FaceMap.NOSE_BASE) + size * 0.05f, x(nostrils.second), y(nostrils.second))
            quadTo(x(FaceMap.NOSE_BASE), y(FaceMap.NOSE_BASE) + size * 0.01f, x(nostrils.first), y(nostrils.first))
        }, 0xB38A4A3A.toInt(), blur = size * 0.01f)
        fill(Path().apply { addCircle(x(FaceMap.NOSE_TIP) - size * 0.02f, y(FaceMap.NOSE_TIP) - size * 0.02f, size * 0.03f, Path.Direction.CW) }, 0x80FFFFFF.toInt(), blur = size * 0.02f)
        fill(ring(FaceMap.lips), 0xFFC9605F.toInt())
        val open = y(FaceMap.LOWER_LIP) - y(FaceMap.UPPER_LIP) - FaceMap.calmMouth * size
        fill(Path().apply {
            moveTo(x(FaceMap.MOUTH_LEFT) + size * 0.02f, y(FaceMap.MOUTH_LEFT))
            quadTo(x(FaceMap.UPPER_LIP), y(FaceMap.UPPER_LIP) + size * 0.015f, x(FaceMap.MOUTH_RIGHT) - size * 0.02f, y(FaceMap.MOUTH_RIGHT))
            quadTo(x(FaceMap.UPPER_LIP), y(FaceMap.UPPER_LIP) + size * 0.045f + maxOf(open, 0f) * 2, x(FaceMap.MOUTH_LEFT) + size * 0.02f, y(FaceMap.MOUTH_LEFT))
        }, 0xFF6B2230.toInt())
        // The light falls from above, so the neck lies in the shade of the chin.
        fill(Path().apply { addOval(chinX - size * 0.22f, chinY + size * 0.0f, chinX + size * 0.22f, chinY + size * 0.1f, Path.Direction.CW) }, 0x33401818, blur = size * 0.04f)
    }

    /** A moment at which every effect shows what it does. */
    private const val CHOICE_SECONDS = 41.05f
}
