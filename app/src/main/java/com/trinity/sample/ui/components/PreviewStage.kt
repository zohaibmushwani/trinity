package com.trinity.sample.ui.components

import android.graphics.SurfaceTexture
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.PicturePose
import com.trinity.sample.domain.engine.PictureSnap
import com.trinity.sample.domain.engine.Snapped
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.seenAt
import com.trinity.sample.engine.FramingMath
import com.trinity.sample.engine.Layer
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.ProjectPlayer
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.SceneItem
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.SoundAmber
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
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

/** Something on the picture that fingers can take hold of. Its size is in pixels before it is turned. */
private data class Touchable(val ref: ItemRef, val name: String, val pose: PicturePose, val width: Float, val height: Float)

private class Timed(val ref: ItemRef, val startMs: Long, val endMs: Long, val name: String, val pose: PicturePose, val scene: SceneItem)

private fun timed(project: EditorSnapshot): List<Timed> =
    project.pipOverlays.map {
        val framed = FramingMath.frame(it.width.toFloat(), it.height.toFloat(), it.framing)
        val layer = if (framed.width > 0f && framed.height > 0f) Layer(isMain = false, width = framed.width, height = framed.height, scale = it.scale)
        else Layer(isMain = false, width = 1f, height = 1f, scale = it.scale)
        Timed(
            ItemRef(ItemKind.VIDEO_OVERLAY, it.id), it.startMs, it.endMs, it.displayName,
            PicturePose(it.positionX, it.positionY, it.scale, it.rotationDeg), SceneItem(Picture.Image(it.path), layer)
        )
    } + project.stickers.map {
        Timed(ItemRef(ItemKind.STICKER, it.id), it.startMs, it.endMs, it.label, PicturePose(it.positionX, it.positionY, it.scale, it.rotationDeg), Scene.sticker(it))
    } + project.textOverlays.filter { it.text.isNotBlank() }.map {
        Timed(ItemRef(ItemKind.TEXT, it.id), it.startMs, it.endMs, it.text, PicturePose(it.positionX, it.positionY, it.scale, it.rotationDeg), Scene.text(it))
    }

/** The clip [id] while it is on screen at [atMs]: where it is, and how large on a canvas of this size. */
private fun clipOnPicture(project: EditorSnapshot, id: String, atMs: Long, width: Int, height: Int, name: String): Touchable? {
    val clip = TimelineEditor.clipAt(project, atMs)?.takeIf { it.id == id } ?: return null
    val ref = ItemRef(ItemKind.CLIP, id)
    val start = TimelineEditor.span(project, ref)?.startMs ?: return null
    val pose = InterpolationEngine.poseOf(clip, (atMs - start).coerceIn(0L, clip.effectiveDurationMs))
    val framed = FramingMath.frame(clip.displayWidth.toFloat(), clip.displayHeight.toFloat(), clip.framing)
    val fit = InterpolationEngine.computeCanvasFitTransform(framed.width.roundToInt(), framed.height.roundToInt(), width, height, project.canvasConfig.scaleMode)
    return Touchable(
        ref, name, PicturePose(0.5f + pose.offsetX, 0.5f + pose.offsetY, pose.scale, pose.rotationDeg),
        fit.scaleX * width * pose.scale, fit.scaleY * height * pose.scale
    )
}

/**
 * Lets the user move, resize and turn things right on the picture. One finger moves the title,
 * sticker or overlay under it, or the selected clip; two fingers also resize and turn what is
 * selected. A tap beside everything is [onTapPicture]; a sideways swipe there is [onSwipe], with
 * -1 or 1. The [caption] is only touched where nothing else is. [onDoubleTap] comes after the [onSelect] of both taps. [onPlace] is called for every step between [onStart] and [onEnd].
 */
@Composable
fun PictureTouchLayer(
    project: EditorSnapshot,
    selection: ItemRef?,
    positionMs: () -> Long,
    onSelect: (ItemRef?) -> Unit,
    onTapPicture: () -> Unit,
    onSwipe: ((Int) -> Unit)?,
    onStart: () -> Unit,
    onPlace: (ItemRef, PicturePose) -> Unit,
    onEnd: () -> Unit,
    onReset: (ItemRef) -> Unit,
    modifier: Modifier = Modifier,
    onDoubleTap: (ItemRef) -> Unit = {},
    caption: CaptionTouch? = null
) {
    val items = remember(project) { timed(project) }
    val visible by remember(project) {
        derivedStateOf { project.seenAt(positionMs()).let { at -> items.filter { at >= it.startMs && at < it.endMs } } }
    }
    val haptics = LocalHapticFeedback.current
    var held by remember { mutableStateOf<Snapped?>(null) }
    val taps = remember { Taps() }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (width == 0 || height == 0) return@BoxWithConstraints
        val things = visible.map { item ->
            val picture = item.scene.picture
            val layer = item.scene.layer
            val (w, h) = remember(picture, layer.width, layer.height, layer.scale, width, height) {
                if (picture is Picture.Text) OverlayPainter.measure(picture, width, height)
                else (width * layer.scale).let { it.roundToInt() to (it * layer.height / layer.width).roundToInt() }
            }
            Touchable(item.ref, item.name, item.pose, w.toFloat(), h.toFloat())
        }
        val clipLabel = stringResource(R.string.frame_move_clip)
        val clip by remember(project, selection, width, height, clipLabel) {
            derivedStateOf {
                if (selection?.kind == ItemKind.CLIP) clipOnPicture(project, selection.id, positionMs(), width, height, clipLabel) else null
            }
        }
        val selected = things.find { it.ref == selection } ?: clip
        val captionAt = if (caption == null) null else captionPlace(project, positionMs, width, height)
        val gestures = rememberUpdatedState(
            PictureGestures(
                things, selected, clip != null, onSelect, { if (taps.isSecond(it)) onDoubleTap(it) }, onTapPicture, onSwipe, onStart, onPlace,
                onEnd = {
                    held = null
                    onEnd()
                },
                onHold = { now ->
                    if (now.holdsMoreThan(held ?: Snapped(PicturePose()))) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    held = now
                },
                caption, captionAt
            )
        )
        Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { pictureGesture(gestures) } })
        if (caption != null && captionAt != null) CaptionPlace(captionAt, caption.onOpen)
        things.forEach { TouchPlace(it, onSelect) }
        clip?.let { TouchPlace(it, onSelect) }
        held?.let { GuideLines(it, selected) }
        if (selected != null) {
            SelectedEdge(selected)
            if (selected.ref.kind != ItemKind.CLIP) ResizeDot(selected)
            else if (held == null && !selected.pose.isUsual) ResetChip({ onReset(selected.ref) }, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** A clip fills or fits the canvas in its middle until the user moves it. */
private val PicturePose.isUsual: Boolean
    get() = abs(x - 0.5f) < 1e-3f && abs(y - 0.5f) < 1e-3f && abs(scale - 1f) < 1e-3f && abs(rotationDeg) < 0.05f

/** Finds two quick taps on the same thing, without holding back the first one. */
private class Taps {
    private var last: ItemRef? = null
    private var lastMs = 0L

    fun isSecond(ref: ItemRef): Boolean {
        val now = SystemClock.uptimeMillis()
        val isSecond = ref == last && now - lastMs < DOUBLE_TAP_MS
        last = ref.takeIf { !isSecond }
        lastMs = now
        return isSecond
    }

    private companion object {
        const val DOUBLE_TAP_MS = 350L
    }
}

private class PictureGestures(
    val things: List<Touchable>, val selected: Touchable?, val isClipSelected: Boolean,
    val onSelect: (ItemRef?) -> Unit, val onTapped: (ItemRef) -> Unit, val onTapPicture: () -> Unit, val onSwipe: ((Int) -> Unit)?,
    val onStart: () -> Unit, val onPlace: (ItemRef, PicturePose) -> Unit, val onEnd: () -> Unit, val onHold: (Snapped) -> Unit,
    val caption: CaptionTouch?, val captionAt: Rect?
)

/** From the first finger down to the last one up. */
private suspend fun AwaitPointerEventScope.pictureGesture(state: State<PictureGestures>) {
    val down = awaitFirstDown()
    val start = state.value
    val slop = viewConfiguration.touchSlop
    val canvas = Size(size.width.toFloat(), size.height.toFloat())
    val reach = 7.dp.toPx()
    val onDot = start.selected?.takeIf { it.ref.kind != ItemKind.CLIP && (dotOf(it, canvas, 44.dp.toPx()) - down.position).getDistance() <= 24.dp.toPx() }
    val least = 48.dp.toPx()
    // What is selected comes first, then what lies on top.
    val under = start.selected?.takeIf { it.ref.kind != ItemKind.CLIP && it.has(down.position, canvas, least) }
        ?: start.things.lastOrNull { it.has(down.position, canvas, least) }

    val isOnCaption = under == null && start.captionAt?.contains(down.position) == true
    var movesCaption = false
    var target: Touchable? = null
    var pose = PicturePose()
    var travelled = Offset.Zero
    var isTwoFingers = false
    fun take(thing: Touchable) {
        target = thing
        pose = thing.pose
        if (thing.ref != start.selected?.ref) start.onSelect(thing.ref)
        start.onStart()
    }
    fun show(turns: Boolean) {
        val thing = target ?: return
        val isClip = thing.ref.kind == ItemKind.CLIP
        val snapped = PictureSnap.snap(pose, reach / canvas.width, reach / canvas.height, turns, if (isClip) 1f else null)
        val now = state.value
        val grown = snapped.pose.scale / thing.pose.scale.coerceAtLeast(0.01f)
        val place = if (isClip) PictureSnap.kept(snapped.pose, thing.width * grown / canvas.width, thing.height * grown / canvas.height) else snapped.pose
        now.onHold(snapped)
        now.onPlace(thing.ref, place)
    }

    if (onDot != null) {
        // The dot: away from the middle makes the item bigger, around the middle turns it.
        down.consume()
        val middle = Offset(onDot.pose.x * canvas.width, onDot.pose.y * canvas.height)
        val from = down.position - middle
        drag(down.id) { change ->
            change.consume()
            if (target == null) take(onDot)
            val finger = change.position - middle
            val turn = (atan2(finger.y, finger.x) - atan2(from.y, from.x)) * 180f / PI.toFloat()
            pose = onDot.pose.copy(
                scale = onDot.pose.scale * finger.getDistance() / from.getDistance().coerceAtLeast(1f), rotationDeg = onDot.pose.rotationDeg + turn
            )
            show(turns = true)
        }
        if (target != null) state.value.onEnd()
        return
    }

    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.any { it.isConsumed }) break
        val fingers = event.changes.count { it.pressed }
        if (fingers == 0) {
            if (target == null && !movesCaption && !isTwoFingers && travelled.getDistance() <= slop) {
                event.changes.forEach { it.consume() }
                if (under != null) {
                    start.onSelect(under.ref)
                    start.onTapped(under.ref)
                } else if (isOnCaption) start.caption?.onOpen?.invoke() else start.onTapPicture()
            } else if (target == null && !movesCaption && !isTwoFingers && start.onSwipe != null && abs(travelled.x) > 40.dp.toPx() && abs(travelled.x) > abs(travelled.y)) {
                start.onSwipe.invoke(if (travelled.x < 0) 1 else -1)
            }
            break
        }
        if (fingers > 1 && !isTwoFingers && !movesCaption) {
            isTwoFingers = true
            // Two fingers rarely both fit on a small title, so they change what is selected from anywhere.
            if (target == null) (start.selected ?: under)?.let(::take)
        }
        val pan = event.calculatePan()
        travelled += pan
        if (target == null && !movesCaption && !isTwoFingers && travelled.getDistance() > slop) {
            if (under != null) take(under) else if (isOnCaption && abs(travelled.y) > abs(travelled.x)) movesCaption = true else if (start.isClipSelected && start.onSwipe == null) start.selected?.let(::take)
        }
        if (movesCaption) {
            state.value.caption?.onMove?.invoke(pan.y / canvas.height)
            event.changes.forEach { if (it.positionChanged()) it.consume() }
        }
        if (target != null) {
            val from = event.calculateCentroid(useCurrent = false)
            if (from != Offset.Unspecified) {
                val zoom = if (fingers > 1) event.calculateZoom() else 1f
                val turn = if (fingers > 1) event.calculateRotation() else 0f
                pose = PictureSnap.moved(
                    pose, from.x / canvas.width, from.y / canvas.height, pan.x / canvas.width, pan.y / canvas.height, zoom, turn, canvas.width / canvas.height
                )
                show(turns = isTwoFingers)
            }
            event.changes.forEach { if (it.positionChanged()) it.consume() }
        }
    }
    if (target != null || movesCaption) state.value.onEnd()
}

/** True when a finger at [spot] is on it. Nothing is smaller than a finger. */
private fun Touchable.has(spot: Offset, canvas: Size, least: Float): Boolean {
    val local = (spot - Offset(pose.x * canvas.width, pose.y * canvas.height)).turned(-pose.rotationDeg)
    return abs(local.x) <= maxOf(width, least) / 2 && abs(local.y) <= maxOf(height, least) / 2
}

/** Where the dot on the corner is. A small item keeps its middle free for moving: the dot stands a little further out. */
private fun dotOf(thing: Touchable, canvas: Size, clear: Float): Offset {
    val corner = Offset(thing.width / 2, thing.height / 2).turned(thing.pose.rotationDeg)
    return Offset(thing.pose.x * canvas.width, thing.pose.y * canvas.height) + corner * maxOf(1f, clear / corner.getDistance().coerceAtLeast(1f))
}

/** Tells screen readers what is here. Fingers are answered by the layer below. */
@Composable
private fun BoxWithConstraintsScope.TouchPlace(thing: Touchable, onSelect: (ItemRef?) -> Unit) {
    val density = LocalDensity.current
    val least = with(density) { 48.dp.toPx() }
    val w = maxOf(thing.width, least)
    val h = maxOf(thing.height, least)
    Box(
        Modifier.align(AbsoluteAlignment.TopLeft)
            .absoluteOffset { IntOffset((thing.pose.x * constraints.maxWidth - w / 2).roundToInt(), (thing.pose.y * constraints.maxHeight - h / 2).roundToInt()) }
            .requiredSize(with(density) { w.toDp() }, with(density) { h.toDp() }).rotate(thing.pose.rotationDeg)
            .semantics {
                contentDescription = thing.name
                onClick { onSelect(thing.ref); true }
            }
            .testTag("picture_${thing.ref.id}")
    )
}

@Composable
private fun SelectedEdge(thing: Touchable) {
    val isClip = thing.ref.kind == ItemKind.CLIP
    Canvas(Modifier.fillMaxSize()) {
        val gap = if (isClip) 0f else 3.dp.toPx()
        val middle = Offset(thing.pose.x * size.width, thing.pose.y * size.height)
        rotate(thing.pose.rotationDeg, middle) {
            drawRoundRect(
                Color.White, middle - Offset(thing.width / 2 + gap, thing.height / 2 + gap), Size(thing.width + 2 * gap, thing.height + 2 * gap),
                CornerRadius(if (isClip) 0f else 10.dp.toPx()), Stroke(2.dp.toPx())
            )
        }
    }
}

/** Thin lines that show what holds: the middle of the canvas, or level and upright. */
@Composable
private fun GuideLines(held: Snapped, thing: Touchable?) {
    Canvas(Modifier.fillMaxSize()) {
        val line = 1.5.dp.toPx()
        if (held.isMiddleX) drawLine(SoundAmber, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), line)
        if (held.isMiddleY) drawLine(SoundAmber, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), line)
        if (held.isStraight && thing != null && !held.isMiddleY) {
            val y = thing.pose.y * size.height
            drawLine(SoundAmber, Offset(0f, y), Offset(size.width, y), line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())))
        }
    }
}

@Composable
private fun BoxWithConstraintsScope.ResizeDot(thing: Touchable) {
    val label = stringResource(R.string.resize_and_turn)
    val density = LocalDensity.current
    val spot = dotOf(thing, Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), with(density) { 44.dp.toPx() })
    val half = with(density) { 24.dp.toPx() }
    Box(
        Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset { IntOffset((spot.x - half).roundToInt(), (spot.y - half).roundToInt()) }
            .size(48.dp).semantics { contentDescription = label }.testTag("resize_handle"),
        contentAlignment = Alignment.Center
    ) { Box(Modifier.size(22.dp).shadow(4.dp, CircleShape).background(Color.White, CircleShape)) }
}

@Composable
private fun ResetChip(onClick: () -> Unit, modifier: Modifier) {
    Box(modifier.padding(4.dp).press(onClick = onClick).heightIn(min = 48.dp).testTag("reset_place"), contentAlignment = Alignment.Center) {
        Row(
            Modifier.background(Smoke, CircleShape).border(1.dp, GlassEdge, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.reset), style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
        }
    }
}

private fun Offset.turned(degrees: Float): Offset {
    val angle = degrees * PI.toFloat() / 180f
    return Offset(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))
}
