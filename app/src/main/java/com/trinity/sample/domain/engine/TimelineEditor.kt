package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.TransitionPreset
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

enum class ItemKind { CLIP, VIDEO_OVERLAY, EFFECT, TEXT, CAPTION, STICKER, SOUND }

/** Points at one thing on the timeline. */
data class ItemRef(val kind: ItemKind, val id: String)

enum class TrimEdge { START, END }

/** An item's place on the timeline. */
data class ItemSpan(val ref: ItemRef, val startMs: Long, val endMs: Long)

/**
 * Every timeline edit, as a pure function from one project to the next. An edit that is not
 * possible returns the same project, so callers can compare to know if anything changed.
 */
object TimelineEditor {
    const val MIN_ITEM_MS = 300L

    /** The clip on screen at [atMs], or the last one when that is past the end. */
    fun clipAt(p: EditorSnapshot, atMs: Long): MediaClip? {
        var end = 0L
        return p.clips.firstOrNull { clip ->
            end += clip.effectiveDurationMs
            atMs < end
        } ?: p.clips.lastOrNull()
    }

    fun spans(p: EditorSnapshot): List<ItemSpan> = buildList {
        var at = 0L
        p.clips.forEach {
            add(ItemSpan(ItemRef(ItemKind.CLIP, it.id), at, at + it.effectiveDurationMs))
            at += it.effectiveDurationMs
        }
        p.pipOverlays.forEach { add(ItemSpan(ItemRef(ItemKind.VIDEO_OVERLAY, it.id), it.startMs, it.endMs)) }
        p.appliedEffects.forEach { add(ItemSpan(ItemRef(ItemKind.EFFECT, it.id), it.startMs, it.endMs)) }
        p.textOverlays.forEach { add(ItemSpan(ItemRef(ItemKind.TEXT, it.id), it.startMs, it.endMs)) }
        p.captions.forEach { add(ItemSpan(ItemRef(ItemKind.CAPTION, it.id), it.startMs, it.endMs)) }
        p.stickers.forEach { add(ItemSpan(ItemRef(ItemKind.STICKER, it.id), it.startMs, it.endMs)) }
        p.sounds.forEach { add(ItemSpan(ItemRef(ItemKind.SOUND, it.id), it.startMs, it.endMs)) }
    }

    fun span(p: EditorSnapshot, ref: ItemRef): ItemSpan? = spans(p).find { it.ref == ref }

    /**
     * Gives each item a row so that overlapping items never cover each other. Rows are filled
     * from the top, which is how extra tracks appear without the user managing them.
     */
    fun assignRows(items: List<ItemSpan>): Map<ItemRef, Int> {
        val rowEnds = mutableListOf<Long>()
        return items.sortedBy { it.startMs }.associate { item ->
            var row = rowEnds.indexOfFirst { it <= item.startMs }
            if (row < 0) {
                rowEnds += 0L
                row = rowEnds.lastIndex
            }
            rowEnds[row] = item.endMs
            item.ref to row
        }
    }

    /**
     * Rows for things that cover each other in the picture. [items] go from the back to the front,
     * and an item always gets a higher row than whatever it covers.
     */
    fun layerRows(items: List<ItemSpan>): Map<ItemRef, Int> {
        val rows = LinkedHashMap<ItemRef, Int>()
        items.forEachIndexed { i, item ->
            val below = items.subList(0, i).filter { it.meets(item) }.maxOfOrNull { rows.getValue(it.ref) } ?: -1
            rows[item.ref] = below + 1
        }
        return rows
    }

    private fun ItemSpan.meets(other: ItemSpan) = startMs < other.endMs && other.startMs < endMs

    /**
     * Moves an item in front of the next [steps] things it overlaps, or behind them when negative.
     * Items that do not overlap look the same in any order, so nothing changes for them.
     */
    fun restack(p: EditorSnapshot, ref: ItemRef, steps: Int): EditorSnapshot = when (ref.kind) {
        ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = restacked(p, ref, p.pipOverlays, steps) { it.id })
        ItemKind.EFFECT -> p.copy(appliedEffects = restacked(p, ref, p.appliedEffects, steps) { it.id })
        ItemKind.TEXT -> p.copy(textOverlays = restacked(p, ref, p.textOverlays, steps) { it.id })
        ItemKind.STICKER -> p.copy(stickers = restacked(p, ref, p.stickers, steps) { it.id })
        ItemKind.CLIP, ItemKind.CAPTION, ItemKind.SOUND -> p
    }

    private fun <T> restacked(p: EditorSnapshot, ref: ItemRef, list: List<T>, steps: Int, id: (T) -> String): List<T> {
        val from = list.indexOfFirst { id(it) == ref.id }
        val spans = spans(p).filter { it.ref.kind == ref.kind }.associateBy { it.ref.id }
        val own = spans[ref.id]
        if (from < 0 || own == null || steps == 0) return list
        val way = if (steps > 0) from + 1..list.lastIndex else from - 1 downTo 0
        val passed = way.filter { spans.getValue(id(list[it])).meets(own) }.take(abs(steps))
        val to = passed.lastOrNull() ?: return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** True when no clip can be heard. Still pictures have no sound, so they do not count. */
    fun areClipsMuted(p: EditorSnapshot): Boolean =
        p.clips.any { !it.isFreezeFrame } && (p.originalVolume == 0f || p.clips.all { it.isFreezeFrame || it.isMuted })

    /** Turns the sound of all clips off or on. */
    fun muteClips(p: EditorSnapshot, muted: Boolean): EditorSnapshot = p.copy(
        clips = p.clips.map { if (it.isFreezeFrame) it else it.copy(isMuted = muted) },
        originalVolume = if (!muted && p.originalVolume == 0f) 1f else p.originalVolume
    )

    /**
     * Moves one edge of an item by [deltaMs] of timeline time, measured from [p]. Clips on the
     * main lane close the gap; other items keep their opposite edge where it is.
     */
    fun trim(p: EditorSnapshot, ref: ItemRef, edge: TrimEdge, deltaMs: Long): EditorSnapshot {
        val span = span(p, ref) ?: return p
        if (ref.kind == ItemKind.CLIP) {
            return p.copy(clips = p.clips.map { if (it.id == ref.id) trimClip(it, edge, deltaMs) else it })
        }
        val limits = sourceRoom(p, ref)
        val start: Long
        val end: Long
        if (edge == TrimEdge.START) {
            val earliest = maxOf(0L, span.startMs - limits.first)
            end = span.endMs
            start = (span.startMs + deltaMs).coerceIn(earliest, maxOf(earliest, end - MIN_ITEM_MS))
        } else {
            start = span.startMs
            val latest = if (limits.second == Long.MAX_VALUE) maxOf(p.totalDurationMs, span.endMs) else span.endMs + limits.second
            end = (span.endMs + deltaMs).coerceIn(minOf(start + MIN_ITEM_MS, latest), latest)
        }
        return place(p, ref, start, end, start - span.startMs)
    }

    /** Moves an item in time without changing its length. Main-lane clips use [reorder]. */
    fun move(p: EditorSnapshot, ref: ItemRef, startMs: Long): EditorSnapshot {
        if (ref.kind == ItemKind.CLIP) return p
        val span = span(p, ref) ?: return p
        val length = span.endMs - span.startMs
        val latest = maxOf(0L, p.totalDurationMs - MIN_ITEM_MS)
        val start = startMs.coerceIn(0L, maxOf(latest, span.startMs))
        return place(p, ref, start, start + length, 0L)
    }

    fun reorder(p: EditorSnapshot, clipId: String, toIndex: Int): EditorSnapshot {
        val from = p.clips.indexOfFirst { it.id == clipId }
        if (from < 0) return p
        val to = toIndex.coerceIn(p.clips.indices)
        if (to == from) return p
        val clips = p.clips.toMutableList().apply { add(to, removeAt(from)) }
        return p.copy(clips = clips, selectedClipIndex = to)
    }

    fun delete(p: EditorSnapshot, ref: ItemRef): EditorSnapshot = when (ref.kind) {
        ItemKind.CLIP -> {
            val clips = p.clips.filterNot { it.id == ref.id }
            p.copy(clips = clips, selectedClipIndex = p.selectedClipIndex.coerceIn(0, maxOf(0, clips.lastIndex)))
        }
        ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = p.pipOverlays.filterNot { it.id == ref.id })
        ItemKind.EFFECT -> p.copy(appliedEffects = p.appliedEffects.filterNot { it.id == ref.id })
        ItemKind.TEXT -> p.copy(textOverlays = p.textOverlays.filterNot { it.id == ref.id })
        ItemKind.CAPTION -> p.copy(captions = p.captions.filterNot { it.id == ref.id })
        ItemKind.STICKER -> p.copy(stickers = p.stickers.filterNot { it.id == ref.id })
        ItemKind.SOUND -> p.copy(sounds = p.sounds.filterNot { it.id == ref.id })
    }

    /** Copies an item. A clip's copy follows it; any other copy starts where the original ends. */
    fun duplicate(p: EditorSnapshot, ref: ItemRef, newId: String = newId()): EditorSnapshot {
        val span = span(p, ref) ?: return p
        if (ref.kind == ItemKind.CLIP) {
            val index = p.clips.indexOfFirst { it.id == ref.id }
            // The transition to the next clip moves to the copy, which now comes before that clip.
            val clips = p.clips.toMutableList().apply {
                add(index + 1, p.clips[index].copy(id = newId))
                set(index, p.clips[index].copy(transitionAfter = TransitionPreset.NONE))
            }
            return p.copy(clips = clips, selectedClipIndex = index + 1)
        }
        // At the end of the video there is no room after the item, so the copy goes on top.
        val start = if (span.endMs <= p.totalDurationMs - MIN_ITEM_MS) span.endMs else span.startMs
        val copy = ItemRef(ref.kind, newId)
        return place(addCopy(p, ref, newId), copy, start, start + span.endMs - span.startMs, 0L)
    }

    /** Cuts an item in two at [atMs]. The first part keeps the id. */
    fun split(p: EditorSnapshot, ref: ItemRef, atMs: Long, newId: String = newId()): EditorSnapshot {
        val span = span(p, ref) ?: return p
        if (atMs - span.startMs < MIN_ITEM_MS || span.endMs - atMs < MIN_ITEM_MS) return p
        val second = ItemRef(ref.kind, newId)
        if (ref.kind == ItemKind.CLIP) return Motions.shareOut(splitClip(p, ref.id, atMs - span.startMs, newId), ref, second)
        val both = addCopy(p, ref, newId)
        val left = place(both, ref, span.startMs, atMs, 0L)
        val right = place(left, second, atMs, span.endMs, atMs - span.startMs)
        if (ref.kind == ItemKind.CAPTION) {
            // Each part keeps the words that are said during it.
            val words = p.captions.first { it.id == ref.id }.text
            val (before, after) = CaptionEdits.divide(words, (atMs - span.startMs).toFloat() / (span.endMs - span.startMs))
            return right.copy(captions = CaptionEdits.setText(CaptionEdits.setText(right.captions, ref.id, before), newId, after))
        }
        if (ref.kind != ItemKind.SOUND) return Motions.shareOut(right, ref, second)
        // A fade belongs to an end of the sound, so each part keeps only its own.
        return right.copy(sounds = right.sounds.map {
            when (it.id) {
                ref.id -> it.copy(fadeOutMs = 0L)
                newId -> it.copy(fadeInMs = 0L)
                else -> it
            }
        })
    }

    /**
     * Places that a dragged edge should stick to. The other clips move along when a clip is
     * trimmed, so their edges are no places to stick to then.
     */
    fun snapPoints(p: EditorSnapshot, playheadMs: Long, moving: ItemRef?): List<Long> = buildList {
        add(0L)
        add(playheadMs)
        addAll(p.beatMarkersMs)
        spans(p).filter { it.ref != moving && !(moving?.kind == ItemKind.CLIP && it.ref.kind == ItemKind.CLIP) }.forEach {
            add(it.startMs)
            add(it.endMs)
        }
    }.distinct().sorted()

    /** Shift that puts the closest of [edgesMs] on a snap point, or null if none is near. */
    fun snapShift(edgesMs: List<Long>, points: List<Long>, reachMs: Long): Long? {
        // Runs for every movement of the finger, over thousands of beats in a long project.
        var best: Long? = null
        for (edge in edgesMs) for (point in points) {
            val shift = point - edge
            if (abs(shift) <= reachMs && (best == null || abs(shift) < abs(best))) best = shift
        }
        return best
    }

    private fun trimClip(clip: MediaClip, edge: TrimEdge, deltaMs: Long): MediaClip {
        if (clip.isFreezeFrame) {
            val change = if (edge == TrimEdge.END) deltaMs else -deltaMs
            val length = (clip.durationMs + change).coerceIn(MIN_ITEM_MS, MAX_STILL_MS)
            val trimmed = clip.copy(durationMs = length, trimStartMs = 0L, trimEndMs = length)
            return OwnMoves.follow(clip, trimmed, if (edge == TrimEdge.START) length - clip.durationMs else 0L)
        }
        // The average speed keeps the handle under the finger, also with a speed curve.
        val span = clip.safeTrimEndMs - clip.safeTrimStartMs
        val speed = clip.averageSpeed
        val delta = (deltaMs * speed).roundToLong()
        // A clip that is already shorter, because it plays very fast, stays as it is.
        val shortest = (MIN_ITEM_MS * speed).roundToLong().coerceIn(100L, maxOf(100L, clip.durationMs)).coerceAtMost(span)
        val trimmed = if (edge == TrimEdge.START) {
            val latest = maxOf(0L, clip.safeTrimEndMs - shortest)
            clip.copy(trimStartMs = (clip.safeTrimStartMs + delta).coerceIn(0L, latest), trimEndMs = clip.safeTrimEndMs)
        } else {
            val earliest = minOf(clip.durationMs, clip.safeTrimStartMs + shortest)
            clip.copy(trimStartMs = clip.safeTrimStartMs, trimEndMs = (clip.safeTrimEndMs + delta).coerceIn(earliest, clip.durationMs))
        }
        return OwnMoves.follow(clip, trimmed)
    }

    private fun splitClip(p: EditorSnapshot, id: String, offsetMs: Long, newId: String): EditorSnapshot {
        val index = p.clips.indexOfFirst { it.id == id }
        val clip = p.clips[index]
        val first: MediaClip
        val second: MediaClip
        if (clip.isFreezeFrame) {
            val rest = clip.durationMs - offsetMs
            first = clip.copy(durationMs = offsetMs, trimEndMs = offsetMs)
            second = clip.copy(id = newId, durationMs = rest, trimEndMs = rest)
        } else {
            val played = ClipTimeMap.of(clip).toSourceMs(offsetMs.toDouble())
            val cut = clip.safeTrimStartMs + played.roundToLong()
            val share = (played / (clip.safeTrimEndMs - clip.safeTrimStartMs)).toFloat()
            val curveCut = clip.curveFrom + (clip.curveTo - clip.curveFrom) * share
            first = clip.copy(trimStartMs = clip.safeTrimStartMs, trimEndMs = cut, curveTo = curveCut)
            second = clip.copy(id = newId, trimStartMs = cut, trimEndMs = clip.safeTrimEndMs, curveFrom = curveCut)
        }
        val (before, after) = clip.keyframes.partition { it.timeOffsetMs <= offsetMs }
        // Both parts hold the look at the cut, so the picture does not jump there.
        val atCut = InterpolationEngine.evaluateKeyframes(clip.keyframes, offsetMs)
        fun hold(at: Long) = KeyframeItem(
            timeOffsetMs = at, scale = atCut.scale, offsetX = atCut.offsetX, offsetY = atCut.offsetY,
            rotationDeg = atCut.rotationDeg, opacity = atCut.opacity, volume = atCut.volume
        )
        val firstFrames = if (after.isEmpty()) before else before.filter { it.timeOffsetMs < offsetMs } + hold(offsetMs)
        val secondFrames = if (clip.keyframes.isEmpty()) emptyList() else
            listOf(hold(0L)) + after.map { it.copy(id = newId(), timeOffsetMs = it.timeOffsetMs - offsetMs) }
        val parts = listOf(
            first.copy(keyframes = firstFrames, transitionAfter = TransitionPreset.NONE, fadeOutMs = 0L),
            second.copy(keyframes = secondFrames, fadeInMs = 0L)
        )
        val clips = p.clips.toMutableList().apply {
            removeAt(index)
            addAll(index, parts)
        }
        return p.copy(clips = clips, selectedClipIndex = index + 1)
    }

    /** Unused source before and after an item. Things without a source can grow freely. */
    private fun sourceRoom(p: EditorSnapshot, ref: ItemRef): Pair<Long, Long> {
        when (ref.kind) {
            ItemKind.SOUND -> p.sounds.find { it.id == ref.id }?.let {
                return it.room()
            }
            ItemKind.VIDEO_OVERLAY -> p.pipOverlays.find { it.id == ref.id }?.let {
                if (it.isVideo && it.sourceDurationMs > 0) {
                    return it.trimStartMs to maxOf(0L, it.sourceDurationMs - it.trimStartMs - (it.endMs - it.startMs))
                }
            }
            else -> Unit
        }
        return Long.MAX_VALUE to Long.MAX_VALUE
    }

    /** Puts an item at [start]..[end] and skips [sourceShift] more of its source. */
    private fun place(p: EditorSnapshot, ref: ItemRef, start: Long, end: Long, sourceShift: Long): EditorSnapshot = when (ref.kind) {
        ItemKind.CLIP -> p
        ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = p.pipOverlays.map {
            if (it.id != ref.id) it
            else it.copy(startMs = start, endMs = end, trimStartMs = if (it.isVideo) maxOf(0L, it.trimStartMs + sourceShift) else 0L)
        })
        ItemKind.EFFECT -> p.copy(appliedEffects = p.appliedEffects.map { if (it.id == ref.id) it.copy(startMs = start, endMs = end) else it })
        ItemKind.TEXT -> p.copy(textOverlays = p.textOverlays.map { if (it.id == ref.id) it.copy(startMs = start, endMs = end) else it })
        ItemKind.CAPTION -> p.copy(captions = p.captions.map { if (it.id == ref.id) it.copy(startMs = start, endMs = end) else it }.sortedBy { it.startMs })
        ItemKind.STICKER -> p.copy(stickers = p.stickers.map { if (it.id == ref.id) it.copy(startMs = start, endMs = end) else it })
        ItemKind.SOUND -> p.copy(sounds = p.sounds.map {
            if (it.id != ref.id) return@map it
            val length = end - start
            it.part(sourceShift, length).copy(
                startMs = start, fadeInMs = it.fadeInMs.coerceAtMost(length), fadeOutMs = it.fadeOutMs.coerceAtMost(length)
            )
        })
    }

    private fun addCopy(p: EditorSnapshot, ref: ItemRef, id: String): EditorSnapshot = when (ref.kind) {
        ItemKind.CLIP -> p
        ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = p.pipOverlays + p.pipOverlays.filter { it.id == ref.id }.map { it.copy(id = id) })
        ItemKind.EFFECT -> p.copy(appliedEffects = p.appliedEffects + p.appliedEffects.filter { it.id == ref.id }.map { it.copy(id = id) })
        ItemKind.TEXT -> p.copy(textOverlays = p.textOverlays + p.textOverlays.filter { it.id == ref.id }.map { it.copy(id = id) })
        ItemKind.CAPTION -> p.copy(captions = p.captions + p.captions.filter { it.id == ref.id }.map { it.copy(id = id) })
        ItemKind.STICKER -> p.copy(stickers = p.stickers + p.stickers.filter { it.id == ref.id }.map { it.copy(id = id) })
        ItemKind.SOUND -> p.copy(sounds = p.sounds + p.sounds.filter { it.id == ref.id }.map { it.copy(id = id) })
    }

    private fun newId() = UUID.randomUUID().toString()

    const val MAX_STILL_MS = 60_000L
}
