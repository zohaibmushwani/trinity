package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

/** Movement made by hand: the moments of a clip at which its place, size and loudness are set. Times are from the start of the clip. */
object OwnMoves {
    /** A change this close to a kept moment belongs to it. */
    private const val NEAR_MS = 120L

    fun near(clip: MediaClip, atMs: Long): KeyframeItem? =
        clip.keyframes.filter { abs(it.timeOffsetMs - atMs) < NEAR_MS }.minByOrNull { abs(it.timeOffsetMs - atMs) }

    /** The clip looks and sounds like [pose] at [atMs] from now on. */
    fun set(clip: MediaClip, atMs: Long, pose: EvaluatedKeyframe): MediaClip {
        val near = near(clip, atMs)
        val moment = KeyframeItem(
            id = near?.id ?: UUID.randomUUID().toString(),
            timeOffsetMs = near?.timeOffsetMs ?: atMs.coerceIn(0L, clip.effectiveDurationMs),
            scale = pose.scale.coerceIn(0.1f, 5f), offsetX = pose.offsetX.coerceIn(-1f, 1f), offsetY = pose.offsetY.coerceIn(-1f, 1f),
            rotationDeg = pose.rotationDeg.coerceIn(-180f, 180f), opacity = pose.opacity.coerceIn(0f, 1f), volume = pose.volume.coerceIn(0f, 1f)
        )
        return clip.copy(keyframes = (clip.keyframes.filterNot { it.id == moment.id } + moment).sortedBy { it.timeOffsetMs })
    }

    /**
     * [after] is [before] at another speed or with other ends. Every kept moment stays at its place in the recording.
     * Where moments are cut off, the clip keeps the look and loudness that it had at the cut. The edge of a picture
     * that was dragged at its start moved the rest by [stillShiftMs].
     */
    fun follow(before: MediaClip, after: MediaClip, stillShiftMs: Long = 0L): MediaClip {
        if (before.keyframes.isEmpty()) return after
        if (before.isFreezeFrame) return fit(after, before.keyframes, { it + stillShiftMs }, { it - stillShiftMs })
        val old = ClipTimeMap.of(before)
        val new = ClipTimeMap.of(after)
        val skipped = (after.safeTrimStartMs - before.safeTrimStartMs).toDouble()
        return fit(
            after, before.keyframes,
            { new.toTimelineMsBeyond(old.toSourceMsBeyond(it.toDouble()) - skipped).roundToLong() },
            { old.toTimelineMsBeyond(new.toSourceMsBeyond(it.toDouble()) + skipped).roundToLong() }
        )
    }

    /** Gives [clip] the [moments] of another clip, as far as they fit in its length. */
    fun fit(clip: MediaClip, moments: List<KeyframeItem>, toNew: (Long) -> Long = { it }, toOld: (Long) -> Long = { it }): MediaClip {
        if (moments.isEmpty()) return clip
        val length = clip.effectiveDurationMs
        val moved = moments.sortedBy { it.timeOffsetMs }.map { it.copy(timeOffsetMs = toNew(it.timeOffsetMs)) }
        val inside = moved.filter { it.timeOffsetMs in 0L..length }
        // The last moment that was cut off stands at the edge now. One that is right there already does the same.
        fun edge(cutOff: KeyframeItem?, atMs: Long, nearest: KeyframeItem?): KeyframeItem? {
            if (cutOff == null || nearest != null && abs(nearest.timeOffsetMs - atMs) < NEAR_MS / 2) return null
            val pose = InterpolationEngine.evaluateKeyframes(moments, toOld(atMs))
            return cutOff.copy(
                timeOffsetMs = atMs, scale = pose.scale, offsetX = pose.offsetX, offsetY = pose.offsetY,
                rotationDeg = pose.rotationDeg, opacity = pose.opacity, volume = pose.volume
            )
        }
        val first = edge(moved.lastOrNull { it.timeOffsetMs < 0L }, 0L, inside.firstOrNull())
        val last = edge(moved.firstOrNull { it.timeOffsetMs > length }, length, inside.lastOrNull())
        return clip.copy(keyframes = listOfNotNull(first) + inside + listOfNotNull(last))
    }

    // The player rests on whole pictures, so a moment can be a little beside the place it was sent to.
    fun before(clip: MediaClip, atMs: Long): Long? = clip.keyframes.map { it.timeOffsetMs }.filter { it <= atMs - NEAR_MS / 2 }.maxOrNull()
    fun after(clip: MediaClip, atMs: Long): Long? = clip.keyframes.map { it.timeOffsetMs }.filter { it >= atMs + NEAR_MS / 2 && it <= clip.effectiveDurationMs }.minOrNull()
}
