package com.trinity.sample.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.ClipLooks
import com.trinity.sample.domain.engine.Effects
import com.trinity.sample.domain.engine.EvaluatedKeyframe
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.MotionPart
import com.trinity.sample.domain.engine.Motions
import com.trinity.sample.domain.engine.OwnMoves
import com.trinity.sample.domain.engine.Reversal
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.engine.ClipReverser
import java.io.File
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// What a clip does over time and how it looks: speed, movement, effects, filters and colours.

/** True keeps voices as they are at any speed. */
internal fun StudioViewModel.setKeepPitch(clipId: String, keep: Boolean) {
    editClip(clipId) { it.copy(keepPitch = keep) }
}

// --- Filters and colours ---

internal fun StudioViewModel.lookOnlyForClip(on: Boolean) = _uiState.update { it.copy(isLookForClip = on) }

/** The clip that filters and colours change, or null for the whole video. */
private val StudioViewModel.lookClipId: String?
    get() = _uiState.value.let { state -> if (state.isLookForClip) TimelineEditor.clipAt(state.project, playheadMs)?.id else null }

/** The filter that is seen now, for its name on the picture and for swiping to the next one. */
internal fun StudioViewModel.shownFilter(state: StudioUiState): FilterPreset? {
    val id = ClipLooks.of(state.project, lookClipId).filterId
    return state.filters.find { it.id == id } ?: state.filters.firstOrNull()
}

internal fun StudioViewModel.selectFilter(filterId: String) {
    val clip = lookClipId
    if (ClipLooks.of(_uiState.value.project, clip).filterId == filterId) return
    val intensity = _uiState.value.filters.find { it.id == filterId }?.defaultIntensity ?: 1f
    edit { ClipLooks.setFilter(it, clip, filterId, intensity) }
}

internal fun StudioViewModel.setFilterIntensity(intensity: Float) {
    val clip = lookClipId
    gesture("filter:$clip") { ClipLooks.setIntensity(it, clip, intensity) }
}

internal fun StudioViewModel.adjustColours(change: (ColorAdjustments) -> ColorAdjustments) {
    val clip = lookClipId
    gesture("adjust:$clip") { ClipLooks.adjust(it, clip, change) }
}

internal fun StudioViewModel.resetColours() {
    val clip = lookClipId
    edit { p -> ClipLooks.adjust(p, clip) { ColorAdjustments() } }
}

internal fun StudioViewModel.followWholeVideo() {
    val clip = lookClipId ?: return
    edit { ClipLooks.follow(it, clip) }
}

/** Adds a .cube file to the filters and puts it on. */
internal fun StudioViewModel.addOwnFilter(uri: Uri) {
    viewModelScope.launch {
        projectReady()
        val projectId = _uiState.value.activeDraftId
        val filter = container.assetCatalogRepository.ownFilters.add(uri)
        if (filter == null) {
            say(R.string.message_filter_unreadable)
            return@launch
        }
        _uiState.update { it.copy(filters = it.filters + filter) }
        if (isOpen(projectId)) selectFilter(filter.id)
        say(R.string.message_filter_added, filter.name)
    }
}

/** Clips and projects that use it are shown without a filter from then on. */
internal fun StudioViewModel.deleteOwnFilter(filter: FilterPreset) {
    viewModelScope.launch {
        container.assetCatalogRepository.ownFilters.delete(filter)
        if (ClipLooks.of(_uiState.value.project, lookClipId).filterId == filter.id) selectFilter(FilterPreset.NONE)
        _uiState.update { state -> state.copy(filters = state.filters.filterNot { it.id == filter.id }) }
    }
}

// --- Effects ---

/** The effect that the panel is about: the selected one, or else the one on screen. */
internal fun StudioUiState.effectAt(atMs: Long): EffectSegment? = Effects.chosen(project, selection?.id, atMs)

/** Puts an effect at the playhead, or changes the one that is there or selected, and shows it once. */
internal fun StudioViewModel.chooseEffect(preset: EffectPreset) {
    val room = roomAtPlayhead(EFFECT_MS)
    val selected = _uiState.value.selection?.id
    if (edit { Effects.choose(it, playheadMs, preset, room, selected) }) _uiState.value.effectAt(playheadMs)?.let(::playEffect)
}

internal fun StudioViewModel.removeEffectHere() {
    val effect = _uiState.value.effectAt(playheadMs) ?: return
    edit { p -> p.copy(appliedEffects = p.appliedEffects.filterNot { it.id == effect.id }) }
}

internal fun StudioViewModel.setEffectStrength(id: String, strength: Float) = gesture("effect:$id") { p ->
    p.copy(appliedEffects = p.appliedEffects.map { if (it.id == id) it.copy(strength = strength.coerceIn(0f, 1f)) else it })
}

private fun StudioViewModel.playEffect(effect: EffectSegment) {
    val here = playheadMs
    // The player normally hears of a change a moment later.
    player.setProject(_uiState.value.project, _uiState.value.filters)
    player.playPart(effect.startMs, minOf(effect.endMs, effect.startMs + EFFECT_MS), here)
}

private const val EFFECT_MS = 2_200L

// --- Movement made by hand ---

/** [atMs] is measured from the start of the clip. */
internal fun StudioViewModel.setMoment(clipId: String, atMs: Long, pose: EvaluatedKeyframe) =
    gestureOnClip("pin:$clipId", clipId) { OwnMoves.set(it, atMs, pose) }

// --- Ready movements ---

/** Changes how an item comes in, goes away or moves, and shows that part once. */
internal fun StudioViewModel.chooseMotion(ref: ItemRef, part: MotionPart, change: (Motion) -> Motion) {
    if (edit { Motions.change(it, ref, change) }) playMotion(ref, part)
}

/** Call [playMotion] when the finger leaves the slider. */
internal fun StudioViewModel.setMotionLength(ref: ItemRef, part: MotionPart, ms: Long) = gesture("motion:${ref.id}") { p ->
    Motions.change(p, ref) { if (part == MotionPart.IN) it.copy(enterMs = ms) else it.copy(leaveMs = ms) }
}

internal fun StudioViewModel.playMotion(ref: ItemRef, part: MotionPart) {
    val project = _uiState.value.project
    val span = TimelineEditor.span(project, ref) ?: return
    val motion = Motions.of(project, ref) ?: return
    val (from, to) = part.playedSpan(motion, span.startMs, span.endMs)
    // The player normally hears of a change a moment later.
    player.setProject(project, _uiState.value.filters)
    player.playPart(from, to, playheadMs.coerceIn(span.startMs, maxOf(span.startMs, span.endMs - 1)))
}

// --- Backwards ---

/** Makes a clip play backwards. The first time this writes a new file; back to forwards takes no time. */
internal fun StudioViewModel.toggleReverse(clipId: String) {
    val clip = _uiState.value.clips.find { it.id == clipId } ?: return
    val original = clip.reversedFrom
    if (original != null) {
        if (!File(original).exists()) say(R.string.message_reverse_original_gone)
        else if (editClip(clipId, Reversal::back)) say(R.string.message_plays_forwards)
        return
    }
    if (clip.isFreezeFrame || reverseJob?.isActive == true) return
    player.pause()
    _uiState.update { it.copy(reverseProgress = 0f) }
    reverseJob = viewModelScope.launch {
        try {
            container.clipReverser.reverse(clip) { share ->
                // Whole percents, so that the screen is not drawn for every picture.
                val shown = (share * 100).toInt() / 100f
                _uiState.update { if (it.reverseProgress == shown) it else it.copy(reverseProgress = shown) }
            }.onSuccess { file ->
                // The clip can have been changed only by Undo while this was running.
                val isDone = editClip(clipId) { now -> if (now == clip) Reversal.turned(clip, file.path) else now }
                if (isDone) say(R.string.message_plays_backwards)
            }.onFailure { problem ->
                if (problem is ClipReverser.NoSpaceException) say(R.string.message_reverse_no_space, MediaUtils.formatFileSize(problem.neededBytes))
                else say(R.string.message_reverse_failed)
            }
        } finally {
            _uiState.update { it.copy(reverseProgress = null) }
        }
    }
}

internal fun StudioViewModel.cancelReverse() {
    reverseJob?.cancel()
}
