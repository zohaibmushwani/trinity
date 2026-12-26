package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.TextOverlayItem
import java.io.File
import java.util.UUID
import kotlin.math.roundToLong

/**
 * Pure Kotlin, deterministic timeline math engine handling all positive, negative, and boundary cases.
 */
class DefaultTimelineMathEngine(
    private val minSegmentDurationMs: Long = 300L
) : TimelineMathEngine {

    override fun totalDurationMs(clips: List<MediaClip>): Long {
        if (clips.isEmpty()) return 0L
        return clips.sumOf { it.effectiveDurationMs.coerceAtLeast(100L) }
    }

    override fun globalOffsetForClip(clips: List<MediaClip>, clipIndex: Int): Long {
        if (clips.isEmpty() || clipIndex <= 0) return 0L
        return clips.take(clipIndex.coerceAtMost(clips.size)).sumOf { it.effectiveDurationMs }
    }

    override fun locatePlayhead(clips: List<MediaClip>, globalPlayheadMs: Long): TimelineLocation? {
        if (clips.isEmpty()) return null
        val total = totalDurationMs(clips)
        val clamped = globalPlayheadMs.coerceIn(0L, total)
        var acc = 0L
        clips.forEachIndexed { idx, clip ->
            val clipEff = clip.effectiveDurationMs
            val clipEnd = acc + clipEff
            if (clamped < clipEnd || idx == clips.lastIndex) {
                val elapsedEffective = (clamped - acc).coerceIn(0L, clipEff)
                val sourceDelta = ClipTimeMap.of(clip).toSourceMs(elapsedEffective.toDouble()).roundToLong()
                val localMs = (clip.safeTrimStartMs + sourceDelta)
                    .coerceIn(clip.safeTrimStartMs, clip.safeTrimEndMs)
                return TimelineLocation(clipIndex = idx, localPositionMs = localMs)
            }
            acc = clipEnd
        }
        val last = clips.last()
        return TimelineLocation(clipIndex = clips.lastIndex, localPositionMs = last.safeTrimEndMs)
    }

    override fun splitClipAt(clips: List<MediaClip>, globalPlayheadMs: Long): List<MediaClip>? {
        val location = locatePlayhead(clips, globalPlayheadMs) ?: return null
        val target = clips.getOrNull(location.clipIndex) ?: return null
        val splitPoint = location.localPositionMs
        val leftSpan = splitPoint - target.safeTrimStartMs
        val rightSpan = target.safeTrimEndMs - splitPoint
        if (leftSpan < minSegmentDurationMs || rightSpan < minSegmentDurationMs) {
            return null // Too close to start or end boundary to split safely
        }
        val firstHalf = target.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${target.displayName} A",
            trimStartMs = target.safeTrimStartMs,
            trimEndMs = splitPoint
        )
        val secondHalf = target.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${target.displayName} B",
            trimStartMs = splitPoint,
            trimEndMs = target.safeTrimEndMs
        )
        return clips.toMutableList().apply {
            removeAt(location.clipIndex)
            add(location.clipIndex, firstHalf)
            add(location.clipIndex + 1, secondHalf)
        }
    }

    override fun trimClip(clip: MediaClip, requestedStartMs: Long, requestedEndMs: Long): MediaClip {
        val safeTotal = clip.durationMs.coerceAtLeast(minSegmentDurationMs)
        val clampedStart = requestedStartMs.coerceIn(0L, (safeTotal - minSegmentDurationMs).coerceAtLeast(0L))
        val clampedEnd = requestedEndMs.coerceIn(
            (clampedStart + minSegmentDurationMs).coerceAtMost(safeTotal),
            safeTotal
        )
        return clip.copy(
            durationMs = safeTotal,
            trimStartMs = clampedStart,
            trimEndMs = clampedEnd
        )
    }

    override fun moveClip(clips: List<MediaClip>, fromIndex: Int, toIndex: Int): List<MediaClip> {
        if (clips.size < 2 || fromIndex !in clips.indices || toIndex !in clips.indices || fromIndex == toIndex) {
            return clips
        }
        return clips.toMutableList().apply {
            val item = removeAt(fromIndex)
            add(toIndex, item)
        }
    }

    override fun duplicateClip(clips: List<MediaClip>, index: Int): List<MediaClip> {
        if (index !in clips.indices) return clips
        val original = clips[index]
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${original.displayName} Copy"
        )
        return clips.toMutableList().apply {
            add(index + 1, copy)
        }
    }

    override fun activeEffectsAt(effects: List<EffectSegment>, playheadMs: Long): List<EffectSegment> {
        if (effects.isEmpty()) return emptyList()
        return effects.filter { playheadMs in it.startMs..it.endMs }
    }

    override fun activeTextOverlaysAt(overlays: List<TextOverlayItem>, playheadMs: Long): List<TextOverlayItem> {
        if (overlays.isEmpty()) return emptyList()
        return overlays.filter { playheadMs in it.startMs..it.endMs }
    }
}

class DefaultMediaImportValidator : MediaImportValidator {
    override fun validateClip(clip: MediaClip): MediaValidationResult {
        if (clip.path.isBlank()) {
            return MediaValidationResult.Invalid("Clip path is empty.")
        }
        val file = File(clip.path)
        if (!file.exists()) {
            return MediaValidationResult.Invalid("Clip file no longer exists on device.")
        }
        if (file.length() <= 0L) {
            return MediaValidationResult.Invalid("Clip file is empty (0 bytes).")
        }
        if (clip.durationMs <= 0L) {
            return MediaValidationResult.Invalid("Clip duration is invalid.")
        }
        return MediaValidationResult.Valid
    }

    override fun validateTimeline(clips: List<MediaClip>): MediaValidationResult {
        if (clips.isEmpty()) {
            return MediaValidationResult.Invalid("Add at least one video clip before exporting.")
        }
        clips.forEach { clip ->
            val result = validateClip(clip)
            if (result is MediaValidationResult.Invalid) {
                return MediaValidationResult.Invalid("${clip.displayName}: ${result.reason}")
            }
        }
        return MediaValidationResult.Valid
    }
}
