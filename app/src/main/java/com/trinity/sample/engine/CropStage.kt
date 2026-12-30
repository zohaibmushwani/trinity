package com.trinity.sample.engine

import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.Framing
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** A frame around a part of the picture, in pixels of the picture from its middle, as it is seen. */
data class CropBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2
    val centerY: Float get() = (top + bottom) / 2

    companion object {
        fun around(x: Float, y: Float, width: Float, height: Float) = CropBox(x - width / 2, y - height / 2, x + width / 2, y + height / 2)
    }
}

/** What a finger holds. [x] and [y] say which edges move with it. */
enum class CropHandle(val x: Int, val y: Int) {
    LEFT_TOP(-1, -1), RIGHT_TOP(1, -1), LEFT_BOTTOM(-1, 1), RIGHT_BOTTOM(1, 1),
    LEFT(-1, 0), RIGHT(1, 0), TOP(0, -1), BOTTOM(0, 1), INSIDE(0, 0)
}

/**
 * The crop screen without its drawing: a [Framing] while it is being changed. The picture lies
 * still, turned and mirrored as the user sees it, and [box] is the frame over it. The box never
 * leaves the picture, also when the picture is tilted.
 */
data class CropStage(
    /** Size of the picture as it comes, before any turn of the user. */
    val sourceWidth: Float,
    val sourceHeight: Float,
    val quarterTurns: Int = 0,
    val mirrorX: Boolean = false,
    val mirrorY: Boolean = false,
    /** As in [Framing.straightenDeg]: before mirroring. */
    val straightenDeg: Float = 0f,
    // The middle and the size of the frame before tilt and mirroring, from the middle of the picture.
    private val middleX: Float = 0f,
    private val middleY: Float = 0f,
    // Kept while the picture is tilted, so that the frame grows again when the tilt goes back.
    private val wantedWidth: Float = sourceWidth,
    private val wantedHeight: Float = sourceHeight
) {
    /** Size of the picture after its quarter turns. */
    val width: Float get() = if (quarterTurns % 2 == 0) sourceWidth else sourceHeight
    val height: Float get() = if (quarterTurns % 2 == 0) sourceHeight else sourceWidth

    /** The tilt the user sees, clockwise. One mirror turns it around. */
    val seenTilt: Float get() = if (mirrorX != mirrorY) -straightenDeg else straightenDeg

    private val angle = seenTilt * PI.toFloat() / 180f
    private val cos = cos(angle)
    private val sin = sin(angle)
    private val signX = if (mirrorX) -1f else 1f
    private val signY = if (mirrorY) -1f else 1f

    val box: CropBox
        get() {
            val fit = fit(wantedWidth, wantedHeight, middleX, middleY)
            val x = middleX * signX
            val y = middleY * signY
            return CropBox.around(cos * x - sin * y, sin * x + cos * y, wantedWidth * fit, wantedHeight * fit)
        }

    val framing: Framing
        get() {
            val fit = if (straightenDeg == 0f) fit(wantedWidth, wantedHeight, middleX, middleY) else 1f
            val halfW = wantedWidth * fit / 2
            val halfH = wantedHeight * fit / 2
            fun share(at: Float, full: Float) = (at / full + 0.5f).let { if (abs(it) < TINY) 0f else if (abs(it - 1f) < TINY) 1f else it }
            return Framing(
                CropArea(share(middleX - halfW, width), share(middleY - halfH, height), share(middleX + halfW, width), share(middleY + halfH, height)),
                quarterTurns, straightenDeg, mirrorX, mirrorY
            )
        }

    /**
     * Moves an edge, a corner or the whole frame by [dx], [dy] from where it is in this stage. With
     * a [ratio] (width through height) the frame keeps that shape. No side gets shorter than
     * [shortest], unless it already is.
     */
    fun dragged(handle: CropHandle, dx: Float, dy: Float, ratio: Float? = null, shortest: Float = 0f): CropStage {
        val from = box
        if (handle == CropHandle.INSIDE) return placed(from.centerX + dx, from.centerY + dy, from.width, from.height)
        val least = maxOf(shortest, FramingMath.SMALLEST * maxOf(width, height))
        val leastW = minOf(least, from.width)
        val leastH = minOf(least, from.height)
        if (ratio == null) {
            // One after the other, so that the frame still slides along one edge of the picture.
            val sideways = from.copy(
                left = if (handle.x < 0) minOf(from.left + dx, from.right - leastW) else from.left,
                right = if (handle.x > 0) maxOf(from.right + dx, from.left + leastW) else from.right
            )
            val a = furthest(from, sideways)
            val upright = a.copy(
                top = if (handle.y < 0) minOf(a.top + dy, a.bottom - leastH) else a.top,
                bottom = if (handle.y > 0) maxOf(a.bottom + dy, a.top + leastH) else a.bottom
            )
            return with(furthest(a, upright))
        }
        val byWidth = from.width + handle.x * dx
        val byHeight = (from.height + handle.y * dy) * ratio
        val wanted = if (handle.y == 0) byWidth else if (handle.x == 0) byHeight else (byWidth + byHeight) / 2
        val w = maxOf(wanted, leastW, leastH * ratio)
        val h = w / ratio
        val left = if (handle.x < 0) from.right - w else if (handle.x > 0) from.left else from.centerX - w / 2
        val top = if (handle.y < 0) from.bottom - h else if (handle.y > 0) from.top else from.centerY - h / 2
        return with(furthest(from, CropBox(left, top, left + w, top + h)))
    }

    /** The largest frame of this shape, as near as possible to where the frame is now. */
    fun shaped(ratio: Float): CropStage {
        // Too large for every shape, and then made to fit.
        val h = width + height
        val fit = fit(ratio * h, h, 0f, 0f)
        val here = box
        return placed(here.centerX, here.centerY, ratio * h * fit, h * fit)
    }

    /** Turns everything clockwise, as it is seen. The frame keeps what is in it. */
    fun turned() = copy(
        quarterTurns = (quarterTurns + 1) % 4, mirrorX = mirrorY, mirrorY = mirrorX,
        middleX = -middleY, middleY = middleX, wantedWidth = wantedHeight, wantedHeight = wantedWidth
    )

    fun mirroredSideways() = copy(mirrorX = !mirrorX)
    fun mirroredUpsideDown() = copy(mirrorY = !mirrorY)

    /** Tilts the picture under the frame. [seenDeg] is clockwise for the user. */
    fun tilted(seenDeg: Float): CropStage {
        val degrees = seenDeg.coerceIn(-45f, 45f)
        return copy(straightenDeg = if (degrees == 0f) 0f else if (mirrorX != mirrorY) -degrees else degrees)
    }

    /** True when nothing of [box] is beside the picture. */
    fun holds(box: CropBox, slack: Float = 0.01f): Boolean = corners(box).all { (x, y) -> abs(x) <= width / 2 + slack && abs(y) <= height / 2 + slack }

    /** A frame of this size, as near to that middle as the picture allows. */
    private fun placed(seenX: Float, seenY: Float, w: Float, h: Float): CropStage {
        val x = (cos * seenX + sin * seenY) * signX
        val y = (cos * seenY - sin * seenX) * signY
        val roomX = maxOf(0f, width / 2 - reachX(w, h))
        val roomY = maxOf(0f, height / 2 - reachY(w, h))
        return copy(middleX = x.coerceIn(-roomX, roomX), middleY = y.coerceIn(-roomY, roomY), wantedWidth = w, wantedHeight = h)
    }

    private fun with(box: CropBox) = copy(
        middleX = (cos * box.centerX + sin * box.centerY) * signX, middleY = (cos * box.centerY - sin * box.centerX) * signY,
        wantedWidth = box.width, wantedHeight = box.height
    )

    /** How far a tilted frame reaches from its middle, along the sides of the picture. */
    private fun reachX(w: Float, h: Float) = (w * cos + h * abs(sin)) / 2
    private fun reachY(w: Float, h: Float) = (h * cos + w * abs(sin)) / 2

    private fun fit(w: Float, h: Float, x: Float, y: Float) =
        minOf(1f, (width / 2 - abs(x)) / reachX(w, h), (height / 2 - abs(y)) / reachY(w, h)).coerceAtLeast(0.01f)

    /** Corners of a seen box in the picture before its tilt. */
    private fun corners(box: CropBox) = listOf(box.left to box.top, box.right to box.top, box.left to box.bottom, box.right to box.bottom)
        .map { (x, y) -> cos * x + sin * y to cos * y - sin * x }

    /** The last box on the way from [from] to [to] that is still inside the picture. */
    private fun furthest(from: CropBox, to: CropBox): CropBox {
        var share = 1f
        fun limit(a: Float, b: Float, edge: Float) {
            if (abs(b) > edge && a != b) share = minOf(share, (((if (b > 0) edge else -edge) - a) / (b - a)).coerceIn(0f, 1f))
        }
        corners(from).zip(corners(to)).forEach { (a, b) ->
            limit(a.first, b.first, width / 2)
            limit(a.second, b.second, height / 2)
        }
        fun mix(a: Float, b: Float) = a + (b - a) * share
        return CropBox(mix(from.left, to.left), mix(from.top, to.top), mix(from.right, to.right), mix(from.bottom, to.bottom))
    }

    companion object {
        private const val TINY = 0.0005f

        fun of(width: Float, height: Float, framing: Framing): CropStage {
            val turns = Math.floorMod(framing.quarterTurns, 4)
            val stage = CropStage(width, height, turns, framing.mirrorX, framing.mirrorY, framing.straightenDeg.coerceIn(-45f, 45f))
            val crop = framing.crop
            return stage.copy(
                middleX = ((crop.left + crop.right) / 2 - 0.5f) * stage.width, middleY = ((crop.top + crop.bottom) / 2 - 0.5f) * stage.height,
                wantedWidth = crop.width * stage.width, wantedHeight = crop.height * stage.height
            )
        }
    }
}
