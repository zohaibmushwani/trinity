package com.trinity.sample.ui.screens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** What fingers do on the camera picture. */
internal interface CameraTouch {
    fun tap(at: Offset)
    /** 1 for a finger that goes to the left, -1 to the right. */
    fun swipe(by: Int)
    fun hold(isDown: Boolean)
    /** How much further apart two fingers are than a moment ago. */
    fun pinch(by: Float)
}

private enum class Finger { WAITING, MOVED, SWIPED, HELD, PINCHED }

@Composable
internal fun Modifier.cameraTouch(touch: CameraTouch): Modifier {
    val now by rememberUpdatedState(touch)
    return pointerInput(Unit) {
        awaitEachGesture {
            val first = awaitFirstDown()
            val swipeLength = 44.dp.toPx()
            val holdAt = first.uptimeMillis + viewConfiguration.longPressTimeoutMillis
            var finger = Finger.WAITING
            var moved = Offset.Zero
            var time = first.uptimeMillis
            try {
                while (true) {
                    val event = if (finger != Finger.WAITING) awaitPointerEvent() else withTimeoutOrNull((holdAt - time).coerceAtLeast(1L)) { awaitPointerEvent() }
                    if (event == null) {
                        finger = Finger.HELD
                        now.hold(true)
                        continue
                    }
                    time = event.changes.first().uptimeMillis
                    val down = event.changes.count { it.pressed }
                    if (down == 0) {
                        if (finger == Finger.WAITING) now.tap(first.position)
                        break
                    }
                    if (down > 1 && finger != Finger.HELD && finger != Finger.SWIPED) {
                        finger = Finger.PINCHED
                        val by = event.calculateZoom()
                        if (by != 1f) now.pinch(by)
                    } else if (finger == Finger.WAITING || finger == Finger.MOVED) {
                        moved += event.changes.first().positionChange()
                        if (moved.getDistance() > viewConfiguration.touchSlop) finger = Finger.MOVED
                        if (abs(moved.x) > swipeLength && abs(moved.x) > abs(moved.y) * 1.5f) {
                            finger = Finger.SWIPED
                            now.swipe(if (moved.x < 0) 1 else -1)
                        }
                    }
                    event.changes.forEach { it.consume() }
                }
            } finally {
                if (finger == Finger.HELD) now.hold(false)
            }
        }
    }
}
