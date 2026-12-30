package com.trinity.sample.camera

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The drawings of the face effects. All of them are made here, from shapes, light and single hairs. */
internal object FaceArt {
    // Animals

    fun catEar(canvas: Canvas) = canvas.fadedBelow(250f, 270f, 0.76f) {
        val outer = path { moveTo(26f, 268f); cubicTo(22f, 170f, 40f, 70f, 82f, 24f); cubicTo(92f, 12f, 104f, 14f, 114f, 24f); cubicTo(170f, 76f, 214f, 150f, 232f, 268f); close() }
        fur(outer, 0xFFE9A15F.toInt(), 0xFF7A3F1E.toInt(), 0xFFFFD9A6.toInt(), length = 24f, count = 420, toward = -95f, seed = 4)
        val inner = path { moveTo(64f, 268f); cubicTo(58f, 190f, 68f, 110f, 98f, 66f); cubicTo(146f, 116f, 178f, 180f, 188f, 268f); close() }
        fill(inner, down(60f, 268f, 0xFFD9707D.toInt(), 0xFFF7A9A8.toInt(), 0xFFFFD0C4.toInt()))
        glow(inner, 0x8C5A1E2A.toInt(), 13f, isInside = true)
        // Long light hairs that grow out of the ear.
        val random = Random(9)
        repeat(38) {
            val isLeft = it % 2 == 0
            val x = if (isLeft) 52f + random.nextFloat() * 40 else 200f - random.nextFloat() * 46
            val y = 268f - random.nextFloat() * 110
            hair(x, y, (if (isLeft) -66f else -114f) + random.nextFloat() * 22 - 11, 60f + random.nextFloat() * 44, 5f, mix(0xFFFFF3E2.toInt(), 0xFFF3C795.toInt(), random.nextFloat()), if (isLeft) 14f else -14f)
        }
    }

    fun catNose(canvas: Canvas) = canvas.run {
        val shape = path { moveTo(75f, 96f); cubicTo(52f, 86f, 20f, 56f, 20f, 36f); cubicTo(20f, 16f, 48f, 14f, 75f, 18f); cubicTo(102f, 14f, 130f, 16f, 130f, 36f); cubicTo(130f, 56f, 98f, 86f, 75f, 96f); close() }
        glow(shape, 0x59401018, 8f, dy = 4f)
        fill(shape, down(14f, 96f, 0xFFFFB3BA.toInt(), 0xFFF07F91.toInt(), 0xFFC2516B.toInt()))
        glow(shape, 0x80993049.toInt(), 8f, isInside = true)
        softDot(52f, 34f, 22f, 11f, 0xD9FFFFFF.toInt(), 5f)
        dot(47f, 31f, 9f, 4.5f, Color.WHITE)
        softDot(52f, 60f, 10f, 7f, 0x99702338.toInt(), 3f)
        softDot(98f, 60f, 10f, 7f, 0x99702338.toInt(), 3f)
    }

    /** Those on the left; they grow from the right edge. */
    fun whiskers(canvas: Canvas) = canvas.run {
        val from = arrayOf(floatArrayOf(300f, 74f), floatArrayOf(308f, 102f), floatArrayOf(300f, 130f))
        val angles = floatArrayOf(193f, 181f, 168f)
        for (pass in 0..1) for (i in 0..2) {
            val (x, y) = from[i]
            if (pass == 0) hair(x, y + 3, angles[i], 280f, 8f, 0x4D2A1410, if (i == 0) -26f else 22f)
            else {
                dot(x, y, 6f, 6f, 0xB35A3626.toInt())
                hair(x, y, angles[i], 284f, 7f, Color.WHITE, if (i == 0) -26f else 22f)
            }
        }
    }

    fun dogEar(canvas: Canvas) = canvas.run {
        val outer = path { moveTo(236f, 40f); cubicTo(200f, 12f, 130f, 16f, 90f, 48f); cubicTo(40f, 90f, 18f, 190f, 26f, 264f); cubicTo(32f, 330f, 84f, 356f, 122f, 330f); cubicTo(172f, 294f, 176f, 200f, 204f, 140f); cubicTo(218f, 108f, 240f, 80f, 236f, 40f); close() }
        glow(outer, 0x592A140A, 12f, dx = 6f, dy = 6f)
        fur(outer, 0xFFA8693C.toInt(), 0xFF4A2412.toInt(), 0xFFD69B63.toInt(), length = 30f, count = 620, toward = 100f, seed = 7)
        // The fold, and the light on its bend.
        val fold = path { moveTo(214f, 60f); cubicTo(170f, 44f, 126f, 60f, 96f, 96f) }
        softLine(fold, 0x80FFD7A0.toInt(), 26f, 12f)
        val shade = path { moveTo(196f, 128f); cubicTo(172f, 200f, 166f, 280f, 112f, 326f) }
        softLine(shade, 0x99301508.toInt(), 30f, 14f)
    }

    fun dogNose(canvas: Canvas) = canvas.run {
        val shape = path { moveTo(115f, 152f); cubicTo(92f, 152f, 86f, 132f, 62f, 118f); cubicTo(26f, 98f, 20f, 60f, 44f, 38f); cubicTo(66f, 18f, 164f, 18f, 186f, 38f); cubicTo(210f, 60f, 204f, 98f, 168f, 118f); cubicTo(144f, 132f, 138f, 152f, 115f, 152f); close() }
        glow(shape, 0x73200C08, 11f, dy = 6f)
        fill(shape, around(100f, 56f, 130f, 0xFF6B5450.toInt(), 0xFF2E201F.toInt(), 0xFF120A0B.toInt()))
        glow(shape, 0xB3000000.toInt(), 10f, isInside = true)
        fill(path { moveTo(72f, 104f); cubicTo(54f, 100f, 46f, 82f, 58f, 74f); cubicTo(74f, 68f, 90f, 86f, 88f, 98f); cubicTo(86f, 108f, 80f, 106f, 72f, 104f); close() }, 0xFF050203.toInt())
        fill(path { moveTo(158f, 104f); cubicTo(176f, 100f, 184f, 82f, 172f, 74f); cubicTo(156f, 68f, 140f, 86f, 142f, 98f); cubicTo(144f, 108f, 150f, 106f, 158f, 104f); close() }, 0xFF050203.toInt())
        line(path { moveTo(115f, 100f); lineTo(115f, 148f) }, 0xCC050203.toInt(), 4f)
        softDot(94f, 42f, 42f, 11f, 0xCCFFFFFF.toInt(), 6f)
        dot(82f, 39f, 18f, 5.5f, 0xF2FFFFFF.toInt())
        softDot(160f, 50f, 14f, 6f, 0x66FFFFFF, 4f)
    }

    fun tongue(canvas: Canvas) = canvas.run {
        val shape = path { moveTo(30f, 6f); cubicTo(24f, 90f, 14f, 150f, 24f, 196f); cubicTo(34f, 246f, 136f, 246f, 146f, 196f); cubicTo(156f, 150f, 146f, 90f, 140f, 6f); close() }
        glow(shape, 0x59300810, 9f, dy = 5f)
        fill(shape, down(0f, 240f, 0xFFB23A4C.toInt(), 0xFFF0697C.toInt(), 0xFFFF93A0.toInt()))
        glow(shape, 0x8CA02840.toInt(), 13f, isInside = true)
        softLine(path { moveTo(85f, 0f); cubicTo(80f, 60f, 90f, 110f, 85f, 172f) }, 0xB3932438.toInt(), 8f, 4f)
        softLine(path { moveTo(52f, 90f); cubicTo(44f, 140f, 44f, 170f, 54f, 200f) }, 0xBFFFFFFF.toInt(), 13f, 7f)
        softDot(112f, 204f, 13f, 7f, 0x8CFFFFFF.toInt(), 5f)
    }

    fun bunnyEar(canvas: Canvas) = canvas.fadedBelow(210f, 500f, 0.86f) {
        val outer = path { moveTo(58f, 498f); cubicTo(10f, 380f, 14f, 120f, 78f, 34f); cubicTo(94f, 14f, 114f, 14f, 130f, 36f); cubicTo(190f, 122f, 198f, 380f, 158f, 498f); close() }
        fur(outer, 0xFFF4F0F6.toInt(), 0xFFB9AEC6.toInt(), Color.WHITE, length = 22f, count = 620, toward = -92f, seed = 12)
        val inner = path { moveTo(82f, 498f); cubicTo(50f, 390f, 48f, 180f, 92f, 88f); cubicTo(100f, 74f, 108f, 74f, 116f, 88f); cubicTo(158f, 180f, 162f, 390f, 136f, 498f); close() }
        glow(inner, 0xFFF9B7C4.toInt(), 7f)
        fill(inner, down(80f, 498f, 0xFFFFC4CE.toInt(), 0xFFF797AC.toInt(), 0xFFE7758F.toInt()))
        glow(inner, 0x73A33C5C, 14f, isInside = true)
        softLine(path { moveTo(88f, 200f); cubicTo(80f, 290f, 84f, 360f, 92f, 420f) }, 0x80FFFFFF.toInt(), 14f, 9f)
        val random = Random(5)
        repeat(56) {
            val isLeft = it % 2 == 0
            val y = 150f + random.nextFloat() * 350
            val edge = 26f + 16f * sin((y - 100) / 400 * PI).toFloat()
            hair(if (isLeft) 102 - edge - 8 else 106 + edge + 8, y, (if (isLeft) -72f else -108f) + random.nextFloat() * 14 - 7, 26f + random.nextFloat() * 18, 3.6f, 0xF2FFFFFF.toInt(), 0f)
        }
    }

    fun bunnyNose(canvas: Canvas) = canvas.run {
        val shape = path { moveTo(65f, 84f); cubicTo(44f, 74f, 18f, 48f, 22f, 32f); cubicTo(28f, 12f, 54f, 18f, 65f, 26f); cubicTo(76f, 18f, 102f, 12f, 108f, 32f); cubicTo(112f, 48f, 86f, 74f, 65f, 84f); close() }
        glow(shape, 0x4D5A1428, 7f, dy = 4f)
        fill(shape, down(14f, 84f, 0xFFFFC9D3.toInt(), 0xFFFF8FA8.toInt(), 0xFFE2607F.toInt()))
        glow(shape, 0x73A03050, 6f, isInside = true)
        softDot(44f, 32f, 13f, 7f, 0xE6FFFFFF.toInt(), 4f)
        softDot(90f, 34f, 8f, 5f, 0x80FFFFFF.toInt(), 3f)
    }

    fun pinkCheek(canvas: Canvas) = canvas.softSpot(200f, 160f, 0xFFFF6F91.toInt(), 0.5f)

    // Things to wear

    fun sunglasses(canvas: Canvas) = canvas.run {
        val rim = path { addPath(lensRim(false)); addPath(lensRim(true)) }
        val bridge = path { moveTo(446f, 108f); cubicTo(470f, 80f, 530f, 80f, 554f, 108f); lineTo(560f, 146f); cubicTo(536f, 116f, 464f, 116f, 440f, 146f); close() }
        // The shadow on the face.
        glow(rim, 0x73180A10, 15f, dy = 16f)
        fill(bridge, 0xFF1C1420.toInt())
        for (isRight in listOf(false, true)) {
            val lens = lens(isRight)
            fill(lensRim(isRight), down(50f, 330f, 0xFF45364C.toInt(), 0xFF1E1522.toInt(), 0xFF0E0911.toInt()))
            // Clear enough to see the eyes a little.
            erase(lens)
            fill(lens, down(80f, 320f, 0xF23A1C6E.toInt(), 0xE6B03A8C.toInt(), 0xCCFF9A5A.toInt()))
            glow(lens, 0xB3100518.toInt(), 13f, isInside = true)
            within(lens) {
                val x = if (isRight) 540f else 40f
                fill(path { moveTo(x + 150, 40f); lineTo(x + 230, 40f); lineTo(x + 90, 340f); lineTo(x + 10, 340f); close() }, down(60f, 330f, 0x73FFFFFF, 0x1FFFFFFF))
                fill(path { moveTo(x + 254, 40f); lineTo(x + 280, 40f); lineTo(x + 140, 340f); lineTo(x + 114, 340f); close() }, down(60f, 330f, 0x59FFFFFF, 0x14FFFFFF))
            }
            line(lens, 0x66000000, 3f)
        }
        // Light along the upper edge.
        softLine(path { moveTo(48f, 84f); cubicTo(130f, 50f, 320f, 50f, 430f, 80f) }, 0xCCF6E6FF.toInt(), 6f, 3f)
        softLine(path { moveTo(570f, 80f); cubicTo(680f, 50f, 870f, 50f, 952f, 84f) }, 0xCCF6E6FF.toInt(), 6f, 3f)
        softLine(path { moveTo(462f, 98f); cubicTo(482f, 86f, 518f, 86f, 538f, 98f) }, 0xB3F6E6FF.toInt(), 5f, 2f)
        for (x in listOf(44f, 934f)) {
            val bar = path { addRoundRect(RectF(x, 104f, x + 22, 116f), 6f, 6f, Path.Direction.CW) }
            fill(bar, down(104f, 116f, 0xFFFFF1C2.toInt(), 0xFFD9A441.toInt()))
        }
    }

    private fun lensRim(isRight: Boolean) = path {
        moveTo(18f, 76f); cubicTo(120f, 42f, 340f, 38f, 452f, 78f); cubicTo(470f, 86f, 470f, 110f, 464f, 134f); cubicTo(450f, 236f, 410f, 330f, 268f, 332f)
        cubicTo(120f, 334f, 60f, 260f, 44f, 160f); cubicTo(40f, 136f, 20f, 128f, 14f, 108f); cubicTo(12f, 92f, 12f, 80f, 18f, 76f); close()
        if (isRight) transform(FLIP)
    }

    private fun lens(isRight: Boolean) = path {
        moveTo(82f, 98f); cubicTo(170f, 72f, 330f, 70f, 420f, 98f); cubicTo(436f, 104f, 436f, 120f, 432f, 140f); cubicTo(418f, 224f, 380f, 300f, 268f, 302f)
        cubicTo(148f, 304f, 92f, 240f, 74f, 150f); cubicTo(70f, 126f, 68f, 104f, 82f, 98f); close()
        if (isRight) transform(FLIP)
    }

    /** From the ear, on the left, to the glasses. */
    fun glassesArm(canvas: Canvas) = canvas.run {
        val shape = path { moveTo(418f, 16f); lineTo(418f, 56f); cubicTo(300f, 46f, 160f, 40f, 70f, 50f); cubicTo(40f, 56f, 20f, 76f, 8f, 84f); cubicTo(4f, 60f, 20f, 26f, 60f, 22f); cubicTo(160f, 14f, 300f, 14f, 418f, 16f); close() }
        glow(shape, 0x59180A10, 7f, dy = 6f)
        fill(shape, down(14f, 60f, 0xFF45364C.toInt(), 0xFF1E1522.toInt(), 0xFF0E0911.toInt()))
        softLine(path { moveTo(410f, 22f); cubicTo(300f, 20f, 160f, 20f, 66f, 28f) }, 0x99F6E6FF.toInt(), 4f, 2f)
    }

    fun crown(canvas: Canvas) = canvas.run {
        val step = CROWN_WIDE / 5
        val shape = path {
            moveTo(0f, 440f); lineTo(0f, 250f)
            for (i in 0 until 5) {
                val x = i * step
                val high = if (i == 2) 62f else if (i % 2 == 1) 96f else 118f
                cubicTo(x + step * 0.24f, 292f, x + step * 0.38f, high + 90, x + step / 2, high)
                cubicTo(x + step * 0.62f, high + 90, x + step * 0.76f, 292f, x + step, 250f)
            }
            lineTo(CROWN_WIDE, 440f); close()
        }
        glow(shape, 0x59301400, 8f, dy = 5f)
        fill(shape, down(60f, 440f, 0xFFFFF3B8.toInt(), 0xFFFBCB4E.toInt(), 0xFFD98A1E.toInt()))
        // Light that runs over bent metal.
        within(shape) {
            for (i in 0..10) {
                val x = i * CROWN_WIDE / 10
                val color = if (i % 2 == 0) 0x59A85A10 else 0x8CFFFBE0.toInt()
                softLine(path { moveTo(x, 40f); lineTo(x, 450f) }, color, 34f, 20f)
            }
        }
        glow(shape, 0xA68A4708.toInt(), 8f, isInside = true)
        softLine(shape, 0xE6FFF6CF.toInt(), 3f, 1.5f)
        // The band around the head.
        val band = path { addRect(0f, 332f, CROWN_WIDE, 440f, Path.Direction.CW) }
        fill(band, down(332f, 440f, 0xFFFFEFA8.toInt(), 0xFFF0B436.toInt(), 0xFFB26A12.toInt()))
        for (y in listOf(340f, 426f)) {
            line(path { moveTo(0f, y + 5); lineTo(CROWN_WIDE, y + 5) }, 0x80753C06.toInt(), 5f)
            line(path { moveTo(0f, y); lineTo(CROWN_WIDE, y) }, 0xFFFFF4C4.toInt(), 6f)
        }
        val colors = intArrayOf(0xFF2E6BFF.toInt(), 0xFF14B87A.toInt(), 0xFFF0284F.toInt(), 0xFF14B87A.toInt(), 0xFF2E6BFF.toInt())
        for (i in 0 until 5) {
            val x = (i + 0.5f) * step
            val high = if (i == 2) 62f else if (i % 2 == 1) 96f else 118f
            gem(x, 384f, if (i == 2) 40f else 31f, if (i == 2) 33f else 27f, colors[i])
            gem(x, high + 146, 14f, 22f, colors[(i + 2) % 5])
            pearl(x, high - 12, if (i == 2) 26f else 21f)
            if (i > 0) for (y in listOf(362f, 384f, 406f)) pearl(i * step, y, 8f)
        }
        for (y in listOf(362f, 384f, 406f)) { pearl(0f, y, 8f); pearl(CROWN_WIDE, y, 8f) }
    }

    private fun Canvas.gem(x: Float, y: Float, wide: Float, high: Float, color: Int) {
        val oval = path { addOval(RectF(x - wide, y - high, x + wide, y + high), Path.Direction.CW) }
        val setting = path { addOval(RectF(x - wide - 6, y - high - 6, x + wide + 6, y + high + 6), Path.Direction.CW) }
        glow(setting, 0x80753C06.toInt(), 5f, dy = 3f)
        fill(setting, down(y - high, y + high, 0xFFFFF7D0.toInt(), 0xFFC07A18.toInt()))
        fill(oval, around(x - wide * 0.1f, y + high * 0.45f, wide * 1.4f, mix(color, Color.WHITE, 0.45f), color, mix(color, Color.BLACK, 0.6f)))
        within(oval) {
            val light = mix(color, Color.WHITE, 0.6f)
            fill(path { moveTo(x - wide * 0.5f, y - high * 0.5f); lineTo(x + wide * 0.5f, y - high * 0.5f); lineTo(x + wide * 0.7f, y); lineTo(x - wide * 0.7f, y); close() }, light and 0x00FFFFFF or 0x59000000)
            fill(path { moveTo(x - wide * 0.7f, y); lineTo(x, y + high); lineTo(x - wide * 0.1f, y); close() }, light and 0x00FFFFFF or 0x40000000)
        }
        dot(x - wide * 0.36f, y - high * 0.46f, wide * 0.24f, high * 0.16f, 0xF2FFFFFF.toInt())
    }

    private fun Canvas.pearl(x: Float, y: Float, r: Float) {
        softDot(x, y + r * 0.2f, r, r, 0x66502800, r * 0.3f)
        dot(x, y, r, r, around(x - r * 0.3f, y - r * 0.35f, r * 1.5f, Color.WHITE, 0xFFF3E9EE.toInt(), 0xFFA88F9C.toInt()))
        dot(x - r * 0.35f, y - r * 0.4f, r * 0.22f, r * 0.18f, Color.WHITE)
    }

    fun flowers(canvas: Canvas) = canvas.run {
        val random = Random(21)
        // Leaves first; the flowers lie on them.
        for (i in 0..46) {
            val x = 20f + i * 21.4f
            val up = i % 2 == 0
            leaf(x, 205f + random.nextFloat() * 14, (if (up) -90f else 90f) + random.nextFloat() * 90 - 45, 64f + random.nextFloat() * 34, i % 3)
        }
        val x = floatArrayOf(68f, 172f, 262f, 372f, 508f, 644f, 754f, 844f, 948f)
        for (i in intArrayOf(1, 7, 3, 5)) daisy(x[i], if (i == 3 || i == 5) 176f else 210f, if (i == 3 || i == 5) 66f else 58f)
        for (i in intArrayOf(0, 8)) rose(x[i], 204f, 62f, 0xFFF46C93.toInt(), i)
        for (i in intArrayOf(2, 6)) rose(x[i], 214f, 62f, 0xFFFFA25C.toInt(), i)
        rose(x[4], 186f, 94f, 0xFFF0527F.toInt(), 4)
        for (spot in listOf(120f to 160f, 218f to 156f, 318f to 236f, 432f to 252f, 588f to 252f, 700f to 236f, 800f to 156f, 896f to 160f)) blueFlower(spot.first, spot.second, 27f)
        for (spot in listOf(118f to 262f, 316f to 142f, 418f to 112f, 598f to 112f, 700f to 142f, 898f to 262f)) {
            dot(spot.first, spot.second + 2, 11f, 11f, 0x59301020)
            dot(spot.first, spot.second, 10f, 10f, around(spot.first - 3, spot.second - 4, 15f, 0xFFFFF3C4.toInt(), 0xFFFFC23D.toInt(), 0xFFC97B12.toInt()))
        }
    }

    private fun Canvas.leaf(x: Float, y: Float, angle: Float, length: Float, tone: Int) = turned(x, y, angle) {
        val shape = path { moveTo(0f, 0f); cubicTo(length * 0.3f, -length * 0.3f, length * 0.75f, -length * 0.22f, length, 0f); cubicTo(length * 0.75f, length * 0.22f, length * 0.3f, length * 0.3f, 0f, 0f); close() }
        glow(shape, 0x4D0A1E12, 5f, dy = 4f)
        val color = intArrayOf(0xFF3E9A62.toInt(), 0xFF6DB76B.toInt(), 0xFF2C7D63.toInt())[tone]
        fill(shape, across(0f, length, mix(color, Color.BLACK, 0.35f), color, mix(color, Color.WHITE, 0.3f)))
        line(path { moveTo(4f, 0f); lineTo(length * 0.92f, 0f) }, mix(color, Color.WHITE, 0.45f), 2f)
        for (i in 1..4) {
            val at = length * (0.12f + i * 0.17f)
            for (side in listOf(-1, 1)) line(path { moveTo(at, 0f); lineTo(at + length * 0.12f, side * length * 0.11f) }, mix(color, Color.WHITE, 0.25f), 1.2f)
        }
    }

    /** Petals in rings, each ring smaller and darker, around a rolled heart. */
    private fun Canvas.rose(x: Float, y: Float, r: Float, color: Int, seed: Int) {
        softDot(x, y + r * 0.1f, r * 0.96f, r * 0.9f, 0x73280A14, r * 0.12f)
        val rings = 5
        for (ring in 0 until rings) {
            val size = r * (1f - ring * 0.18f)
            val count = 7 - ring
            for (i in 0 until count) turned(x, y, i * 360f / count + ring * 37f + seed * 23f) {
                val petal = path { moveTo(0f, size * 0.12f); cubicTo(size * 0.1f, -size * 0.62f, size * 0.98f, -size * 0.72f, size, 0f); cubicTo(size * 1.0f, size * 0.62f, size * 0.24f, size * 0.62f, 0f, size * 0.12f); close() }
                glow(petal, mix(color, Color.BLACK, 0.7f) and 0x00FFFFFF or 0x73000000, r * 0.05f)
                val base = mix(color, 0xFF8E1238.toInt(), ring * 0.09f)
                fill(petal, around(0f, 0f, size, mix(base, Color.BLACK, 0.42f), base, mix(base, Color.WHITE, 0.42f)))
                softLine(path { moveTo(size * 0.74f, -size * 0.5f); cubicTo(size * 0.98f, -size * 0.36f, size * 1.0f, size * 0.2f, size * 0.82f, size * 0.36f) }, mix(color, Color.WHITE, 0.75f), r * 0.03f, r * 0.012f)
            }
        }
        val spiral = path {
            moveTo(x, y)
            for (i in 1..40) { val a = i * 0.36f + seed; val d = r * 0.0052f * i; lineTo(x + d * cos(a), y + d * sin(a)) }
        }
        line(spiral, mix(color, Color.BLACK, 0.45f), r * 0.045f)
        softDot(x - r * 0.3f, y - r * 0.42f, r * 0.3f, r * 0.16f, 0x59FFFFFF, r * 0.12f)
    }

    private fun Canvas.daisy(x: Float, y: Float, r: Float) {
        softDot(x, y + r * 0.1f, r * 0.95f, r * 0.9f, 0x66201028, r * 0.12f)
        for (layer in 0..1) for (i in 0 until 13) turned(x, y, i * 360f / 13 + layer * 14f) {
            val long = r * (1f - layer * 0.12f)
            val petal = path { moveTo(r * 0.15f, 0f); cubicTo(long * 0.4f, -r * 0.2f, long * 0.95f, -r * 0.2f, long, 0f); cubicTo(long * 0.95f, r * 0.2f, long * 0.4f, r * 0.2f, r * 0.15f, 0f); close() }
            glow(petal, 0x594A3A66, 2.5f)
            fill(petal, across(r * 0.15f, long, 0xFFC9BBDD.toInt(), 0xFFFFFDFB.toInt(), 0xFFFFFFFF.toInt()))
            line(path { moveTo(r * 0.36f, 0f); lineTo(long * 0.85f, 0f) }, 0x409C8BB8, 1.4f)
        }
        softDot(x, y + 3, r * 0.32f, r * 0.32f, 0x80613A00.toInt(), 4f)
        dot(x, y, r * 0.3f, r * 0.3f, around(x - r * 0.1f, y - r * 0.12f, r * 0.42f, 0xFFFFE98A.toInt(), 0xFFFFBE2E.toInt(), 0xFFC7730A.toInt()))
        val random = Random(3)
        repeat(26) {
            val a = random.nextFloat() * 6.28f; val d = random.nextFloat() * r * 0.25f
            dot(x + d * cos(a), y + d * sin(a), 1.8f, 1.8f, if (it % 2 == 0) 0xB3FFF6C8.toInt() else 0x99A85C05.toInt())
        }
    }

    private fun Canvas.blueFlower(x: Float, y: Float, r: Float) {
        softDot(x, y + 3, r, r, 0x59101838, 4f)
        for (i in 0 until 5) turned(x, y, i * 72f - 18f) {
            val petal = path { addOval(RectF(r * 0.08f, -r * 0.42f, r, r * 0.42f), Path.Direction.CW) }
            glow(petal, 0x59182868, 2f)
            fill(petal, across(0f, r, 0xFF4560D8.toInt(), 0xFF84A9FF.toInt(), 0xFFC6D9FF.toInt()))
        }
        dot(x, y, r * 0.22f, r * 0.22f, 0xFFFFE27A.toInt())
    }

    fun petal(canvas: Canvas) = canvas.run {
        val shape = path { moveTo(10f, 60f); cubicTo(10f, 16f, 66f, 4f, 98f, 24f); cubicTo(106f, 60f, 70f, 88f, 40f, 82f); cubicTo(24f, 80f, 10f, 74f, 10f, 60f); close() }
        fill(shape, across(8f, 100f, 0xFFD93E6C.toInt(), 0xFFF6799C.toInt(), 0xFFFFC2D2.toInt()))
        softLine(path { moveTo(20f, 58f); cubicTo(40f, 40f, 66f, 30f, 90f, 30f) }, 0x99FFFFFF.toInt(), 5f, 3f)
    }

    fun moustache(canvas: Canvas) = canvas.run {
        val half = path { moveTo(320f, 72f); cubicTo(276f, 26f, 196f, 34f, 158f, 84f); cubicTo(126f, 126f, 82f, 138f, 52f, 112f); cubicTo(34f, 94f, 48f, 72f, 66f, 78f); cubicTo(42f, 48f, 2f, 82f, 16f, 126f); cubicTo(40f, 186f, 150f, 200f, 230f, 172f); cubicTo(280f, 156f, 308f, 136f, 320f, 116f); close() }
        val shape = path { addPath(half); addPath(Path(half).apply { transform(Matrix().apply { setScale(-1f, 1f, 320f, 0f) }) }) }
        glow(shape, 0x73200E06, 11f, dy = 8f)
        fill(shape, down(30f, 190f, 0xFF6B4128.toInt(), 0xFF3A2114.toInt(), 0xFF1D0E08.toInt()))
        // Hair by hair, from the middle outward.
        val random = Random(17)
        within(shape) {
            repeat(900) {
                val along = random.nextFloat()
                val side = if (it % 2 == 0) -1 else 1
                val spread = random.nextFloat() * 2 - 1
                val px = 312f * (1 - along)
                val middle = 96f + 46f * sin(along * PI * 1.15f).toFloat() - 22f * along
                val y = middle + spread * (44f - 14f * along)
                val slope = 26f * cos(along * PI * 1.1f).toFloat() + spread * 12
                val angle = if (side < 0) 180 - slope else slope
                val color = mix(mix(0xFF2A160C.toInt(), 0xFFA87048.toInt(), random.nextFloat()), Color.BLACK, 0.12f + 0.25f * (spread + 1) / 2)
                hair(320f + side * (320f - px), y, angle, 46f + random.nextFloat() * 30, 3.4f, color, side * 6f)
            }
            for (side in listOf(-1, 1)) softLine(path { moveTo(320f + side * 40, 68f); cubicTo(320f + side * 90, 50f, 320f + side * 130, 64f, 320f + side * 166, 100f) }, 0x66FFD9AE, 12f, 9f)
        }
        val edge = PathMeasure(half, false)
        val place = FloatArray(2)
        val way = FloatArray(2)
        for (i in 0 until 90) {
            edge.getPosTan(edge.length * (0.02f + 0.9f * i / 90), place, way)
            val angle = atan2(way[1], way[0]) * 180 / PI.toFloat()
            for (side in listOf(-1, 1)) {
                val a = angle + 14 * (if (i % 2 == 0) 1 else -1)
                hair(if (side < 0) place[0] else 640 - place[0], place[1], if (side < 0) a else 180 - a, 20f, 2.6f, 0xE62E190E.toInt(), 0f)
            }
        }
    }

    fun halo(canvas: Canvas) = canvas.run {
        val ring = path { addOval(RectF(90f, 90f, 710f, 710f), Path.Direction.CW) }
        softLine(ring, 0x66FFB52E, 110f, 34f)
        softLine(ring, 0xB3FFCE5A.toInt(), 66f, 16f)
        line(ring, 0xFFF6B93A.toInt(), 46f)
        softLine(ring, 0xFFFFE9A0.toInt(), 30f, 7f)
        line(ring, 0xFFFFFBE8.toInt(), 12f)
    }

    // Hearts, light and colour

    fun roseHeart(canvas: Canvas) = canvas.heart(0xFFFF4F86.toInt())
    fun coralHeart(canvas: Canvas) = canvas.heart(0xFFFF6B57.toInt())
    fun violetHeart(canvas: Canvas) = canvas.heart(0xFFB36BFF.toInt())

    private fun Canvas.heart(color: Int) {
        val shape = path { moveTo(110f, 190f); cubicTo(66f, 160f, 18f, 116f, 18f, 72f); cubicTo(18f, 34f, 46f, 16f, 70f, 16f); cubicTo(90f, 16f, 104f, 28f, 110f, 44f); cubicTo(116f, 28f, 130f, 16f, 150f, 16f); cubicTo(174f, 16f, 202f, 34f, 202f, 72f); cubicTo(202f, 116f, 154f, 160f, 110f, 190f); close() }
        glow(shape, color and 0x00FFFFFF or 0x66000000, 10f)
        fill(shape, around(80f, 60f, 170f, mix(color, Color.WHITE, 0.5f), color, mix(color, 0xFF5A0A4A.toInt(), 0.55f)))
        glow(shape, mix(color, 0xFF4A0838.toInt(), 0.7f) and 0x00FFFFFF or 0x99000000.toInt(), 11f, isInside = true)
        within(shape) {
            softLine(path { moveTo(150f, 164f); cubicTo(180f, 134f, 194f, 104f, 192f, 76f) }, 0x8CFFFFFF.toInt(), 7f, 5f)
            softDot(64f, 52f, 28f, 17f, 0xB3FFFFFF.toInt(), 8f)
        }
        turned(56f, 46f, -34f) { dot(0f, 0f, 17f, 8f, 0xF2FFFFFF.toInt()) }
        dot(36f, 76f, 5f, 6f, 0xD9FFFFFF.toInt())
    }

    fun sparkle(canvas: Canvas) = canvas.run {
        fill(path { addCircle(90f, 90f, 88f, Path.Direction.CW) }, around(90f, 90f, 60f, 0xB3FFE9A8.toInt(), 0x40FFD36B, 0x00FFD36B))
        val star = Path()
        for (small in listOf(true, false)) {
            val long = if (small) 34f else 84f
            val thin = if (small) 7f else 9f
            star.addPath(path {
                for (i in 0 until 4) {
                    val a = i * PI.toFloat() / 2 + if (small) PI.toFloat() / 4 else 0f
                    if (i == 0) moveTo(90 + long * cos(a), 90 + long * sin(a))
                    val b = a + PI.toFloat() / 4
                    val next = a + PI.toFloat() / 2
                    quadTo(90 + thin * cos(b), 90 + thin * sin(b), 90 + long * cos(next), 90 + long * sin(next))
                }
                close()
            })
        }
        glow(star, 0xE6FFE08A.toInt(), 5f)
        fill(star, Color.WHITE)
    }

    fun blush(canvas: Canvas) = canvas.run {
        softSpot(330f, 230f, 0xFFFF5C72.toInt(), 0.4f)
    }

    fun freckles(canvas: Canvas) = canvas.run {
        val random = Random(33)
        var made = 0
        while (made < 90) {
            val x = 30f + random.nextFloat() * 560
            val out = (x - 310) / 280
            // A band over the nose that spreads and sinks a little on the cheeks.
            val y = 96f + 26 * out * out + (random.nextFloat() - 0.5f) * (60 + 110 * out * out)
            // Few on the edges.
            if (random.nextFloat() < out * out * 0.55f) continue
            val r = 2.2f + random.nextFloat() * random.nextFloat() * 4.6f
            softDot(x, y, r * 1.15f, r, mix(0xFF8A4A2C.toInt(), 0xFFB5683F.toInt(), random.nextFloat()) and 0x00FFFFFF or ((110 + random.nextInt(90)) shl 24), 1.3f)
            made++
        }
    }

    // Tools

    private const val CROWN_WIDE = 1016f
    private val FLIP by lazy { Matrix().apply { setScale(-1f, 1f, 500f, 0f) } }

    private fun path(draw: Path.() -> Unit) = Path().apply(draw)

    private fun mix(a: Int, b: Int, part: Float): Int {
        fun channel(shift: Int): Int {
            val from = a ushr shift and 0xFF
            return (from + ((b ushr shift and 0xFF) - from) * part).toInt().coerceIn(0, 255) shl shift
        }
        return channel(24) or channel(16) or channel(8) or channel(0)
    }

    private fun down(from: Float, to: Float, vararg colors: Int): Shader = LinearGradient(0f, from, 0f, to, colors, null, Shader.TileMode.CLAMP)
    private fun across(from: Float, to: Float, vararg colors: Int): Shader = LinearGradient(from, 0f, to, 0f, colors, null, Shader.TileMode.CLAMP)
    private fun around(x: Float, y: Float, r: Float, vararg colors: Int): Shader = RadialGradient(x, y, r, colors, null, Shader.TileMode.CLAMP)

    private fun paint(color: Int = Color.BLACK) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun paint(shader: Shader) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }

    private fun Canvas.fill(path: Path, color: Int) = drawPath(path, paint(color))
    private fun Canvas.fill(path: Path, shader: Shader) = drawPath(path, paint(shader))
    private fun Canvas.erase(path: Path) = drawPath(path, paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })

    private fun Canvas.dot(x: Float, y: Float, rx: Float, ry: Float, color: Int) = drawOval(x - rx, y - ry, x + rx, y + ry, paint(color))
    private fun Canvas.dot(x: Float, y: Float, rx: Float, ry: Float, shader: Shader) = drawOval(x - rx, y - ry, x + rx, y + ry, paint(shader))
    private fun Canvas.softDot(x: Float, y: Float, rx: Float, ry: Float, color: Int, blur: Float) =
        drawOval(x - rx, y - ry, x + rx, y + ry, paint(color).apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) })

    private fun stroke(color: Int, width: Float) = paint(color).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun Canvas.line(path: Path, color: Int, width: Float) = drawPath(path, stroke(color, width))
    private fun Canvas.softLine(path: Path, color: Int, width: Float, blur: Float) =
        drawPath(path, stroke(color, width).apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) })

    /** A blurred copy of the shape: a shadow or a glow behind it, or, [isInside], shade along its inner edge. */
    private fun Canvas.glow(path: Path, color: Int, blur: Float, dx: Float = 0f, dy: Float = 0f, isInside: Boolean = false) {
        if (isInside) within(path) { softLine(path, color, blur * 1.6f, blur) }
        else {
            save()
            translate(dx, dy)
            drawPath(path, paint(color).apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) })
            restore()
        }
    }

    private fun Canvas.within(path: Path, draw: Canvas.() -> Unit) {
        save()
        clipPath(path)
        draw()
        restore()
    }

    private fun Canvas.turned(x: Float, y: Float, degrees: Float, draw: Canvas.() -> Unit) {
        save()
        translate(x, y)
        rotate(degrees)
        draw()
        restore()
    }

    /** Colour that is strongest in the middle and ends nowhere. */
    private fun Canvas.softSpot(width: Float, height: Float, color: Int, strongest: Float) {
        val clear = color and 0x00FFFFFF
        fun strong(part: Float) = clear or ((255 * strongest * part).toInt() shl 24)
        save()
        scale(1f, height / width)
        val r = width / 2
        drawCircle(
            r, r, r,
            paint(RadialGradient(r, r, r, intArrayOf(strong(1f), strong(0.82f), strong(0.42f), strong(0.12f), clear), floatArrayOf(0f, 0.3f, 0.6f, 0.82f, 1f), Shader.TileMode.CLAMP))
        )
        restore()
    }

    /** Lets a drawing end softly at its foot, where it grows out of the person's own hair. */
    private fun Canvas.fadedBelow(width: Float, height: Float, from: Float, draw: Canvas.() -> Unit) {
        val layer = saveLayer(0f, 0f, width, height, null)
        draw()
        drawRect(0f, 0f, width, height, paint(down(height * from, height, Color.BLACK, Color.TRANSPARENT)).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        restoreToCount(layer)
    }

    /** One hair: thick at its root, ending in a point. [bow] moves its middle aside. */
    private fun Canvas.hair(x: Float, y: Float, degrees: Float, length: Float, width: Float, color: Int, bow: Float) = turned(x, y, degrees) {
        drawPath(
            path { moveTo(0f, -width / 2); quadTo(length * 0.5f, -width * 0.42f + bow, length, bow * 0.4f); quadTo(length * 0.5f, width * 0.42f + bow, 0f, width / 2); close() },
            paint(color)
        )
    }

    /** Fills [shape] with fur that grows [toward] an angle, light in the middle and dark at the sides, with hairs over its edge. */
    private fun Canvas.fur(shape: Path, color: Int, dark: Int, light: Int, length: Float, count: Int, toward: Float, seed: Int) {
        val random = Random(seed)
        val box = RectF().also { shape.computeBounds(it, true) }
        val edge = PathMeasure(shape, false)
        val place = FloatArray(2)
        val way = FloatArray(2)
        // The hairs over the edge lie between the edge's own direction and that of the fur.
        val hairs = (edge.length / 3.2f).toInt()
        for (i in 0 until hairs) {
            edge.getPosTan(edge.length * i / hairs, place, way)
            val out = if (place[0] < box.centerX()) -1 else 1
            hair(place[0], place[1], toward + out * (if (toward < 0) 1 else -1) * (14f + random.nextFloat() * 22), length * (0.6f + 0.6f * random.nextFloat()), 4.4f, mix(dark, color, random.nextFloat() * 0.7f), 0f)
        }
        fill(shape, down(box.top, box.bottom, mix(color, dark, 0.3f), color, mix(color, dark, 0.15f)))
        within(shape) {
            repeat(count) {
                val x = box.left + random.nextFloat() * box.width()
                val y = box.top + random.nextFloat() * box.height()
                val side = kotlin.math.abs(x - box.centerX()) / box.width() * 2
                val tone = random.nextFloat()
                val shade = if (tone > 0.45f + side * 0.4f) mix(color, light, tone) else mix(color, dark, (0.55f - tone * 0.5f + side * 0.3f).coerceIn(0f, 1f))
                hair(x, y, toward + random.nextFloat() * 24 - 12, length * (0.8f + 0.7f * random.nextFloat()), 3f, shade and 0x00FFFFFF or 0xB3000000.toInt(), random.nextFloat() * 6 - 3)
            }
        }
        glow(shape, dark and 0x00FFFFFF or 0x73000000, length * 0.55f, isInside = true)
    }
}
