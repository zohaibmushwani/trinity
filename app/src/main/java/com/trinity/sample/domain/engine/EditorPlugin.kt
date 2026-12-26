package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.TextOverlayItem

sealed interface MediaValidationResult {
    data object Valid : MediaValidationResult
    data class Invalid(val reason: String) : MediaValidationResult
}

interface MediaImportValidator {
    fun validateClip(clip: MediaClip): MediaValidationResult
    fun validateTimeline(clips: List<MediaClip>): MediaValidationResult
}

data class TimelineLocation(
    val clipIndex: Int,
    val localPositionMs: Long
)

interface TimelineMathEngine {
    fun totalDurationMs(clips: List<MediaClip>): Long
    fun locatePlayhead(clips: List<MediaClip>, globalPlayheadMs: Long): TimelineLocation?
    fun globalOffsetForClip(clips: List<MediaClip>, clipIndex: Int): Long
    fun splitClipAt(clips: List<MediaClip>, globalPlayheadMs: Long): List<MediaClip>?
    fun trimClip(clip: MediaClip, requestedStartMs: Long, requestedEndMs: Long): MediaClip
    fun moveClip(clips: List<MediaClip>, fromIndex: Int, toIndex: Int): List<MediaClip>
    fun duplicateClip(clips: List<MediaClip>, index: Int): List<MediaClip>
    fun activeEffectsAt(effects: List<EffectSegment>, playheadMs: Long): List<EffectSegment>
    fun activeTextOverlaysAt(overlays: List<TextOverlayItem>, playheadMs: Long): List<TextOverlayItem>
}
