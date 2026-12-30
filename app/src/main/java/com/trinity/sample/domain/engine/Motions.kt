package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.Motion

enum class MotionPart {
    IN, OUT, LOOP;

    /** The part of the video that shows this movement, for an item that is on screen from [startMs] to [endMs]. */
    fun playedSpan(motion: Motion, startMs: Long, endMs: Long): Pair<Long, Long> = when (this) {
        IN -> startMs to minOf(endMs, startMs + motion.enterMs + 500)
        OUT -> maxOf(startMs, endMs - motion.leaveMs - 500) to endMs
        // Twice round.
        LOOP -> startMs to minOf(endMs, startMs + 3_200)
    }
}

/** The ready movement of an item on the timeline. */
object Motions {
    const val SHORTEST_MS = 200L
    const val LONGEST_MS = 3_000L

    /** Null for things that are not seen, or that cannot move. */
    fun of(p: EditorSnapshot, ref: ItemRef): Motion? = when (ref.kind) {
        ItemKind.CLIP -> p.clips.find { it.id == ref.id }?.motion
        ItemKind.TEXT -> p.textOverlays.find { it.id == ref.id }?.motion
        ItemKind.STICKER -> p.stickers.find { it.id == ref.id }?.motion
        ItemKind.VIDEO_OVERLAY -> p.pipOverlays.find { it.id == ref.id }?.motion
        else -> null
    }

    fun change(p: EditorSnapshot, ref: ItemRef, change: (Motion) -> Motion): EditorSnapshot = when (ref.kind) {
        ItemKind.CLIP -> p.copy(clips = p.clips.map { if (it.id == ref.id) it.copy(motion = change(it.motion)) else it })
        ItemKind.TEXT -> p.copy(textOverlays = p.textOverlays.map { if (it.id == ref.id) it.copy(motion = change(it.motion)) else it })
        ItemKind.STICKER -> p.copy(stickers = p.stickers.map { if (it.id == ref.id) it.copy(motion = change(it.motion)) else it })
        ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = p.pipOverlays.map { if (it.id == ref.id) it.copy(motion = change(it.motion)) else it })
        else -> p
    }

    /** After a cut the first part still comes in and the second still goes away, but nothing happens at the cut. */
    fun shareOut(p: EditorSnapshot, first: ItemRef, second: ItemRef): EditorSnapshot =
        change(change(p, first) { it.copy(leave = EnterPreset.NONE) }, second) { it.copy(enter = EnterPreset.NONE) }

    /** The longest that coming in or going away can take, so that both fit when both are used. */
    fun longestMs(itemMs: Long): Long = itemMs.coerceIn(SHORTEST_MS, LONGEST_MS)
}
