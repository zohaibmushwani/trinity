package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

/** Where a new sound goes. */
enum class SoundPlace { AT_LINE, FROM_START, WHOLE_VIDEO }

/** Putting new sounds on the timeline. */
object SoundPlacing {
    private const val FADE_MS = 1000L
    private const val MOST_REPEATS = 300

    /** Where it starts. Close to the end of the video there is nothing left to hear, so then it is the beginning. */
    fun startOf(place: SoundPlace, totalMs: Long, playheadMs: Long): Long =
        if (place == SoundPlace.AT_LINE && playheadMs < totalMs - TimelineEditor.MIN_ITEM_MS) playheadMs.coerceAtLeast(0L) else 0L

    /**
     * The part [SoundItem.trimStartMs]..[SoundItem.trimEndMs] of [sound], cut off where the video ends,
     * and for [SoundPlace.WHOLE_VIDEO] repeated until there. Music ends softly.
     */
    fun items(sound: SoundItem, place: SoundPlace, totalMs: Long, playheadMs: Long): List<SoundItem> {
        val from = sound.trimStartMs.coerceIn(0L, maxOf(0L, sound.sourceDurationMs - 1))
        val length = minOf(sound.trimEndMs, sound.sourceDurationMs) - from
        if (length <= 0) return emptyList()
        var start = startOf(place, totalMs, playheadMs)
        val items = mutableListOf<SoundItem>()
        do {
            val room = if (totalMs > 0) totalMs - start else length
            val piece = minOf(length, room)
            items += sound.copy(
                id = if (items.isEmpty()) sound.id else UUID.randomUUID().toString(), startMs = start, trimStartMs = from, trimEndMs = from + piece
            )
            start += piece
        } while (place == SoundPlace.WHOLE_VIDEO && start < totalMs && items.size < MOST_REPEATS)
        if (sound.kind == SoundKind.MUSIC) {
            val last = items.last()
            items[items.lastIndex] = last.copy(fadeOutMs = minOf(FADE_MS, last.lengthMs / 2))
        }
        return items
    }

    /** Where moments of the source, in milliseconds, are heard on the timeline. Those that are cut off are left out. */
    fun heardAt(sound: SoundItem, sourceMs: List<Long>): List<Long> {
        val times = ClipTimeMap((sound.trimEndMs - sound.trimStartMs).toDouble(), sound.partSpeed)
        return sourceMs.filter { it in sound.trimStartMs until sound.trimEndMs }
            .map { sound.startMs + times.toTimelineMs((it - sound.trimStartMs).toDouble()).roundToLong() }
    }

    /** Moves the cuts between clips to the nearest beat that the clip before can reach. Beats stay where they are. */
    fun cutOnBeats(p: EditorSnapshot): EditorSnapshot {
        var out = p
        for (i in 0 until p.clips.lastIndex) {
            val ref = ItemRef(ItemKind.CLIP, p.clips[i].id)
            val span = TimelineEditor.span(out, ref) ?: continue
            val reached = p.beatMarkersMs.filter { it - span.startMs >= TimelineEditor.MIN_ITEM_MS }
                .sortedBy { abs(it - span.endMs) }.take(4).firstNotNullOfOrNull { beat ->
                    TimelineEditor.trim(out, ref, TrimEdge.END, beat - span.endMs)
                        .takeIf { abs((TimelineEditor.span(it, ref)?.endMs ?: 0L) - beat) <= BEAT_REACH_MS }
                }
            if (reached != null) out = reached
        }
        return out
    }

    /** Less than half a picture. */
    private const val BEAT_REACH_MS = 15L
}
