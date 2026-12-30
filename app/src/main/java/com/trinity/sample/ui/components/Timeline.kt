package com.trinity.sample.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SpeedCurvePreset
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
import com.trinity.sample.ui.theme.EffectViolet
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.InkOnSun
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.SpeedSea
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

private val RulerHeight = 30.dp
private val ClipHeight = 62.dp
/** Everything else on the timeline. High enough for a finger; the item inside is a little lower. */
private val RowHeight = 48.dp
private val LaneGap = 2.dp
private val HeadWidth = 48.dp
private val JoinWidth = 48.dp
private val HandleWidth = 18.dp
private val HandleTouch = 48.dp
private val SnapReach = 10.dp
private val PullZone = 52.dp
private val PullSpeed = 620.dp
private val ReorderTile = 60.dp
private const val PLAYHEAD_SHARE = 0.5f
private const val ONE_STEP_MS = 100L

/** Height that shows every lane without scrolling. */
fun timelineHeight(lanes: List<LaneRows>): Dp = RulerHeight + LaneGap * 3 + lanes.fold(0.dp) { sum, lane -> sum + lane.height }

private val LaneRows.height: Dp get() = rows.indices.fold(0.dp) { sum, row -> sum + rowHeight(row) }
private fun LaneRows.rowHeight(row: Int): Dp = if (lane == Lane.VIDEO && row == 0) ClipHeight else RowHeight

/** One row of a lane and how far down it is. */
private class RowPlace(val lane: Lane, val items: List<ItemSpan>, val top: Dp, val height: Dp, val isClips: Boolean)

private fun placesOf(lanes: List<LaneRows>): List<RowPlace> = buildList {
    var top = 0.dp
    lanes.forEach { lane ->
        lane.rows.forEachIndexed { row, items ->
            add(RowPlace(lane.lane, items, top, lane.rowHeight(row), lane.lane == Lane.VIDEO && row == 0))
            top += lane.rowHeight(row)
        }
        top += LaneGap
    }
}

/** The part of the project that is laid out now, in milliseconds. */
private data class Window(val fromMs: Long, val toMs: Long)

/**
 * The timeline. The playhead stays in place and the project moves under it, so scrolling and
 * looking for a moment are the same movement. [positionMs] is read only while drawing, so that
 * playing does not rebuild the screen, and only what is on or near the screen is laid out.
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
    val rows = remember(project) { placesOf(lanesOf(project)) }
    val placed = remember(rows) { rows.flatMap { row -> row.items.mapIndexed { i, item -> Triple(row, i, item) } } }
    val joins = remember(project.clips) { Joins.of(project.clips) }
    val totalMs = project.totalDurationMs
    val longestMs = remember(project) { maxOf(totalMs, project.sounds.maxOfOrNull { it.endMs } ?: 0L) }

    BoxWithConstraints(modifier.clipToBounds().testTag("timeline").spotlight("timeline")) {
        val laneWidthPx = with(density) { maxWidth.toPx() }
        val headPx = with(density) { HeadWidth.toPx() }
        state.setLimits(density.density, longestMs, laneWidthPx, headPx)
        val playheadPx = laneWidthPx * PLAYHEAD_SHARE
        val joinPx = with(density) { JoinWidth.toPx() }
        val tilePx = with(density) { ReorderTile.toPx() }
        val viewMs = { state.viewMs(positionMs()) }
        val window by remember(laneWidthPx, state) {
            derivedStateOf {
                // Moves on in steps of half a screen, with half a screen to spare on both sides.
                val half = laneWidthPx / 2
                val step = floor(state.px(viewMs()) / half)
                Window(state.ms((step - 2) * half).toLong(), state.ms((step + 3) * half).toLong())
            }
        }
        // Whole milliseconds are lost in a slow scroll without this.
        var rest by remember { mutableStateOf(0f) }
        val scrub = rememberScrollableState { delta ->
            // When everything is on the screen the finger moves the playhead, not the timeline.
            val wanted = positionMs() + rest + if (state.isOverview) state.ms(delta) else -state.ms(delta)
            val target = wanted.coerceIn(0f, totalMs.toFloat())
            rest = target - target.toLong()
            actions.seekTo(target.toLong())
            if (target == wanted) delta else 0f
        }
        AutoScroll(state)

        Column(
            Modifier
                .fillMaxSize()
                .pointerInput(state, direction) {
                    val zone = PullZone.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        fun at(x: Float) = state.fingerAt(if (direction < 0) size.width - x else x, HeadWidth.toPx(), size.width.toFloat(), zone)
                        at(down.position.x)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.firstOrNull { it.id == down.id }?.let { at(it.position.x) }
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
            Box(Modifier.fillMaxWidth().height(RulerHeight)) {
                Ruler(
                    project.beatMarkersMs, totalMs, viewMs, playheadPx, state,
                    Modifier.fillMaxSize().pointerInput(state, direction) {
                        detectTapGestures(onDoubleTap = { state.toggleOverview(this.density) }) { tap ->
                            val x = if (direction < 0) size.width - tap.x else tap.x
                            actions.seekTo((viewMs() + state.ms(x - playheadPx)).toLong().coerceAtLeast(0L))
                        }
                    }
                )
                FitButton(state)
            }
            val scroll = rememberScrollState()
            // What was just added or chosen may be in a row further down.
            LaunchedEffect(selection) {
                val row = rows.find { row -> row.items.any { it.ref == selection } } ?: return@LaunchedEffect
                val top = with(density) { row.top.roundToPx() }
                val bottom = with(density) { (row.top + row.height).roundToPx() }
                if (scroll.viewportSize == 0) return@LaunchedEffect
                if (top < scroll.value) scroll.animateScrollTo(top)
                else if (bottom > scroll.value + scroll.viewportSize) scroll.animateScrollTo(bottom - scroll.viewportSize)
            }
            Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll, enabled = !state.isDragging)) {
                val last = rows.last()
                val height = last.top + last.height + LaneGap
                Box(Modifier.fillMaxWidth().height(height).clipToBounds()) {
                    val bottomPx = with(density) { height.toPx() }
                    rows.forEach { row ->
                        if (row.items.isEmpty()) {
                            Box(Modifier.offset(y = row.top).fillMaxWidth().height(row.height)) {
                                EmptyLane(row.lane, totalMs, viewMs, playheadPx, state) { actions.add(row.lane) }
                            }
                        }
                    }
                    // One list for all rows: an item that changes its row while it is dragged stays under the finger.
                    val order = state.reorder
                    placed.filter { (row, i, item) ->
                        state.dragged == item.ref ||
                            if (order != null && row.isClips) abs(i - order.to) <= laneWidthPx / tilePx + 2
                            else item.endMs >= window.fromMs && item.startMs <= window.toMs
                    }.forEach { (row, _, item) ->
                        key(item.ref) {
                            TimelineItem(
                                project, item, selection == item.ref, with(density) { row.top.toPx() }, with(density) { row.height.toPx() }, bottomPx,
                                window, positionMs, viewMs, playheadPx, laneWidthPx, headPx, direction, state, actions, loadSoundLevels
                            )
                        }
                    }
                    if (project.clips.isNotEmpty() && !state.isDragging) {
                        val clips = rows.first().items
                        joins.forEachIndexed { i, join ->
                            if (join.atMs < window.fromMs || join.atMs > window.toMs) return@forEachIndexed
                            // The trim handles of a selected clip need this place, and very short clips have no room.
                            val isFree = selection?.id != join.clipId && selection?.id != join.nextId
                            val hasRoom = (i..i + 1).all { n -> state.px((clips[n].endMs - clips[n].startMs).toFloat()) > joinPx * 0.6f }
                            if (isFree && hasRoom) key(join.clipId) {
                                JoinButton(join, { playheadPx + state.px(join.atMs - viewMs()) }) { actions.openJoin(join.clipId) }
                            }
                        }
                        if (selection?.kind != ItemKind.CLIP) {
                            val plus = with(density) { ClipHeight.toPx() }
                            AddButton({ minOf(playheadPx + state.px(totalMs - viewMs()), laneWidthPx - plus) }, actions::openAdd)
                        }
                    }
                    LaneHeads(project, rows, actions::muteClips)
                }
            }
        }
        Playhead(project.beatMarkersMs, positionMs, viewMs, playheadPx, state, Modifier.fillMaxSize())
        val dragged = state.dragged?.takeIf { state.reorder == null }?.let { TimelineEditor.span(project, it) }
        if (dragged != null) LengthBubble(dragged.endMs - dragged.startMs, isStuck = state.snapMs != null)
    }
}

/** Keeps the timeline moving while a dragged item is held at the edge of the screen. */
@Composable
private fun AutoScroll(state: TimelineState) {
    val isPulled by remember(state) { derivedStateOf { state.pull != 0f } }
    val speed = with(LocalDensity.current) { PullSpeed.toPx() }
    LaunchedEffect(isPulled) {
        if (!isPulled) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            state.autoScroll(state.pull * speed * (now - last) / 1e9f)
            last = now
        }
    }
}

/** Shows the whole project at once, and goes back. A double tap on the ruler does the same. */
@Composable
private fun BoxScope.FitButton(state: TimelineState) {
    val density = LocalDensity.current.density
    val label = stringResource(if (state.isOverview) R.string.timeline_zoom_back else R.string.timeline_fit)
    Box(
        Modifier.align(Alignment.CenterStart).width(HeadWidth).fillMaxHeight().background(StudioBackground.copy(alpha = 0.94f), RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
            .clickable(role = Role.Button) { state.toggleOverview(density) }.testTag("timeline_fit"),
        contentAlignment = Alignment.Center
    ) {
        Icon(if (state.isOverview) Icons.Rounded.ZoomIn else Icons.Rounded.FitScreen, label, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** What each row is. They stay in place while the project moves past, and the first one mutes all clips. */
@Composable
private fun LaneHeads(project: EditorSnapshot, rows: List<RowPlace>, onMute: (Boolean) -> Unit) {
    val shade = listOf(StudioBackground.copy(alpha = 0.92f), StudioBackground.copy(alpha = 0.82f), Color.Transparent)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        Modifier.zIndex(5f).width(HeadWidth + 8.dp).fillMaxHeight()
            .background(Brush.horizontalGradient(if (isRtl) shade.asReversed() else shade))
    ) {
        rows.forEach { row ->
            Box(Modifier.offset(y = row.top).size(HeadWidth, row.height), contentAlignment = Alignment.Center) {
                if (row.isClips && row.items.isNotEmpty()) MuteHead(TimelineEditor.areClipsMuted(project), onMute)
                else {
                    val kind = row.items.firstOrNull { it.ref.kind == ItemKind.TEXT }?.ref?.kind ?: row.items.firstOrNull()?.ref?.kind
                    val icon = kind?.icon ?: when (row.lane) {
                        Lane.VIDEO -> StudioIcons.Clip
                        Lane.TEXT -> Icons.Outlined.Title
                        Lane.SOUND -> Icons.Outlined.MusicNote
                    }
                    val (ink, label) = when (kind) {
                        ItemKind.VIDEO_OVERLAY -> VideoBlue to R.string.lane_overlay
                        ItemKind.EFFECT -> EffectViolet to R.string.lane_effect
                        ItemKind.CAPTION -> TextPlum to R.string.lane_caption
                        else -> when (row.lane) {
                            Lane.VIDEO -> VideoBlue to R.string.lane_video
                            Lane.TEXT -> TextPlum to R.string.lane_text
                            Lane.SOUND -> SoundAmber to R.string.lane_sound
                        }
                    }
                    Box(Modifier.size(32.dp).background(ink.copy(alpha = 0.2f), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                        Icon(icon, stringResource(label), tint = ink, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MuteHead(isMuted: Boolean, onMute: (Boolean) -> Unit) {
    val label = stringResource(if (isMuted) R.string.lane_unmute else R.string.lane_mute)
    Box(
        Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp)
            .background(if (isMuted) Color.White else VideoBlue.copy(alpha = 0.24f), RoundedCornerShape(12.dp))
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Switch) { onMute(!isMuted) }
            .semantics { contentDescription = label }.testTag("lane_mute"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val ink = if (isMuted) Ink else VideoBlue
            Icon(StudioIcons.Clip, null, tint = ink.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
            Icon(if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, null, tint = ink, modifier = Modifier.size(22.dp))
        }
    }
}

/** How long the dragged item is now. It stays in one place, clear of the finger, and lights up when an edge sticks. */
@Composable
private fun BoxScope.LengthBubble(lengthMs: Long, isStuck: Boolean) {
    Text(
        seconds(lengthMs), style = MaterialTheme.typography.labelLarge, color = Ink,
        modifier = Modifier.align(Alignment.TopCenter).background(if (isStuck) SoundAmber else Color.White, CircleShape).padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Composable
private fun seconds(ms: Long) = stringResource(R.string.seconds, "%.1f".format(ms / 1000f))

/** A free place as long as the video. Its words say what it is for, and stay in view. */
@Composable
private fun EmptyLane(lane: Lane, totalMs: Long, viewMs: () -> Float, playheadPx: Float, state: TimelineState, onAdd: () -> Unit) {
    val density = LocalDensity.current
    val (ink, label) = when (lane) {
        Lane.VIDEO -> VideoBlue to R.string.tool_add_clip
        Lane.TEXT -> TextPlum to R.string.lane_add_text
        Lane.SOUND -> SoundAmber to R.string.lane_add_sound
    }
    // Only as wide as can be seen, because a long video is wider than Compose can lay out.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth.toFloat()
        val least = with(density) { 168.dp.toPx() }
        val start = { (playheadPx - state.px(viewMs())).coerceIn(-least, width) }
        val end = { (playheadPx + state.px(totalMs - viewMs())).coerceAtMost(width + least).coerceAtLeast(start() + least) }
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.layout { measurable, limits ->
                val from = start()
                val placeable = measurable.measure(Constraints.fixed((end() - from).roundToInt().coerceAtLeast(0), limits.maxHeight))
                layout(limits.maxWidth, limits.maxHeight) { placeable.placeRelative(from.roundToInt(), 0) }
            }.padding(horizontal = 1.dp, vertical = 5.dp).background(ink.copy(alpha = 0.12f), shape).border(1.dp, ink.copy(alpha = 0.3f), shape).clip(shape)
                .clickable(role = Role.Button, onClick = onAdd),
            contentAlignment = Alignment.CenterStart
        ) {
            val head = with(density) { HeadWidth.toPx() }
            Row(
                Modifier.offset { IntOffset((head - start()).coerceIn(0f, (end() - start() - least).coerceAtLeast(0f)).roundToInt(), 0) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Add, null, tint = ink, modifier = Modifier.size(20.dp))
                Text(stringResource(label), style = narrowLabel().copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1)
            }
        }
    }
}

/** Follows the last clip, and waits at the edge of the screen while the end is out of sight. */
@Composable
private fun AddButton(atPx: () -> Float, onAdd: () -> Unit) {
    Box(
        Modifier.offset { IntOffset(atPx().roundToInt(), 0) }.zIndex(4f).size(ClipHeight)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onAdd).testTag("timeline_add_clip"),
        contentAlignment = Alignment.Center
    ) {
        val shape = RoundedCornerShape(15.dp)
        Box(Modifier.size(46.dp).shadow(10.dp, shape).background(Color.White, shape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, stringResource(R.string.add), tint = Ink, modifier = Modifier.size(28.dp))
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
        Modifier.offset { IntOffset((atPx() - half).roundToInt(), 0) }.zIndex(1f).size(JoinWidth, ClipHeight)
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
    val measurer = rememberTextMeasurer(cacheSize = 8)
    val style = narrowLabel().copy(color = TextSecondary)
    // The same few numbers are drawn sixty times a second while the video plays.
    val labels = remember(measurer, style) { HashMap<Long, TextLayoutResult>() }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.clipToBounds()) {
        val view = viewMs()
        val stepMs = rulerStepSeconds(state.pxPerSecond, 52.dp.toPx()) * 1000L
        val from = view - state.ms(playheadPx)
        val until = view + state.ms(size.width - playheadPx)
        val dot = 1.25.dp.toPx()
        var at = ((from / stepMs).toLong() - 1).coerceAtLeast(0) * stepMs
        while (at <= minOf(totalMs.toFloat(), until + stepMs)) {
            val center = mirrored(playheadPx + state.px(at - view), isRtl)
            val text = labels.getOrPut(at) { measurer.measure(MediaUtils.formatCompactDuration(at), style) }
            drawText(text, topLeft = Offset(center - text.size.width / 2f, 1.dp.toPx()))
            drawCircle(TextMuted, dot, Offset(mirrored(playheadPx + state.px(at + stepMs / 2f - view), isRtl), 9.dp.toPx()))
            at += stepMs
        }
        val high = 9.dp.toPx()
        forVisible(beats, from, until) {
            val x = mirrored(playheadPx + state.px(it - view), isRtl)
            drawLine(SoundAmber, Offset(x, size.height - high), Offset(x, size.height - 1.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round)
        }
    }
}

private fun DrawScope.mirrored(x: Float, isRtl: Boolean) = if (isRtl) size.width - x else x

/** Calls [use] for the sorted [times] between two moments, without looking at all the others. */
internal inline fun forVisible(times: List<Long>, fromMs: Float, untilMs: Float, use: (Long) -> Unit) {
    var low = 0
    var high = times.size
    while (low < high) {
        val middle = (low + high) / 2
        if (times[middle] < fromMs) low = middle + 1 else high = middle
    }
    while (low < times.size && times[low] <= untilMs) use(times[low++])
}

@Composable
private fun Playhead(beats: List<Long>, positionMs: () -> Long, viewMs: () -> Float, playheadPx: Float, state: TimelineState, modifier: Modifier) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        val view = viewMs()
        val ruler = RulerHeight.toPx()
        // The beats reach down over the lanes only while something can be put on them.
        if (state.isDragging && state.reorder == null) forVisible(beats, view - state.ms(playheadPx), view + state.ms(size.width - playheadPx)) {
            val x = mirrored(playheadPx + state.px(it - view), isRtl)
            drawLine(SoundAmber.copy(alpha = 0.3f), Offset(x, ruler), Offset(x, size.height), 1.dp.toPx())
        }
        state.snapMs?.let {
            val x = mirrored(playheadPx + state.px(it - view), isRtl)
            drawLine(SoundAmber.copy(alpha = 0.35f), Offset(x, ruler), Offset(x, size.height), 9.dp.toPx())
            drawLine(SoundAmber, Offset(x, ruler), Offset(x, size.height), 3.dp.toPx())
            drawCircle(SoundAmber, 5.dp.toPx(), Offset(x, ruler))
        }
        val x = mirrored(playheadPx + state.px((state.heldMs ?: positionMs()) - view), isRtl)
        // A dark edge keeps the white line clear over a bright picture.
        val top = Offset(x, 19.dp.toPx())
        val end = Offset(x, size.height)
        drawLine(Ink.copy(alpha = 0.35f), top, end, 6.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White, top, end, 3.dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White, 7.5.dp.toPx(), top)
    }
}

@Composable
private fun TimelineItem(
    project: EditorSnapshot, item: ItemSpan, isSelected: Boolean, topPx: Float, rowPx: Float, bottomPx: Float, window: Window,
    positionMs: () -> Long, viewMs: () -> Float, playheadPx: Float, laneWidthPx: Float, headPx: Float, direction: Float,
    state: TimelineState, actions: TimelineActions, loadSoundLevels: suspend (String) -> List<Float>
) {
    val density = LocalDensity.current
    val currentProject by rememberUpdatedState(project)
    val currentItem by rememberUpdatedState(item)
    val reach = with(density) { SnapReach.toPx() }
    val tile = with(density) { ReorderTile.toPx() }
    val layer = with(density) { RowHeight.toPx() }
    val order = state.reorder?.takeIf { item.ref.kind == ItemKind.CLIP }
    val isHeld = state.isMoving(item.ref)
    val clip = if (item.ref.kind == ItemKind.CLIP) project.clips.find { it.id == item.ref.id } else null
    // A long item is laid out only as far as it can be seen. Its ends are then outside the screen.
    val from = item.startMs.coerceIn(minOf(window.fromMs, item.endMs), item.endMs)
    val to = item.endMs.coerceIn(from, maxOf(from, window.toMs))
    val skipPx = if (order != null) 0f else state.px((from - item.startMs).toFloat())
    val left = { playheadPx + state.px(from - viewMs()) }
    val widthPx = if (order != null) tile else state.px((to - from).toFloat()).coerceAtLeast(with(density) { 3.dp.toPx() })
    val name = describe(project, item)
    // The row where it was picked up, because its row changes while it goes up and down.
    val grabbedTop = remember(isHeld) { topPx }
    val index = if (order == null) 0 else project.clips.indexOfFirst { it.id == item.ref.id }
    val others = if (order != null && index > order.from) index - 1 else index
    val place by animateFloatAsState(
        (if (order != null && others >= order.to) others + 1 else others).toFloat(), spring(stiffness = 500f), label = "place"
    )

    fun x(): Float {
        val now = state.reorder?.takeIf { order != null } ?: return left()
        // While clips change places they are all the same size, around the one under the finger.
        val anchor = (if (state.grabX.isNaN()) laneWidthPx / 2 else state.grabX) - tile / 2
        return if (isHeld) anchor + now.movedPx else anchor + (place - now.from) * tile - now.scrolledPx
    }
    fun y(): Float = when {
        !isHeld -> topPx
        order != null -> topPx
        // A little up or down is only a finger that is not steady.
        abs(state.liftPx) < reach -> topPx
        else -> (grabbedTop + state.liftPx).coerceIn(with(density) { ClipHeight.toPx() }, bottomPx - rowPx)
    }
    val skipNow by rememberUpdatedState(skipPx)
    val selectedNow by rememberUpdatedState(isSelected)
    val inset = if (item.ref.kind == ItemKind.CLIP) 2.dp else 5.dp
    val pins = clip?.keyframes.orEmpty()
    val pinLabel = stringResource(R.string.timeline_go_to_point)

    Box(
        Modifier
            .offset { IntOffset(x().roundToInt(), y().roundToInt()) }
            .zIndex(if (isHeld) 6f else if (isSelected) 1f else 0f)
            // Most items are wider than the screen.
            .wrapContentWidth(Alignment.Start, unbounded = true)
            .width(with(density) { widthPx.toDp() })
            .height(with(density) { rowPx.toDp() })
            .graphicsLayer {
                val size = if (isHeld) 1.06f else 1f
                scaleX = if (order != null) size else 1f
                scaleY = size
                shadowElevation = if (isHeld) 12.dp.toPx() else 0f
                shape = RoundedCornerShape(14.dp)
            }
            .padding(horizontal = if (widthPx > 12 * density.density) 1.dp else 0.dp, vertical = inset)
            .pointerInput(item.ref, direction) {
                detectTapGestures { tap ->
                    val at = skipNow + if (direction < 0) size.width - tap.x else tap.x
                    val clipNow = currentProject.clips.find { it.id == currentItem.ref.id }.takeIf { currentItem.ref.kind == ItemKind.CLIP && selectedNow }
                    val pin = clipNow?.keyframes?.minByOrNull { abs(state.px(it.timeOffsetMs.toFloat()) - at) }
                    if (pin != null && abs(state.px(pin.timeOffsetMs.toFloat()) - at) < 22.dp.toPx()) actions.seekTo(currentItem.startMs + pin.timeOffsetMs)
                    else actions.select(currentItem.ref)
                }
            }
            .pointerInput(item.ref, direction) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        actions.select(item.ref)
                        actions.onSnap()
                        state.startMove(currentProject, positionMs(), item.ref, tile)
                    },
                    onDragEnd = state::end,
                    onDragCancel = state::end
                ) { change, amount ->
                    change.consume()
                    state.moveBy(amount.x * direction, amount.y, reach, layer)
                }
            }
            .semantics {
                contentDescription = name
                selected = isSelected
                onClick { actions.select(item.ref); true }
                if (isSelected && pins.isNotEmpty()) customActions = pins.mapIndexed { i, pin ->
                    CustomAccessibilityAction(pinLabel.format(i + 1)) { actions.seekTo(item.startMs + pin.timeOffsetMs); true }
                }
            }
            .testTag("item_${item.ref.id}")
    ) {
        ItemBody(project, item, clip, isSelected, name, left, skipPx, widthPx, laneWidthPx, headPx, positionMs, state, loadSoundLevels)
    }

    if (isSelected && order == null && !isHeld) {
        for (edge in TrimEdge.entries) {
            val isDragged = state.dragged == item.ref
            if (!isDragged && (if (edge == TrimEdge.START) from != item.startMs else to != item.endMs)) continue
            val isStart = edge == TrimEdge.START
            val edgeMs = if (isStart) item.startMs else item.endMs
            fun step(ms: Long): Boolean {
                state.startTrim(currentProject, positionMs(), item.ref, edge)
                state.trimBy(state.px(ms.toFloat()), 0f)
                state.end()
                return true
            }
            TrimHandle(
                edge, inset, topPx, rowPx, { playheadPx + state.px(edgeMs - viewMs()) },
                stringResource(if (isStart) R.string.trim_start else R.string.trim_end), ::step,
                Modifier.spotlight(if (isStart) "trim_start" else "trim_end").pointerInput(item.ref, edge, direction) {
                    detectHorizontalDragGestures(
                        onDragStart = { state.startTrim(currentProject, positionMs(), item.ref, edge) },
                        onDragEnd = state::end,
                        onDragCancel = state::end
                    ) { change, amount ->
                        change.consume()
                        state.trimBy(amount * direction, reach)
                    }
                }
            )
        }
    }
}

/** Sits just outside the item, so that even a very short item can be grabbed at either end. */
@Composable
private fun TrimHandle(
    edge: TrimEdge, inset: Dp, topPx: Float, rowPx: Float, edgePx: () -> Float, description: String, onStep: (Long) -> Boolean, gesture: Modifier
) {
    val density = LocalDensity.current
    val inside = with(density) { 7.dp.toPx() } // 1 dp over the item, so that no gap shows
    val touch = with(density) { HandleTouch.toPx() }
    val isStart = edge == TrimEdge.START
    val earlier = stringResource(R.string.trim_a_bit_earlier)
    val later = stringResource(R.string.trim_a_bit_later)
    Box(
        Modifier
            .offset { IntOffset((edgePx() + if (isStart) inside - touch else -inside).roundToInt(), topPx.roundToInt()) }
            .zIndex(3f)
            .size(HandleTouch, with(density) { rowPx.toDp() })
            .then(gesture)
            .semantics {
                contentDescription = description
                customActions = listOf(
                    CustomAccessibilityAction(earlier) { onStep(-ONE_STEP_MS) }, CustomAccessibilityAction(later) { onStep(ONE_STEP_MS) }
                )
            }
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
    project: EditorSnapshot, item: ItemSpan, clip: MediaClip?, isSelected: Boolean, name: String, left: () -> Float, skipPx: Float, widthPx: Float,
    laneWidthPx: Float, headPx: Float, positionMs: () -> Long, state: TimelineState, loadSoundLevels: suspend (String) -> List<Float>
) {
    val isOrdering = state.reorder != null
    val narrow = widthPx < with(LocalDensity.current) { 24.dp.toPx() }
    // Square ends join the trim handles without a gap.
    val shape = RoundedCornerShape(if (isSelected && !isOrdering) 0.dp else if (narrow) 3.dp else 12.dp)
    val fill = when (item.ref.kind) {
        ItemKind.CLIP, ItemKind.VIDEO_OVERLAY -> Fill.Sky
        ItemKind.EFFECT -> Fill.Violet
        ItemKind.TEXT, ItemKind.CAPTION, ItemKind.STICKER -> Fill.Rose
        ItemKind.SOUND -> Fill.Amber
    }
    val overlay = if (item.ref.kind == ItemKind.VIDEO_OVERLAY) project.pipOverlays.find { it.id == item.ref.id } else null
    val isStuck = isSelected && state.snapMs != null
    Box(
        Modifier.fillMaxSize().clip(shape).background(fill)
            .border(3.dp, if (isStuck) SoundAmber else if (isSelected) Color.White else Color.Transparent, shape)
    ) {
        when {
            clip != null -> ClipPictures(clip, left, skipPx, laneWidthPx, state)
            overlay != null -> OverlayPictures(overlay, left, skipPx, laneWidthPx, state)
            item.ref.kind == ItemKind.SOUND -> project.sounds.find { it.id == item.ref.id }?.let { SoundBars(it, left, skipPx, laneWidthPx, state, loadSoundLevels) }
        }
        // Words and marks stay in view beside the lane heads while a long item scrolls past.
        val sticky = Modifier.offset { IntOffset((headPx - left()).coerceIn(0f, maxOf(0f, widthPx - 56.dp.toPx())).roundToInt(), 0) }
        if (clip != null) {
            if (!isOrdering) ClipMarks(clip, item.endMs - item.startMs, with(LocalDensity.current) { widthPx.toDp() }, sticky.align(Alignment.TopStart))
            if (isSelected && !isOrdering && clip.keyframes.isNotEmpty()) Pins(clip, item.startMs, skipPx, positionMs, state)
        } else if (!narrow) {
            val ink = if (item.ref.kind == ItemKind.SOUND) InkOnSun else Color.White
            Row(
                sticky.align(Alignment.CenterStart).padding(start = if (isSelected) 14.dp else 6.dp, end = 8.dp)
                    // Keeps the name clear of the sound or the picture behind it.
                    .background(if (item.ref.kind == ItemKind.SOUND) SoundAmber else if (overlay != null) Smoke else Color.Transparent, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // A sticker is its own icon.
                if (item.ref.kind != ItemKind.STICKER) Icon(item.ref.kind.icon, null, tint = ink, modifier = Modifier.size(16.dp))
                if (overlay == null) Text(name, style = narrowLabel().copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** What was changed about a clip, and how long it is. The least important goes first when there is no room. */
@Composable
private fun ClipMarks(clip: MediaClip, lengthMs: Long, width: Dp, modifier: Modifier) {
    val icons = buildList {
        if (clip.isMuted && !clip.isFreezeFrame || clip.volume == 0f) add(Icons.AutoMirrored.Rounded.VolumeOff to R.string.label_muted)
        if (clip.look != null) add(StudioIcons.Look to R.string.mark_own_look)
        if (clip.speedCurve != SpeedCurvePreset.NONE) add(StudioIcons.Curve to R.string.speed_changing)
    }
    val speed = if (clip.speedCurve == SpeedCurvePreset.NONE && clip.speed != 1f) {
        stringResource(R.string.speed_value, "%.2f".format(clip.speed).trimEnd('0').trimEnd('.', ','))
    } else null
    val hasMarks = icons.isNotEmpty() || speed != null
    if (width < 30.dp || width < 64.dp && !hasMarks) return
    Row(
        modifier.padding(5.dp).background(Smoke, RoundedCornerShape(7.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        icons.forEach { (icon, label) -> Icon(icon, stringResource(label), tint = Color.White, modifier = Modifier.size(14.dp)) }
        val style = narrowLabel().copy(fontWeight = FontWeight.SemiBold)
        if (speed != null) Text(speed, style = style, color = SpeedSea, maxLines = 1)
        if (width >= (if (hasMarks) 96.dp else 64.dp)) Text(seconds(lengthMs), style = style, color = Color.White, maxLines = 1)
    }
}

/** The points of a clip's movement. The one at the playhead is filled with colour. */
@Composable
private fun Pins(clip: MediaClip, startMs: Long, skipPx: Float, positionMs: () -> Long, state: TimelineState) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val diamond = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val half = 8.dp.toPx()
        val now = positionMs() - startMs
        for (pin in clip.keyframes) {
            // A point at the very start or end stays whole.
            val x = mirrored((state.px(pin.timeOffsetMs.toFloat()) - skipPx), isRtl).let { if (it in 0f..size.width) it.coerceIn(half + 2, maxOf(half + 2, size.width - half - 2)) else it }
            if (x < -half || x > size.width + half) continue
            val y = size.height - half - 5.dp.toPx()
            diamond.rewind()
            diamond.moveTo(x, y - half); diamond.lineTo(x + half, y); diamond.lineTo(x, y + half); diamond.lineTo(x - half, y); diamond.close()
            drawPath(diamond, Ink, style = Stroke(4.dp.toPx(), join = StrokeJoin.Round))
            drawPath(diamond, if (abs(now - pin.timeOffsetMs) < 120) SoundAmber else Color.White)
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

/** Pictures of a video by time, ready to draw: looking one up makes nothing new. */
private class Film(strip: FilmstripCache.Strip) {
    private val stepMs = strip.stepMs
    private val pictures: List<ImageBitmap> = if (strip.frames.isEmpty()) emptyList() else {
        val ready = strip.frames.mapValues { it.value.asImageBitmap() }
        List(ready.keys.max() + 1) { i -> ready[i] ?: ready.getValue(ready.keys.minBy { abs(it - i) }) }
    }

    fun at(sourceMs: Long): ImageBitmap? = if (pictures.isEmpty()) null else pictures[(sourceMs / stepMs).toInt().coerceIn(pictures.indices)]
}

@Composable
private fun rememberFilm(path: String, durationMs: Long, isStill: Boolean): State<Film?> {
    val film = remember(path) { mutableStateOf(if (isStill) null else FilmstripCache.cached(path)?.let(::Film)) }
    LaunchedEffect(path, isStill) { if (!isStill && film.value == null) FilmstripCache.load(path, durationMs) { film.value = Film(it) } }
    return film
}

@Composable
private fun rememberStill(path: String?): State<ImageBitmap?> {
    val still = remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) { if (path != null) still.value = FilmstripCache.getRepresentativeThumbnail(path, isImage = true)?.asImageBitmap() }
    return still
}

@Composable
private fun ClipPictures(clip: MediaClip, left: () -> Float, skipPx: Float, laneWidthPx: Float, state: TimelineState) {
    val film by rememberFilm(clip.path, clip.durationMs, clip.isFreezeFrame)
    val still by rememberStill(clip.freezeImagePath.takeIf { clip.isFreezeFrame })
    val times = remember(clip) { ClipTimeMap.of(clip) }
    val ratio = (clip.displayWidth.toFloat() / clip.displayHeight.coerceAtLeast(1)).coerceIn(0.5f, 1.8f)
    PictureTiles(ratio, left, skipPx, laneWidthPx) { px ->
        val at = if (state.reorder != null) 0.0 else state.ms(px).toDouble()
        still ?: film?.at(clip.safeTrimStartMs + times.toSourceMs(at).toLong())
    }
}

@Composable
private fun OverlayPictures(item: PipOverlayItem, left: () -> Float, skipPx: Float, laneWidthPx: Float, state: TimelineState) {
    val film by rememberFilm(item.path, item.sourceDurationMs, !item.isVideo)
    val still by rememberStill(item.path.takeIf { !item.isVideo })
    val ratio = if (item.width > 0 && item.height > 0) (item.width.toFloat() / item.height).coerceIn(0.5f, 1.8f) else 1f
    PictureTiles(ratio, left, skipPx, laneWidthPx) { px -> still ?: film?.at(item.trimStartMs + state.ms(px).toLong()) }
}

/** Pictures side by side along an item. [picture] gets how far, in pixels, a tile is from the start of the item. */
@Composable
private fun PictureTiles(ratio: Float, left: () -> Float, skipPx: Float, laneWidthPx: Float, picture: (Float) -> ImageBitmap?) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxSize()) {
        val tile = size.height * ratio
        val start = left()
        val from = ((skipPx - minOf(start, 0f)) / tile).toInt().coerceAtLeast(0)
        val to = minOf(((skipPx + size.width) / tile).toInt(), ((skipPx + laneWidthPx - start) / tile).toInt())
        for (i in from..to) {
            val image = picture(i * tile) ?: continue
            val scale = maxOf(tile / image.width, size.height / image.height)
            val w = image.width * scale
            val h = image.height * scale
            val x = mirrored(i * tile - skipPx, isRtl).let { if (isRtl) it - tile else it }
            clipRect(x, 0f, x + tile, size.height) {
                drawImage(
                    image, dstOffset = IntOffset((x + (tile - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
                    dstSize = IntSize(w.roundToInt() + 1, h.roundToInt() + 1)
                )
            }
        }
    }
}

@Composable
private fun SoundBars(sound: SoundItem, left: () -> Float, skipPx: Float, laneWidthPx: Float, state: TimelineState, load: suspend (String) -> List<Float>) {
    var levels by remember(sound.path) { mutableStateOf(emptyList<Float>()) }
    LaunchedEffect(sound.path) { levels = load(sound.path) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxSize()) {
        if (levels.isEmpty() || sound.sourceDurationMs <= 0) return@Canvas
        val gap = 5.dp.toPx()
        val wide = 2.5.dp.toPx()
        val start = left()
        val from = ((skipPx - minOf(start, 0f)) / gap).toInt().coerceAtLeast(0)
        val to = minOf(((skipPx + size.width) / gap).toInt(), ((skipPx + laneWidthPx - start) / gap).toInt())
        val ink = InkOnSun.copy(alpha = 0.6f)
        for (i in from..to) {
            // Only the bars on the screen are worked out; a long song has tens of thousands.
            val sourceMs = sound.trimStartMs + state.ms((i + 0.5f) * gap)
            val level = levels[(sourceMs / sound.sourceDurationMs * levels.size).toInt().coerceIn(levels.indices)]
            val height = (abs(level) * size.height * 0.8f).coerceAtLeast(3.dp.toPx())
            val x = mirrored(i * gap + gap / 2 - skipPx, isRtl)
            drawRoundRect(ink, Offset(x - wide / 2, (size.height - height) / 2), Size(wide, height), CornerRadius(wide / 2))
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
        ItemKind.TEXT -> project.textOverlays.find { it.id == id }?.text?.replace('\n', ' ')
        ItemKind.CAPTION -> project.captions.find { it.id == id }?.text
        ItemKind.STICKER -> project.stickers.find { it.id == id }?.let { listOf(it.glyph, it.label).distinct().filterNot { word -> word.startsWith("shape:") }.joinToString(" ") }
        ItemKind.SOUND -> project.sounds.find { it.id == id }?.title
    }.orEmpty()
}
