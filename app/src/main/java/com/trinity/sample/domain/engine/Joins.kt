package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.TransitionPreset

/**
 * The place where the clip [clipId] ends and the next one starts. A transition there takes
 * [halfMs] from each of the two clips, so it never changes the length of the video.
 */
data class Join(val clipId: String, val nextId: String, val atMs: Long, val transition: TransitionPreset, val halfMs: Long, val longestMs: Long)

object Joins {
    const val SHORTEST_MS = 200L
    private const val LONGEST_MS = 2000L

    fun of(clips: List<MediaClip>): List<Join> {
        var at = 0L
        return clips.zipWithNext { clip, next ->
            at += clip.effectiveDurationMs
            // Each clip gives at most half of itself, so transitions at both of its ends never meet.
            val longest = minOf(LONGEST_MS, clip.effectiveDurationMs, next.effectiveDurationMs).coerceAtLeast(0L)
            val wanted = if (clip.transitionMs > 0) clip.transitionMs else clip.transitionAfter.durationMs
            val length = if (clip.transitionAfter == TransitionPreset.NONE) 0L else minOf(wanted, longest)
            Join(clip.id, next.id, at, clip.transitionAfter, length / 2, longest)
        }
    }

    fun nearest(project: EditorSnapshot, atMs: Long): Join? = of(project.clips).minByOrNull { kotlin.math.abs(it.atMs - atMs) }
}
