package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.repository.ExportResult

/**
 * Extension point contracts following Open/Closed Principle (OCP) & Dependency Inversion (DIP).
 * Human developers can register new editor tools, validators, or export strategies without
 * modifying core UI screens or ViewModel logic.
 */

enum class ToolCategory {
    TIMELINE,
    COLOR,
    AUDIO,
    OVERLAY,
    AI_FUTURE
}

interface EditorToolExtension {
    val id: String
    val label: String
    val description: String
    val category: ToolCategory
    val isAvailable: Boolean get() = true
}

data class BuiltInToolExtension(
    override val id: String,
    override val label: String,
    override val description: String,
    override val category: ToolCategory,
    override val isAvailable: Boolean = true
) : EditorToolExtension

sealed interface MediaValidationResult {
    data object Valid : MediaValidationResult
    data class Invalid(val reason: String) : MediaValidationResult
}

interface MediaImportValidator {
    fun validateClip(clip: MediaClip): MediaValidationResult
    fun validateTimeline(clips: List<MediaClip>): MediaValidationResult
}

interface ExportStrategy {
    val id: String
    val displayName: String
    val supportsVariableResolution: Boolean

    suspend fun export(
        clips: List<MediaClip>,
        profile: ExportProfile,
        onProgress: (Float, String) -> Unit
    ): Result<ExportResult>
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
