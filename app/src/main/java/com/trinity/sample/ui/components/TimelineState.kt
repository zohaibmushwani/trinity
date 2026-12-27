package com.trinity.sample.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.ItemSpan
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.TrimEdge
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** What the timeline asks the editor to do. */
interface TimelineActions {
    fun seekTo(ms: Long)
    fun select(item: ItemRef?)
    fun startDrag()
    fun drag(change: (EditorSnapshot) -> EditorSnapshot)
    fun endDrag()
    /** The dragged edge just stuck to something. */
    fun onSnap()
    /** The user tapped an empty lane, or the plus after the last clip. */
    fun add(lane: Lane)
    /** The user tapped the place between the clip with this id and the next one. */
    fun openJoin(clipId: String)
}

/**
 * Zoom and drags of the timeline. Finger movements are in pixels in reading direction, so the
 * same code works for left-to-right and right-to-left layouts.
 */
@Stable
class TimelineState(val actions: TimelineActions) {
    /** Pixels for one second. */
    var pxPerSecond by mutableFloatStateOf(0f)
        private set

    /** While an item is dragged the timeline holds still here instead of following the player. */
    var heldMs by mutableStateOf<Long?>(null)
        private set

    /** Extra shift while the start of a clip is trimmed, so the handle stays under the finger. */
    var shiftMs by mutableFloatStateOf(0f)
        private set

    /** Where the dragged edge is stuck now, for the guide line. */
    var snapMs by mutableStateOf<Long?>(null)
        private set

    var reorder by mutableStateOf<Reorder?>(null)
        private set

    data class Reorder(val clipId: String, val from: Int, val to: Int, val movedPx: Float)

    private var base: EditorSnapshot? = null
    private var moved = 0f
    private var minZoom = 1f
    private var maxZoom = 1f

    val isDragging: Boolean get() = heldMs != null

    fun setLimits(density: Float, longestMs: Long) {
        minZoom = 2f * density
        // Compose cannot lay out wider things than this.
        maxZoom = minOf(120f * density, MAX_WIDTH_PX / (longestMs.coerceAtLeast(1000L) / 1000f)).coerceAtLeast(minZoom)
        pxPerSecond = (if (pxPerSecond == 0f) START_ZOOM * density else pxPerSecond).coerceIn(minZoom, maxZoom)
    }

    fun zoomBy(factor: Float) {
        pxPerSecond = (pxPerSecond * factor).coerceIn(minZoom, maxZoom)
    }

    fun px(ms: Float): Float = ms * pxPerSecond / 1000f
    fun ms(px: Float): Float = px * 1000f / pxPerSecond

    fun startTrim(project: EditorSnapshot, playheadMs: Long) = start(project, playheadMs)

    fun trimBy(item: ItemRef, edge: TrimEdge, px: Float, reachPx: Float) {
        val project = base ?: return
        val span = TimelineEditor.span(project, item) ?: return
        moved += px
        val edgeMs = if (edge == TrimEdge.START) span.startMs else span.endMs
        val delta = snapped(project, item, listOf(edgeMs), reachPx)
        val result = TimelineEditor.trim(project, item, edge, delta)
        actions.drag { result }
        val now = TimelineEditor.span(result, item) ?: return
        if (item.kind == ItemKind.CLIP && edge == TrimEdge.START) {
            // The clip itself does not move, so move the view by what was cut off.
            shiftMs = (now.endMs - span.endMs).toFloat()
        }
        actions.seekTo(if (edge == TrimEdge.START) now.startMs else (now.endMs - 1).coerceAtLeast(now.startMs))
    }

    fun startMove(project: EditorSnapshot, playheadMs: Long, item: ItemRef) {
        start(project, playheadMs)
        val index = project.clips.indexOfFirst { it.id == item.id }
        if (item.kind == ItemKind.CLIP) reorder = Reorder(item.id, index, index, 0f)
    }

    fun moveBy(item: ItemRef, px: Float, reachPx: Float, tilePx: Float) {
        val project = base ?: return
        moved += px
        val order = reorder
        if (order != null) {
            val to = (order.from + (moved / tilePx).roundToInt()).coerceIn(project.clips.indices)
            if (to != order.to) actions.onSnap()
            reorder = order.copy(to = to, movedPx = moved)
            return
        }
        val span = TimelineEditor.span(project, item) ?: return
        val delta = snapped(project, item, listOf(span.startMs, span.endMs), reachPx)
        actions.drag { TimelineEditor.move(it, item, span.startMs + delta) }
    }

    fun end() {
        val order = reorder
        if (order != null) actions.drag { TimelineEditor.reorder(it, order.clipId, order.to) }
        actions.endDrag()
        heldMs?.let(actions::seekTo)
        base = null
        reorder = null
        snapMs = null
        shiftMs = 0f
        heldMs = null
    }

    private fun start(project: EditorSnapshot, playheadMs: Long) {
        base = project
        moved = 0f
        heldMs = playheadMs
        actions.startDrag()
    }

    private fun snapped(project: EditorSnapshot, item: ItemRef, edges: List<Long>, reachPx: Float): Long {
        val delta = ms(moved).roundToLong()
        val points = TimelineEditor.snapPoints(project, heldMs ?: 0L, item)
        val shift = TimelineEditor.snapShift(edges.map { it + delta }, points, ms(reachPx).roundToLong())
        val at = if (shift == null) null else edges.map { it + delta + shift }.first { it in points }
        if (at != null && at != snapMs) actions.onSnap()
        snapMs = at
        return delta + (shift ?: 0L)
    }

    private companion object {
        const val START_ZOOM = 24f
        const val MAX_WIDTH_PX = 200_000f
    }
}

/** The three lanes a beginner sees. Extra rows open inside them only when things overlap. */
enum class Lane { VIDEO, TEXT, SOUND }

data class LaneRows(val lane: Lane, val rows: List<List<ItemSpan>>)

fun lanesOf(project: EditorSnapshot): List<LaneRows> {
    val byKind = TimelineEditor.spans(project).groupBy { it.ref.kind }
    fun rows(vararg kinds: ItemKind): List<List<ItemSpan>> {
        val items = kinds.flatMap { byKind[it].orEmpty() }
        val places = TimelineEditor.assignRows(items)
        return List((places.values.maxOrNull() ?: -1) + 1) { row -> items.filter { places[it.ref] == row } }
    }
    fun atLeastOne(rows: List<List<ItemSpan>>) = rows.ifEmpty { listOf(emptyList()) }
    return listOf(
        LaneRows(Lane.VIDEO, listOf(byKind[ItemKind.CLIP].orEmpty()) + rows(ItemKind.VIDEO_OVERLAY) + rows(ItemKind.EFFECT)),
        LaneRows(Lane.TEXT, atLeastOne(rows(ItemKind.TEXT, ItemKind.STICKER) + rows(ItemKind.CAPTION))),
        LaneRows(Lane.SOUND, atLeastOne(rows(ItemKind.SOUND)))
    )
}

/** Seconds between the numbers on the ruler, so that they never touch. */
fun rulerStepSeconds(pxPerSecond: Float, minGapPx: Float): Int =
    listOf(1, 2, 5, 10, 15, 30, 60, 120, 300, 600).firstOrNull { it * pxPerSecond >= minGapPx } ?: 1800
