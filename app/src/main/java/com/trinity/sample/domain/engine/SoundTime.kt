package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.data.model.VolumePoint
import kotlin.math.roundToLong

/** How loud things can be set, as a multiple of the recording. */
object MixLimits {
    /** One clip or sound. */
    const val ITEM = 3f
    /** Everything of one kind. */
    const val TRACK = 2f
}

/** Time in the whole source of a sound that has its own speed, or null at normal speed. */
private fun SoundItem.wholeMap(): ClipTimeMap? {
    val points = sourceSpeed.ifEmpty { return null }
    val whole = maxOf(sourceDurationMs, trimEndMs, 1L).toDouble()
    val inside = points.filter { it.first > 0 && it.first < whole }.map { (it.first / whole).toFloat() to it.second }
    return ClipTimeMap(whole, listOf(0f to points.first().second) + inside + (1f to points.last().second))
}

/** The part that begins [shiftMs] later on the timeline than this one and lasts [lengthMs]. The sound stays at its moment. */
internal fun SoundItem.part(shiftMs: Long, lengthMs: Long): SoundItem {
    val moved = if (shiftMs == 0L) envelope else envelope.map { it.copy(atMs = it.atMs - shiftMs) }
    val map = wholeMap()
    if (map == null) {
        val from = trimStartMs + shiftMs
        return copy(trimStartMs = from, trimEndMs = from + lengthMs, envelope = moved)
    }
    if (shiftMs == 0L && lengthMs == this.lengthMs) return this
    val at = map.toTimelineMs(trimStartMs.toDouble()) + shiftMs
    val from = if (shiftMs == 0L) trimStartMs else map.toSourceMs(at).roundToLong()
    return copy(trimStartMs = from, trimEndMs = maxOf(from + 1, map.toSourceMs(at + lengthMs).roundToLong()), envelope = moved)
}

/** Unused sound before and after, in timeline time. */
internal fun SoundItem.room(): Pair<Long, Long> {
    val map = wholeMap() ?: return trimStartMs to maxOf(0L, sourceDurationMs - trimEndMs)
    return map.toTimelineMs(trimStartMs.toDouble()).toLong() to
        (map.timelineMs - map.toTimelineMs(trimEndMs.toDouble())).toLong().coerceAtLeast(0L)
}

/** The sound of a clip as a sound of its own, at the same place, just as loud and in time with the picture. */
internal fun MediaClip.takeOutSound(startMs: Long, title: String): SoundItem {
    val speeds = speedPoints
    return SoundItem(
        kind = SoundKind.ORIGINAL, path = path, title = title, sourceDurationMs = durationMs, startMs = startMs,
        trimStartMs = safeTrimStartMs, trimEndMs = safeTrimEndMs, volume = volume, fadeInMs = fadeInMs, fadeOutMs = fadeOutMs,
        speedPoints = if (speeds.all { it.second == 1f }) emptyList() else speeds.map { SpeedPoint(it.first, it.second) },
        speedFromMs = safeTrimStartMs, speedToMs = safeTrimEndMs, keepPitch = keepPitch, envelope = volumeEnvelope()
    )
}

/** The volume pins of a clip. Empty when they change nothing. */
internal fun MediaClip.volumeEnvelope(): List<VolumePoint> =
    if (keyframes.all { it.volume == 1f }) emptyList()
    else keyframes.sortedBy { it.timeOffsetMs }.map { VolumePoint(it.timeOffsetMs, it.volume.coerceIn(0f, 1f)) }
