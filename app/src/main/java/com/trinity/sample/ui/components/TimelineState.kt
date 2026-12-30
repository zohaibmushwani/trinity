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
    /** The user tapped an empty lane. */
    fun add(lane: Lane)
    /** The user tapped the plus. */
    fun openAdd() = add(Lane.VIDEO)
    /** The user tapped the place between the clip with this id and the next one. */
    fun openJoin(clipId: String)
    /** The sound of all clips. */
    fun muteClips(muted: Boolean) = Unit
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

    /** Where the playhead was when a drag started. It rests there until the finger leaves. */
    var heldMs by mutableStateOf<Long?>(null)
        private set

    /** Extra shift while the start of a clip is trimmed, so the handle stays under the finger. */
    var shiftMs by mutableFloatStateOf(0f)
        private set

    /** How far the timeline went by itself because the finger is at the edge of the screen. */
    var scrollMs by mutableFloatStateOf(0f)
        private set

    /** Where the dragged edge is stuck now, for the guide line. */
    var snapMs by mutableStateOf<Long?>(null)
        private set

    var reorder by mutableStateOf<Reorder?>(null)
        private set

    /** The item under the finger, and how far it was lifted from its row. */
    var dragged by mutableStateOf<ItemRef?>(null)
        private set
    var liftPx by mutableFloatStateOf(0f)
        private set

    /** -1..1 while a drag is near the start or the end of the screen. */
    var pull by mutableFloatStateOf(0f)
        private set

    /** The whole project fits on the screen: it stands still and the playhead moves over it. */
    var isOverview by mutableStateOf(false)
        private set
    private var overviewMs by mutableFloatStateOf(0f)

    /** [movedPx] is how far the finger went, [scrolledPx] how far the other clips went the other way. */
    data class Reorder(val clipId: String, val from: Int, val to: Int, val movedPx: Float, val scrolledPx: Float = 0f)

    private var base: EditorSnapshot? = null
    private var edge: TrimEdge? = null
    private var points = emptyList<Long>()
    private var moved = 0f
    private var minZoom = 1f
    private var maxZoom = 1f
    private var fitZoom = 1f
    private var fingerX = Float.NaN
    private var tilePx = 1f

    /** Where the finger took hold of the item. */
    var grabX = Float.NaN
        private set

    val isDragging: Boolean get() = heldMs != null
    /** True while the whole item is carried, and not only one of its ends. */
    fun isMoving(item: ItemRef): Boolean = dragged == item && edge == null

    /** [widthPx] is the room for the lanes; [headPx] of it, at the start, is under the lane heads. */
    fun setLimits(density: Float, longestMs: Long, widthPx: Float, headPx: Float) {
        val seconds = longestMs.coerceAtLeast(1000L) / 1000f
        fitZoom = (widthPx - headPx - FIT_MARGIN * density).coerceAtLeast(1f) / seconds
        maxZoom = 120f * density
        minZoom = minOf(2f * density, fitZoom)
        if (isOverview && !isDragging) {
            pxPerSecond = fitZoom.coerceAtMost(maxZoom)
            overviewMs = longestMs / 2f - ms(headPx / 2)
        } else pxPerSecond = (if (pxPerSecond == 0f) START_ZOOM * density else pxPerSecond).coerceIn(minZoom, maxZoom)
    }

    fun zoomBy(factor: Float) {
        isOverview = false
        pxPerSecond = (pxPerSecond * factor).coerceIn(minZoom, maxZoom)
    }

    /** Shows the whole project, or goes back to a size that is easy to edit. */
    fun toggleOverview(density: Float) {
        if (isDragging) return
        isOverview = !isOverview
        if (!isOverview) pxPerSecond = (START_ZOOM * density).coerceIn(minZoom, maxZoom)
    }

    /** The moment in the middle of the screen. */
    fun viewMs(positionMs: Long): Float = (if (isOverview) overviewMs else (heldMs ?: positionMs).toFloat()) + shiftMs + scrollMs

    fun px(ms: Float): Float = ms * pxPerSecond / 1000f
    fun ms(px: Float): Float = px * 1000f / pxPerSecond

    fun startTrim(project: EditorSnapshot, playheadMs: Long, item: ItemRef, edge: TrimEdge) {
        this.edge = edge
        start(project, playheadMs, item)
    }

    fun trimBy(px: Float, reachPx: Float) {
        moved += px
        apply(reachPx)
    }

    fun startMove(project: EditorSnapshot, playheadMs: Long, item: ItemRef, tilePx: Float) {
        edge = null
        this.tilePx = tilePx
        start(project, playheadMs, item)
        val index = project.clips.indexOfFirst { it.id == item.id }
        if (item.kind == ItemKind.CLIP && index >= 0) reorder = Reorder(item.id, index, index, 0f)
    }

    /** [layerPx] is the height of a row: that far up or down brings the item one layer to the front or the back. */
    fun moveBy(px: Float, downPx: Float, reachPx: Float, layerPx: Float) {
        moved += px
        liftPx += downPx
        this.layerPx = layerPx
        if (reorder == null) apply(reachPx) else applyOrder()
    }

    /** The finger is at [x], measured from the start of the timeline. */
    fun fingerAt(x: Float, startPx: Float, widthPx: Float, zonePx: Float) {
        fingerX = x
        val near = when {
            !isDragging || grabX.isNaN() -> 0f
            x < startPx + zonePx -> -((startPx + zonePx - x) / zonePx).coerceAtMost(1f)
            x > widthPx - zonePx -> ((x - widthPx + zonePx) / zonePx).coerceAtMost(1f)
            else -> 0f
        }
        // Taking hold of something that is already near the edge must not start a journey.
        pull = if (near * (x - grabX) > 0f) near else 0f
    }

    /** Goes on by [px] towards the edge the finger is at, as long as the dragged item can follow. */
    fun autoScroll(px: Float) {
        val project = base ?: return
        val order = reorder
        if (order != null) {
            val place = (order.from * tilePx + order.movedPx + order.scrolledPx + px).coerceIn(-tilePx, project.clips.size * tilePx)
            reorder = order.copy(scrolledPx = place - order.from * tilePx - order.movedPx)
            applyOrder()
            return
        }
        moved += px
        scrollMs += ms(px)
        // Without sticking, or it would never get past the first beat.
        if (apply(0f)) return
        moved -= px
        scrollMs -= ms(px)
    }

    private var layerPx = 0f
    private var shown: ItemSpan? = null

    /** Works out the project from its state at the start of the drag. False if the item is where it was. */
    private fun apply(reachPx: Float): Boolean {
        val project = base ?: return false
        val item = dragged ?: return false
        val span = TimelineEditor.span(project, item) ?: return false
        val trimmed = edge
        val change: (EditorSnapshot) -> EditorSnapshot = if (trimmed != null) {
            val edgeMs = if (trimmed == TrimEdge.START) span.startMs else span.endMs
            val toMs = snapped(listOf(edgeMs), reachPx);
            { TimelineEditor.trim(it, item, trimmed, toMs) }
        } else {
            val layers = if (layerPx > 0f) -(liftPx / layerPx).roundToInt() else 0
            val toMs = span.startMs + snapped(listOf(span.startMs, span.endMs), reachPx);
            { TimelineEditor.restack(TimelineEditor.move(it, item, toMs), item, layers) }
        }
        val result = change(project)
        // A recorded or picked clip can have come since the drag began, and must not be lost.
        actions.drag { p -> if (p == project) result else change(p) }
        val now = TimelineEditor.span(result, item) ?: return false
        if (trimmed != null) {
            // The clip itself does not move, so move the view by what was cut off.
            if (item.kind == ItemKind.CLIP && trimmed == TrimEdge.START) shiftMs = (now.endMs - span.endMs).toFloat()
            actions.seekTo(if (trimmed == TrimEdge.START) now.startMs else (now.endMs - 1).coerceAtLeast(now.startMs))
        }
        return (now != shown).also { shown = now }
    }

    private fun applyOrder() {
        val order = reorder ?: return
        val last = base?.clips?.lastIndex ?: return
        val to = (order.from + ((moved + order.scrolledPx) / tilePx).roundToInt()).coerceIn(0, last)
        if (to != order.to) actions.onSnap()
        reorder = order.copy(to = to, movedPx = moved)
    }

    fun end() {
        if (!isDragging) return
        val order = reorder
        var rest = heldMs
        if (order != null && order.to != order.from) {
            val result = base?.let { TimelineEditor.reorder(it, order.clipId, order.to) }
            actions.drag { p -> if (p == base) result ?: p else TimelineEditor.reorder(p, order.clipId, order.to) }
            // The clip went out of sight if it went far, so the playhead goes with it.
            rest = result?.let { TimelineEditor.span(it, ItemRef(ItemKind.CLIP, order.clipId)) }?.startMs ?: rest
        } else if (edge == null && scrollMs != 0f) rest = shown?.startMs ?: rest
        actions.endDrag()
        rest?.let(actions::seekTo)
        base = null
        edge = null
        shown = null
        points = emptyList()
        reorder = null
        dragged = null
        snapMs = null
        shiftMs = 0f
        scrollMs = 0f
        liftPx = 0f
        pull = 0f
        grabX = Float.NaN
        heldMs = null
    }

    private fun start(project: EditorSnapshot, playheadMs: Long, item: ItemRef) {
        base = project
        moved = 0f
        grabX = fingerX
        points = TimelineEditor.snapPoints(project, playheadMs, item)
        shown = TimelineEditor.span(project, item)
        dragged = item
        heldMs = playheadMs
        actions.startDrag()
    }

    private fun snapped(edges: List<Long>, reachPx: Float): Long {
        val delta = ms(moved).roundToLong()
        val shift = if (reachPx <= 0f) null else TimelineEditor.snapShift(edges.map { it + delta }, points, ms(reachPx).roundToLong())
        val at = if (shift == null) null else edges.map { it + delta + shift }.first { it in points }
        if (at != null && at != snapMs) actions.onSnap()
        snapMs = at
        return delta + (shift ?: 0L)
    }

    private companion object {
        const val START_ZOOM = 24f
        const val FIT_MARGIN = 16f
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
    // The highest row is what lies in front in the picture.
    fun layers(vararg kinds: ItemKind): List<List<ItemSpan>> {
        val items = kinds.flatMap { byKind[it].orEmpty() }
        val places = TimelineEditor.layerRows(items)
        return List((places.values.maxOrNull() ?: -1) + 1) { row -> items.filter { places[it.ref] == row } }.asReversed()
    }
    fun atLeastOne(rows: List<List<ItemSpan>>) = rows.ifEmpty { listOf(emptyList()) }
    return listOf(
        LaneRows(Lane.VIDEO, listOf(byKind[ItemKind.CLIP].orEmpty()) + layers(ItemKind.VIDEO_OVERLAY) + layers(ItemKind.EFFECT)),
        LaneRows(Lane.TEXT, atLeastOne(layers(ItemKind.STICKER, ItemKind.TEXT) + rows(ItemKind.CAPTION))),
        LaneRows(Lane.SOUND, atLeastOne(rows(ItemKind.SOUND)))
    )
}

/** Seconds between the numbers on the ruler, so that they never touch. */
fun rulerStepSeconds(pxPerSecond: Float, minGapPx: Float): Int =
    listOf(1, 2, 5, 10, 15, 30, 60, 120, 300, 600).firstOrNull { it * pxPerSecond >= minGapPx } ?: 1800
