package com.trinity.sample.domain.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Where fingers have put something, and what it is held by. */
data class Snapped(
    val pose: PicturePose,
    val isMiddleX: Boolean = false,
    val isMiddleY: Boolean = false,
    val isStraight: Boolean = false,
    val isUsualSize: Boolean = false
) {
    /** True when something holds now that did not hold in [before], which deserves a tick. */
    fun holdsMoreThan(before: Snapped): Boolean =
        isMiddleX && !before.isMiddleX || isMiddleY && !before.isMiddleY || isStraight && !before.isStraight || isUsualSize && !before.isUsualSize
}

/** Turns what fingers do on the picture into places, with a hold at the ones people look for. */
object PictureSnap {
    /** Close to level or upright, in degrees. */
    const val TURN_REACH = 4f
    private const val SIZE_REACH = 0.04f

    /**
     * [reachX] and [reachY] are how near the middle holds, as shares of the canvas. Turning and
     * size hold only while the fingers change them, so a slanted title can be moved as it is.
     */
    fun snap(raw: PicturePose, reachX: Float, reachY: Float, turns: Boolean, usualSize: Float? = null): Snapped {
        val middleX = abs(raw.x - 0.5f) <= reachX
        val middleY = abs(raw.y - 0.5f) <= reachY
        val angle = normal(raw.rotationDeg)
        val quarter = Math.round(angle / 90f) * 90f
        val straight = turns && abs(angle - quarter) < TURN_REACH
        val size = usualSize?.takeIf { turns && abs(raw.scale / it - 1f) < SIZE_REACH }
        return Snapped(
            PicturePose(
                if (middleX) 0.5f else raw.x, if (middleY) 0.5f else raw.y,
                size ?: raw.scale, if (straight) quarter else angle
            ),
            middleX, middleY, straight, size != null
        )
    }

    /**
     * One step of a one or two finger gesture. The spot under the middle of the fingers
     * ([fromX], [fromY], then moved by [panX], [panY]) stays under them. All in shares of a canvas
     * that is [aspect] times as wide as high.
     */
    fun moved(pose: PicturePose, fromX: Float, fromY: Float, panX: Float, panY: Float, zoom: Float, turnDeg: Float, aspect: Float): PicturePose {
        val angle = turnDeg * PI.toFloat() / 180f
        val x = (pose.x - fromX) * aspect * zoom
        val y = (pose.y - fromY) * zoom
        return PicturePose(
            fromX + panX + (cos(angle) * x - sin(angle) * y) / aspect, fromY + panY + sin(angle) * x + cos(angle) * y,
            pose.scale * zoom, pose.rotationDeg + turnDeg
        )
    }

    /**
     * Keeps a part of a clip in sight: its middle may leave the canvas only as long as the clip
     * still reaches the middle of the canvas. [shareX] and [shareY] are its size on the canvas.
     */
    fun kept(pose: PicturePose, shareX: Float, shareY: Float): PicturePose {
        val angle = pose.rotationDeg * PI.toFloat() / 180f
        // The largest side counts when the clip is turned.
        val turned = abs(sin(angle)) > 0.05f
        val reachX = maxOf(0.5f, (if (turned) maxOf(shareX, shareY) else shareX) / 2)
        val reachY = maxOf(0.5f, (if (turned) maxOf(shareX, shareY) else shareY) / 2)
        return pose.copy(x = pose.x.coerceIn(0.5f - reachX, 0.5f + reachX), y = pose.y.coerceIn(0.5f - reachY, 0.5f + reachY))
    }

    /** Between -180 and 180. */
    fun normal(angle: Float): Float = angle - 360f * floor((angle + 180f) / 360f)
}
