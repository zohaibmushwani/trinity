package com.trinity.sample.ui.components

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.engine.Layer
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.ProjectPlayer
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.SceneItem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** The picture that [player] draws. */
@Composable
fun PlayerSurface(player: ProjectPlayer, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var surface: Surface? = null

                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                        surface = Surface(texture)
                        player.setSurface(surface, width, height)
                    }

                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
                        player.setSurface(surface, width, height)
                    }

                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        player.setSurface(null, 0, 0)
                        surface?.release()
                        surface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                }
            }
        }
    )
}

private class Touchable(val ref: ItemRef, val startMs: Long, val endMs: Long, val name: String, val scene: SceneItem, val size: Float, val canTurn: Boolean = true)

private fun touchables(project: EditorSnapshot): List<Touchable> =
    project.pipOverlays.map {
        val aspect = if (it.width > 0 && it.height > 0) it.width.toFloat() / it.height else 1f
        val layer = Layer(
            isMain = false, width = aspect, height = 1f, x = it.positionX, y = it.positionY, scale = it.scale
        )
        Touchable(ItemRef(ItemKind.VIDEO_OVERLAY, it.id), it.startMs, it.endMs, it.displayName, SceneItem(Picture.Image(it.path), layer), it.scale, canTurn = false)
    } + project.stickers.map {
        Touchable(ItemRef(ItemKind.STICKER, it.id), it.startMs, it.endMs, it.label, Scene.sticker(it), it.scale)
    } + project.textOverlays.map {
        Touchable(ItemRef(ItemKind.TEXT, it.id), it.startMs, it.endMs, it.text, Scene.text(it), it.scale)
    }

/**
 * Lets the user move, resize and turn titles, stickers and overlays right on the picture. A tap
 * beside them is [onTapPicture]; a sideways swipe there is [onSwipe], with -1 or 1.
 */
@Composable
fun PictureTouchLayer(
    project: EditorSnapshot,
    selection: ItemRef?,
    positionMs: () -> Long,
    onSelect: (ItemRef?) -> Unit,
    onTapPicture: () -> Unit,
    onSwipe: ((Int) -> Unit)?,
    onMove: (ItemRef, Float, Float) -> Unit,
    onTransform: (ItemRef, Float, Float) -> Unit,
    onMoveEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val items = remember(project) { touchables(project) }
    val visible by remember(items) {
        derivedStateOf { positionMs().let { at -> items.filter { at >= it.startMs && at < it.endMs } } }
    }
    val tap by rememberUpdatedState(onTapPicture)
    val swipe by rememberUpdatedState(onSwipe)
    BoxWithConstraints(
        modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { tap() } }.pointerInput(onSwipe == null) {
            if (swipe == null) return@pointerInput
            var moved = 0f
            detectHorizontalDragGestures(
                onDragStart = { moved = 0f },
                onDragEnd = { if (abs(moved) > 40.dp.toPx()) swipe?.invoke(if (moved < 0) 1 else -1) }
            ) { change, amount ->
                change.consume()
                moved += amount
            }
        }
    ) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (width == 0 || height == 0) return@BoxWithConstraints
        val density = LocalDensity.current
        val move by rememberUpdatedState(onMove)
        visible.forEach { item ->
            val picture = item.scene.picture
            val layer = item.scene.layer
            val (w, h) = remember(picture, layer, width, height) {
                if (picture is Picture.Text) OverlayPainter.measure(picture, width, height)
                else (width * layer.scale).let { it.roundToInt() to (it * layer.height / layer.width).roundToInt() }
            }
            // Never smaller than a finger.
            val touch = with(density) { 48.dp.roundToPx() }
            val boxW = maxOf(w, touch)
            val boxH = maxOf(h, touch)
            val turn by rememberUpdatedState(layer.rotation)
            Box(
                Modifier
                    // Places in the picture never mirror, whatever the language.
                    .align(AbsoluteAlignment.TopLeft)
                    .absoluteOffset { IntOffset((layer.x * width - boxW / 2f).roundToInt(), (layer.y * height - boxH / 2f).roundToInt()) }
                    .size(with(density) { boxW.toDp() }, with(density) { boxH.toDp() })
                    .rotate(layer.rotation)
                    .pointerInput(item.ref) { detectTapGestures { onSelect(item.ref) } }
                    .pointerInput(item.ref, width, height) {
                        detectDragGestures(
                            onDragStart = { onSelect(item.ref) }, onDragEnd = onMoveEnd, onDragCancel = onMoveEnd
                        ) { change, amount ->
                            change.consume()
                            // The finger moves on the turned box, the item moves on the straight picture.
                            val onPicture = amount.turned(turn)
                            move(item.ref, onPicture.x / width, onPicture.y / height)
                        }
                    }
                    .semantics { contentDescription = item.name }
                    .testTag("picture_${item.ref.id}"),
                contentAlignment = Alignment.Center
            ) {
                if (selection == item.ref) {
                    Box(
                        Modifier
                            .size(with(density) { w.toDp() } + 6.dp, with(density) { h.toDp() } + 6.dp)
                            .border(2.dp, Color.White, RoundedCornerShape(10.dp))
                    )
                }
            }
            if (selection == item.ref) {
                val corner = Offset(w / 2f, h / 2f).turned(layer.rotation)
                ResizeHandle(
                    Offset(layer.x * width, layer.y * height), corner, layer.rotation, { item.size }, item.canTurn,
                    { size, angle -> onTransform(item.ref, size, angle) }, onMoveEnd
                )
            }
        }
    }
}

private fun Offset.turned(degrees: Float): Offset {
    val angle = degrees * PI.toFloat() / 180f
    return Offset(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))
}

/** The dot on the corner. Away from the middle makes the item bigger, around the middle turns it. */
@Composable
private fun BoxScope.ResizeHandle(
    center: Offset, corner: Offset, rotation: Float, size: () -> Float, canTurn: Boolean,
    onTransform: (Float, Float) -> Unit, onEnd: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.resize_and_turn)
    // A small item keeps its middle free for moving: the dot stands a little further out.
    val clear = with(LocalDensity.current) { 44.dp.toPx() }
    val spot = corner * maxOf(1f, clear / corner.getDistance().coerceAtLeast(1f))
    val nowCorner by rememberUpdatedState(spot)
    val nowRotation by rememberUpdatedState(rotation)
    val transform by rememberUpdatedState(onTransform)
    val half = with(LocalDensity.current) { 24.dp.toPx() }
    Box(
        Modifier.align(AbsoluteAlignment.TopLeft)
            .absoluteOffset { IntOffset((center.x + spot.x - half).roundToInt(), (center.y + spot.y - half).roundToInt()) }
            .size(48.dp)
            .pointerInput(Unit) {
                var from = Offset.Zero
                var finger = Offset.Zero
                var startSize = 1f
                var startTurn = 0f
                var isHeld = false
                detectDragGestures(
                    onDragStart = {
                        from = nowCorner
                        finger = nowCorner
                        startSize = size()
                        startTurn = nowRotation
                    },
                    onDragEnd = onEnd, onDragCancel = onEnd
                ) { change, amount ->
                    change.consume()
                    finger += amount
                    val angle = startTurn + (atan2(finger.y, finger.x) - atan2(from.y, from.x)) * 180f / PI.toFloat()
                    val turn = if (canTurn) straightened(angle) else 0f
                    val holds = turn != angle && canTurn
                    if (holds && !isHeld) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isHeld = holds
                    transform(startSize * finger.getDistance() / from.getDistance().coerceAtLeast(1f), turn)
                }
            }
            .semantics { contentDescription = label }.testTag("resize_handle"),
        contentAlignment = Alignment.Center
    ) { Box(Modifier.size(22.dp).shadow(4.dp, CircleShape).background(Color.White, CircleShape)) }
}

/** Between -180 and 180. Close to level or upright it becomes exactly that. */
internal fun straightened(angle: Float): Float {
    val turn = angle - 360f * floor((angle + 180f) / 360f)
    val quarter = (turn / 90f).roundToInt() * 90f
    return if (abs(turn - quarter) < 4f) quarter else turn
}
