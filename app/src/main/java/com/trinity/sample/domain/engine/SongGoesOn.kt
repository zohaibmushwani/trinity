package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import java.util.UUID
import kotlin.math.abs

/** Music under a video that grows by recording. */
internal object SongGoesOn {
    private const val NEAR_MS = 50L
    private const val MOST_REPEATS = 300

    /**
     * [p] with its last song lasting until [untilMs], for a clip that starts at [fromMs]. A song that was cut off where the video
     * ended goes on, and one that is over begins again with the chosen part. A song that ended earlier did so on purpose.
     */
    fun until(p: EditorSnapshot, fromMs: Long, untilMs: Long): EditorSnapshot {
        val last = p.sounds.filter { it.kind == SoundKind.MUSIC }.maxByOrNull { it.endMs } ?: return p
        if (last.isMuted || last.lengthMs < TimelineEditor.MIN_ITEM_MS || last.endMs < fromMs - NEAR_MS || last.endMs >= untilMs) return p
        val isCutOff = abs(last.endMs - fromMs) <= NEAR_MS && last.speedPoints.isEmpty() && p.sounds.none { it.isPieceBefore(last) }
        val long = if (isCutOff) last.copy(trimEndMs = maxOf(last.trimEndMs, last.sourceDurationMs)) else last
        val items = mutableListOf(long)
        while (items.last().endMs < untilMs && items.size < MOST_REPEATS) {
            items += long.copy(id = UUID.randomUUID().toString(), startMs = items.last().endMs)
        }
        // Only the very end is soft.
        for (i in 0 until items.lastIndex) items[i] = items[i].copy(fadeOutMs = 0L)
        for (i in 1..items.lastIndex) items[i] = items[i].copy(fadeInMs = 0L)
        return p.copy(sounds = p.sounds.flatMap { if (it.id == last.id) items else listOf(it) })
    }

    /** A repeat of the same part right before it: the end of that part was chosen, not cut off by the video. */
    private fun SoundItem.isPieceBefore(next: SoundItem) =
        kind == next.kind && path == next.path && trimStartMs == next.trimStartMs && abs(endMs - next.startMs) <= NEAR_MS && id != next.id
}
