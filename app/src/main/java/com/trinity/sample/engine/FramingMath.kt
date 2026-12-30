package com.trinity.sample.engine

import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.Framing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Which place of the source picture is seen at a place of the shown picture. Both are shares from
 * the top left: `sourceX = a * x + b * y + tx` and `sourceY = c * x + d * y + ty`.
 */
data class UvMap(
    val a: Float = 1f, val b: Float = 0f, val c: Float = 0f, val d: Float = 1f, val tx: Float = 0f, val ty: Float = 0f
) {
    fun x(u: Float, v: Float) = a * u + b * v + tx
    fun y(u: Float, v: Float) = c * u + d * v + ty

    /** Goes through [first] and then through this one. */
    fun after(first: UvMap) = UvMap(
        a * first.a + b * first.c, a * first.b + b * first.d, c * first.a + d * first.c, c * first.b + d * first.d,
        a * first.tx + b * first.ty + tx, c * first.tx + d * first.ty + ty
    )

    /** Which place of the shown picture a place of the source is at. */
    fun inverse(): UvMap {
        val det = a * d - b * c
        val ia = d / det
        val ib = -b / det
        val ic = -c / det
        val id = a / det
        return UvMap(ia, ib, ic, id, -(ia * tx + ib * ty), -(ic * tx + id * ty))
    }
}

/** The size a framed picture is shown at, and where its pixels come from. */
data class Framed(val width: Float, val height: Float, val uv: UvMap)

object FramingMath {
    /** No crop is smaller than this share of the picture. */
    const val SMALLEST = 0.02f

    /**
     * The crop of a tilted picture may reach beyond the picture, because it is measured before the
     * turn. It is made smaller around its own middle until only picture is seen.
     */
    fun frame(width: Float, height: Float, framing: Framing): Framed {
        if (framing.isDefault || width <= 0f || height <= 0f) return Framed(width, height, UvMap())
        val turns = Math.floorMod(framing.quarterTurns, 4)
        val fullW = if (turns % 2 == 0) width else height
        val fullH = if (turns % 2 == 0) height else width
        val crop = if (framing.straightenDeg == 0f) inside(framing.crop) else framing.crop
        val cropW = crop.width.coerceAtLeast(SMALLEST) * fullW
        val cropH = crop.height.coerceAtLeast(SMALLEST) * fullH

        val mirror = UvMap(
            a = if (framing.mirrorX) -1f else 1f, d = if (framing.mirrorY) -1f else 1f,
            tx = if (framing.mirrorX) 1f else 0f, ty = if (framing.mirrorY) 1f else 0f
        )
        // From the crop to the turned picture, both in pixels of the picture.
        val angle = -framing.straightenDeg.coerceIn(-45f, 45f) * PI.toFloat() / 180f
        val cos = cos(angle)
        val sin = sin(angle)
        val centerX = ((crop.left + crop.right) / 2).coerceIn(0f, 1f) * fullW
        val centerY = ((crop.top + crop.bottom) / 2).coerceIn(0f, 1f) * fullH
        val zoom = largestInside(centerX, centerY, cropW, cropH, fullW, fullH, cos, sin)
        val straight = UvMap(
            a = cos * cropW * zoom / fullW, b = -sin * cropH * zoom / fullW,
            c = sin * cropW * zoom / fullH, d = cos * cropH * zoom / fullH,
            tx = (centerX + zoom * (-cos * cropW + sin * cropH) / 2) / fullW,
            ty = (centerY + zoom * (-sin * cropW - cos * cropH) / 2) / fullH
        )
        val turn = when (turns) {
            1 -> UvMap(a = 0f, b = 1f, c = -1f, d = 0f, ty = 1f)
            2 -> UvMap(a = -1f, d = -1f, tx = 1f, ty = 1f)
            3 -> UvMap(a = 0f, b = -1f, c = 1f, d = 0f, tx = 1f)
            else -> UvMap()
        }
        return Framed(cropW, cropH, turn.after(straight).after(mirror))
    }

    private fun inside(crop: CropArea): CropArea {
        val left = crop.left.coerceIn(0f, 1f - SMALLEST)
        val top = crop.top.coerceIn(0f, 1f - SMALLEST)
        return CropArea(left, top, crop.right.coerceIn(left + SMALLEST, 1f), crop.bottom.coerceIn(top + SMALLEST, 1f))
    }

    /** How much of the turned crop, at most 1, fits in the picture around its own middle. */
    private fun largestInside(
        centerX: Float, centerY: Float, cropW: Float, cropH: Float, fullW: Float, fullH: Float, cos: Float, sin: Float
    ): Float {
        var zoom = 1f
        for (sx in floatArrayOf(-0.5f, 0.5f)) for (sy in floatArrayOf(-0.5f, 0.5f)) {
            val dx = cos * cropW * sx - sin * cropH * sy
            val dy = sin * cropW * sx + cos * cropH * sy
            if (dx > 0) zoom = minOf(zoom, (fullW - centerX) / dx) else if (dx < 0) zoom = minOf(zoom, centerX / -dx)
            if (dy > 0) zoom = minOf(zoom, (fullH - centerY) / dy) else if (dy < 0) zoom = minOf(zoom, centerY / -dy)
        }
        return zoom.coerceIn(0.01f, 1f)
    }
}
