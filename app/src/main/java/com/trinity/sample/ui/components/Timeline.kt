package com.trinity.sample.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.ItemSpan
import com.trinity.sample.domain.engine.Join
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.TrimEdge
import com.trinity.sample.engine.Waveform
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.InkOnSun
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs
import kotlin.math.roundToInt

private val RulerHeight = 26.dp
private val ClipHeight = 62.dp
/** Everything else on the timeline. High enough for a finger; the item inside is a little lower. */
private val RowHeight = 48.dp
private val LaneGap = 2.dp
private val JoinWidth = 48.dp
private val HandleWidth = 18.dp
private val HandleTouch = 48.dp
private val SnapReach = 8.dp
private val ReorderTile = 60.dp
private const val PLAYHEAD_SHARE = 0.5f

/** Height that shows every lane without scrolling. */
fun timelineHeight(lanes: List<LaneRows>): Dp = RulerHeight + LaneGap * 3 + lanes.fold(0.dp) { sum, lane -> sum + lane.height }

private val LaneRows.height: Dp get() = rows.indices.fold(0.dp) { sum, row -> sum + rowHeight(row) }
private fun LaneRows.rowHeight(row: Int): Dp = if (lane == Lane.VIDEO && row == 0) ClipHeight else RowHeight

/**
 * The timeline. The playhead stays in place and the project moves under it, so scrolling and
 * looking for a moment are the same movement. [positionMs] is read only while drawing, so that
 * playing does not rebuild the screen.
 */
@Composable
fun Timeline(
    project: EditorSnapshot,
    selection: ItemRef?,
    positionMs: () -> Long,
    state: TimelineState,
    actions: TimelineActions,
    loadSoundLevels: suspend (String) -> List<Float>,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val lanes = remember(project) { lanesOf(project) }
    val totalMs = project.totalDurationMs
    state.setLimits(density.density, maxOf(totalMs, project.sounds.maxOfOrNull { it.lengthMs } ?: 0L))

    BoxWithConstraints(modifier.clipToBounds().testTag("timeline")) {
        val laneWidthPx = with(density) { maxWidth.toPx() }
        val playheadPx = laneWidthPx * PLAYHEAD_SHARE
        val joinPx = with(density) { JoinWidth.toPx() }
        val viewMs = { (state.heldMs ?: positionMs()) + state.shiftMs }
        // Whole milliseconds are lost in a slow scroll without this.
        var rest by remember { mutableStateOf(0f) }
        val scrub = rememberScrollableState { delta ->
            val wanted = positionMs() + rest - state.ms(delta)
            val target = wanted.coerceIn(0f, totalMs.toFloat())
            rest = target - target.toLong()
            actions.seekTo(target.toLong())
            if (target == wanted) delta else 0f
        }

        Column(
            Modifier
                .fillMaxSize()
                .pointerInput(state) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } > 1 && !state.isDragging) {
                                state.zoomBy(event.calculateZoom())
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .scrollable(scrub, Orientation.Horizontal, enabled = !state.isDragging, reverseDirection = direction < 0)
                .pointerInput(Unit) { detectTapGestures { actions.select(null) } }
        ) {
            Ruler(project.beatMarkersMs, totalMs, viewMs, playheadPx, state, Modifier.fillMaxWidth().height(RulerHeight))
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(LaneGap)
            ) {
                lanes.forEach { lane ->
                    Column(Modifier.fillMaxWidth().height(lane.height).clipToBounds()) {
                        lane.rows.forEachIndexed { row, items ->
                            Box(Modifier.fillMaxWidth().height(lane.rowHeight(row))) {
                                if (items.isEmpty()) EmptyLane(lane.lane, totalMs, viewMs, playheadPx, state) { actions.add(lane.lane) }
                                if (lane.lane == Lane.VIDEO && row == 0 && items.isNotEmpty() && state.reorder == null) {
                                    AddClip({ playheadPx + state.px(totalMs - viewMs()) }) { actions.add(Lane.VIDEO) }
                                }
                                items.forEach { item ->
                                    key(item.ref) {
                                        TimelineItem(
                                            project, item, selection == item.ref, positionMs, viewMs, playheadPx,
                                            laneWidthPx, direction, state, actions, loadSoundLevels
                                        )
                                    }
                                }
                                if (lane.lane == Lane.VIDEO && row == 0 && !state.isDragging) {
                                    val items = lane.rows[row]
                                    Joins.of(project.clips).forEachIndexed { i, join ->
                                        // The trim handles of a selected clip need this place, and very short clips have no room.
                                        val isFree = selection?.id != join.clipId && selection?.id != join.nextId
                                        val hasRoom = items.subList(i, i + 2).all { state.px((it.endMs - it.startMs).toFloat()) > joinPx * 0.6f }
                                        if (isFree && hasRoom) key("join", join.clipId) {
                                            JoinButton(join, { playheadPx + state.px(join.atMs - viewMs()) }) { actions.openJoin(join.clipId) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(LaneGap))
            }
        }
        Playhead(viewMs, playheadPx, state, Modifier.fillMaxSize())
        val dragged = selection?.takeIf { state.isDragging && state.reorder == null }?.let { TimelineEditor.span(project, it) }
        if (dragged != null) LengthBubble(dragged.endMs - dragged.startMs)
    }
}

/** How long the dragged item is now. It stays in one place, clear of the finger. */
@Composable
private fun BoxScope.LengthBubble(lengthMs: Long) {
    Text(
        stringResource(R.string.seconds, "%.1f".format(lengthMs / 1000f)), style = MaterialTheme.typography.labelLarge, color = Ink,
        modifier = Modifier.align(Alignment.TopCenter).background(Color.White, CircleShape).padding(horizontal = 12.dp, vertical = 3.dp)
    )
}

/** A free place as long as the video. Its words say what it is for, and stay in view. */
@Composable
private fun EmptyLane(lane: Lane, totalMs: Long, viewMs: () -> Float, playheadPx: Float, state: TimelineState, onAdd: () -> Unit) {
    val density = LocalDensity.current
    val (ink, label) = when (lane) {
        Lane.VIDEO -> VideoBlue to R.string.tool_add_clip
        Lane.TEXT -> TextPlum to R.string.lane_add_text
        Lane.SOUND -> SoundAmber to R.string.lane_add_sound
    }
    val left = { playheadPx - state.px(viewMs()) }
    val length = with(density) { state.px(totalMs.toFloat()).toDp() }.coerceAtLeast(168.dp)
    Box(
        Modifier.offset { IntOffset(left().roundToInt(), 0) }.wrapContentWidth(Alignment.Start, unbounded = true).width(length).fillMaxHeight()
            .padding(horizontal = 1.dp, vertical = 5.dp).clip(RoundedCornerShape(12.dp)).background(ink.copy(alpha = 0.14f))
            .clickable(role = Role.Button, onClick = onAdd),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            Modifier.offset { IntOffset((-left()).coerceIn(0f, (length - 168.dp).toPx()).roundToInt(), 0) }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.Add, null, tint = ink, modifier = Modifier.size(20.dp))
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
        }
    }
}

@Composable
private fun AddClip(endPx: () -> Float, onAdd: () -> Unit) {
    Box(
        Modifier.offset { IntOffset(endPx().roundToInt(), 0) }.width(ClipHeight).fillMaxHeight()
            .clickable(role = Role.Button, onClick = onAdd).testTag("timeline_add_clip"),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(44.dp).background(Color.White, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, stringResource(R.string.tool_add_clip), tint = Ink, modifier = Modifier.size(26.dp))
        }
    }
}

/** Sits on the cut between two clips. It is filled once there is a transition. */
@Composable
private fun JoinButton(join: Join, atPx: () -> Float, onOpen: () -> Unit) {
    val isSet = join.transition != TransitionPreset.NONE
    val half = with(LocalDensity.current) { JoinWidth.toPx() / 2 }
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.offset { IntOffset((atPx() - half).roundToInt(), 0) }.zIndex(1f).width(JoinWidth).fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onOpen).testTag("join_${join.clipId}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(30.dp).shadow(4.dp, shape).background(Color.White, shape).padding(2.dp)
                .background(if (isSet) Fill.Violet else SolidColor(Color.White), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                StudioIcons.Transition, stringResource(if (isSet) R.string.transition_change else R.string.transition_add),
                tint = if (isSet) Color.White else Ink, modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** The timeline has no room to grow, so its small words stop growing at 1.3 times. */
@Composable
private fun narrowLabel(): TextStyle {
    val style = MaterialTheme.typography.labelSmall
    val shrink = (1.3f / LocalDensity.current.fontScale).coerceAtMost(1f)
    return style.copy(fontSize = style.fontSize * shrink, lineHeight = style.lineHeight * shrink)
}

@Composable
private fun Ruler(
    beats: List<Long>, totalMs: Long, viewMs: () -> Float, playheadPx: Float, state: TimelineState, modifier: Modifier
) {
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val style = narrowLabel().copy(color = TextSecondary)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.clipToBounds()) {
        fun x(ms: Float): Float = (playheadPx + state.px(ms - viewMs())).let { if (isRtl) size.width - it else it }
        val stepMs = rulerStepSeconds(state.pxPerSecond, 52.dp.toPx()) * 1000L
        val first = (((viewMs() - state.ms(playheadPx)) / stepMs).toLong() - 1).coerceAtLeast(0) * stepMs
        val last = minOf(totalMs.toFloat(), viewMs() + state.ms(size.width))
        for (at in first..last.toLong() step stepMs) {
            val text = measurer.measure(MediaUtils.formatCompactDuration(at), style)
            val center = x(at.toFloat())
            // The knob of the playhead is in the middle, so a number there would be covered.
            if (abs(center - playheadPx) > text.size.width / 2f + 9.dp.toPx()) drawText(text, topLeft = Offset(center - text.size.width / 2f, 2.dp.toPx()))
        }
        beats.forEach { drawCircle(SoundAmber, 2.5.dp.toPx(), Offset(x(it.toFloat()), size.height - 4.dp.toPx())) }
    }
}

@Composable
private fun Playhead(viewMs: () -> Float, playheadPx: Float, state: TimelineState, modifier: Modifier) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        fun mirror(x: Float) = if (isRtl) size.width - x else x
        state.snapMs?.let {
            val x = mirror(playheadPx + state.px(it - viewMs()))
            drawLine(SoundAmber, Offset(x, RulerHeight.toPx()), Offset(x, size.height), 2.dp.toPx())
        }
        val x = mirror(playheadPx - state.px(state.shiftMs))
        // A dark edge keeps the white line clear over a bright picture.
        val top = Offset(x, 12.dp.toPx())
        val end = Offset(x, size.height)
        drawLine(Ink.copy(alpha = 0.35f), top, end, 6.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White, top, end, 3.dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White, 7.5.dp.toPx(), top)
    }
}

@Composable
private fun TimelineItem(
    project: EditorSnapshot, item: ItemSpan, isSelected: Boolean, positionMs: () -> Long, viewMs: () -> Float,
    playheadPx: Float, laneWidthPx: Float, direction: Float, state: TimelineState, actions: TimelineActions,
    loadSoundLevels: suspend (String) -> List<Float>
) {
    val density = LocalDensity.current
    val current by rememberUpdatedState(project)
    val reach = with(density) { SnapReach.toPx() }
    val tile = with(density) { ReorderTile.toPx() }
    val order = state.reorder?.takeIf { item.ref.kind == ItemKind.CLIP }
    val isMoving = order?.clipId == item.ref.id
    val left = { playheadPx + state.px(item.startMs - viewMs()) }
    val widthPx = if (order != null) tile else state.px((item.endMs - item.startMs).toFloat())
    val name = describe(project, item)

    fun x(): Float {
        if (order == null) return left()
        // While clips change places they are all the same size, around the one being held.
        val held = laneWidthPx / 2 - tile / 2 + order.movedPx
        if (isMoving) return held
        val index = project.clips.indexOfFirst { it.id == item.ref.id }
        val others = if (index > order.from) index - 1 else index
        val place = if (others >= order.to) others + 1 else others
        return laneWidthPx / 2 - tile / 2 + (place - order.from) * tile
    }

    Box(
        Modifier
            .offset { IntOffset(x().roundToInt(), 0) }
            .zIndex(if (isMoving) 2f else if (isSelected) 1f else 0f)
            // Most items are wider than the screen.
            .wrapContentWidth(Alignment.Start, unbounded = true)
            .width(with(density) { widthPx.toDp() })
            .fillMaxHeight()
            .padding(horizontal = 1.dp, vertical = if (item.ref.kind == ItemKind.CLIP) 2.dp else 5.dp)
            .pointerInput(item.ref) { detectTapGestures { actions.select(item.ref) } }
            .pointerInput(item.ref, direction) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        actions.select(item.ref)
                        actions.onSnap()
                        state.startMove(current, positionMs(), item.ref)
                    },
                    onDragEnd = state::end,
                    onDragCancel = state::end
                ) { change, amount ->
                    change.consume()
                    state.moveBy(item.ref, amount.x * direction, reach, tile)
                }
            }
            .semantics {
                contentDescription = name
                selected = isSelected
                onClick { actions.select(item.ref); true }
            }
            .testTag("item_${item.ref.id}")
    ) {
        ItemBody(project, item, isSelected, name, { left() }, laneWidthPx, state, loadSoundLevels)
    }

    if (isSelected && order == null) {
        for (edge in TrimEdge.entries) {
            TrimHandle(
                edge, if (item.ref.kind == ItemKind.CLIP) 2.dp else 5.dp, { left() + if (edge == TrimEdge.END) widthPx else 0f },
                stringResource(if (edge == TrimEdge.START) R.string.trim_start else R.string.trim_end),
                Modifier.pointerInput(item.ref, edge, direction) {
                    detectHorizontalDragGestures(
                        onDragStart = { state.startTrim(current, positionMs()) },
                        onDragEnd = state::end,
                        onDragCancel = state::end
                    ) { change, amount ->
                        change.consume()
                        state.trimBy(item.ref, edge, amount * direction, reach)
                    }
                }
            )
        }
    }
}

/** Sits just outside the item, so that even a very short item can be grabbed at either end. */
@Composable
private fun TrimHandle(edge: TrimEdge, inset: Dp, edgePx: () -> Float, description: String, gesture: Modifier) {
    val density = LocalDensity.current
    val inside = with(density) { 7.dp.toPx() } // 1 dp over the item, so that no gap shows
    val touch = with(density) { HandleTouch.toPx() }
    val isStart = edge == TrimEdge.START
    Box(
        Modifier
            .offset { IntOffset((edgePx() + if (isStart) inside - touch else -inside).roundToInt(), 0) }
            .zIndex(3f)
            .width(HandleTouch)
            .fillMaxHeight()
            .then(gesture)
            .semantics { contentDescription = description }
            .testTag(if (isStart) "trim_start" else "trim_end"),
        contentAlignment = if (isStart) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        val shape = if (isStart) RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp) else RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)
        Box(
            Modifier.padding(horizontal = 6.dp, vertical = inset).width(HandleWidth).fillMaxHeight().background(Color.White, shape),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(3.dp, 18.dp).background(Ink.copy(alpha = 0.55f), CircleShape))
        }
    }
}

@Composable
private fun ItemBody(
    project: EditorSnapshot, item: ItemSpan, isSelected: Boolean, name: String, left: () -> Float, laneWidthPx: Float,
    state: TimelineState, loadSoundLevels: suspend (String) -> List<Float>
) {
    // Square ends join the trim handles without a gap.
    val shape = RoundedCornerShape(if (isSelected && state.reorder == null) 0.dp else 12.dp)
    val fill = when (item.ref.kind) {
        ItemKind.CLIP, ItemKind.VIDEO_OVERLAY -> Fill.Sky
        ItemKind.EFFECT -> Fill.Violet
        ItemKind.TEXT, ItemKind.CAPTION, ItemKind.STICKER -> Fill.Rose
        ItemKind.SOUND -> Fill.Amber
    }
    Box(
        Modifier.fillMaxSize().clip(shape).background(fill)
            .border(3.dp, if (isSelected) Color.White else Color.Transparent, shape)
    ) {
        when (item.ref.kind) {
            ItemKind.CLIP -> project.clips.find { it.id == item.ref.id }?.let { ClipPictures(it, left, laneWidthPx, state) }
            ItemKind.SOUND -> project.sounds.find { it.id == item.ref.id }?.let { SoundBars(it, left, laneWidthPx, loadSoundLevels) }
            else -> Unit
        }
        if (item.ref.kind != ItemKind.CLIP) {
            val ink = if (item.ref.kind == ItemKind.SOUND) InkOnSun else Color.White
            Row(
                Modifier
                    .align(Alignment.CenterStart)
                    // A long item keeps its name in view while it scrolls past.
                    .offset { IntOffset((-left()).coerceAtLeast(0f).roundToInt(), 0) }
                    .padding(start = if (isSelected) 14.dp else 8.dp, end = 8.dp)
                    // Keeps the name of a song clear of its sound.
                    .background(if (item.ref.kind == ItemKind.SOUND) SoundAmber else Color.Transparent, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(item.ref.kind.icon, null, tint = ink, modifier = Modifier.size(16.dp))
                Text(name, style = narrowLabel().copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private val ItemKind.icon: ImageVector
    get() = when (this) {
        ItemKind.CLIP -> StudioIcons.Clip
        ItemKind.VIDEO_OVERLAY -> Icons.Outlined.PictureInPicture
        ItemKind.EFFECT -> Icons.Rounded.AutoAwesome
        ItemKind.TEXT -> Icons.Outlined.Title
        ItemKind.CAPTION -> Icons.Outlined.Subtitles
        ItemKind.STICKER -> Icons.Outlined.EmojiEmotions
        ItemKind.SOUND -> Icons.Outlined.MusicNote
    }

@Composable
private fun ClipPictures(clip: MediaClip, left: () -> Float, laneWidthPx: Float, state: TimelineState) {
    var strip by remember(clip.path) { mutableStateOf(FilmstripCache.cached(clip.path)) }
    var still by remember(clip.freezeImagePath) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(clip.path, clip.isFreezeFrame) {
        if (clip.isFreezeFrame) still = FilmstripCache.getRepresentativeThumbnail(clip.freezeImagePath, isImage = true)
        else FilmstripCache.load(clip.path, clip.durationMs) { strip = it }
    }
    val times = remember(clip) { ClipTimeMap.of(clip) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxSize()) {
        val ratio = (clip.displayWidth.toFloat() / clip.displayHeight.coerceAtLeast(1)).coerceIn(0.5f, 1.8f)
        val tile = size.height * ratio
        val from = ((-left()) / tile).toInt().coerceAtLeast(0)
        val to = minOf((size.width / tile).toInt(), ((laneWidthPx - left()) / tile).toInt())
        for (i in from..to) {
            val at = if (state.reorder != null) 0.0 else state.ms(i * tile).toDouble()
            val picture = still ?: strip?.at(clip.safeTrimStartMs + times.toSourceMs(at).toLong()) ?: continue
            val scale = maxOf(tile / picture.width, size.height / picture.height)
            val w = picture.width * scale
            val h = picture.height * scale
            val x = if (isRtl) size.width - (i + 1) * tile else i * tile
            clipRect(x, 0f, x + tile, size.height) {
                drawImage(
                    picture.asImageBitmap(),
                    dstOffset = IntOffset((x + (tile - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
                    dstSize = IntSize(w.roundToInt() + 1, h.roundToInt() + 1)
                )
            }
        }
    }
}

@Composable
private fun SoundBars(sound: SoundItem, left: () -> Float, laneWidthPx: Float, load: suspend (String) -> List<Float>) {
    var levels by remember(sound.path) { mutableStateOf(emptyList<Float>()) }
    LaunchedEffect(sound.path) { levels = load(sound.path) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxSize()) {
        if (levels.isEmpty()) return@Canvas
        val gap = 5.dp.toPx()
        val count = (size.width / gap).toInt()
        val bars = Waveform.slice(
            levels, sound.trimStartMs.toFloat() / sound.sourceDurationMs, sound.trimEndMs.toFloat() / sound.sourceDurationMs, count
        )
        val from = ((-left()) / gap).toInt().coerceAtLeast(0)
        val to = minOf(count - 1, ((laneWidthPx - left()) / gap).toInt())
        for (i in from..to) {
            val height = (bars[i] * size.height * 0.8f).coerceAtLeast(3.dp.toPx())
            val x = (i * gap + gap / 2).let { if (isRtl) size.width - it else it }
            drawRoundRect(
                InkOnSun.copy(alpha = 0.6f), Offset(x - 1.25.dp.toPx(), (size.height - height) / 2), Size(2.5.dp.toPx(), height),
                CornerRadius(1.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun describe(project: EditorSnapshot, item: ItemSpan): String {
    val id = item.ref.id
    return when (item.ref.kind) {
        ItemKind.CLIP -> stringResource(R.string.clip_name, project.clips.indexOfFirst { it.id == id } + 1)
        ItemKind.VIDEO_OVERLAY -> project.pipOverlays.find { it.id == id }?.displayName
        ItemKind.EFFECT -> project.appliedEffects.find { it.id == id }?.preset?.name
        ItemKind.TEXT -> project.textOverlays.find { it.id == id }?.text
        ItemKind.CAPTION -> project.captions.find { it.id == id }?.text
        ItemKind.STICKER -> project.stickers.find { it.id == id }?.let { it.glyph + " " + it.label }
        ItemKind.SOUND -> project.sounds.find { it.id == id }?.title
    }.orEmpty()
}
