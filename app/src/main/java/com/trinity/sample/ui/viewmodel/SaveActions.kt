package com.trinity.sample.ui.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.Cover
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.Platform
import com.trinity.sample.data.model.VideoCodec
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.SaveOutput
import com.trinity.sample.engine.SavePart
import com.trinity.sample.engine.SaveRequest
import com.trinity.sample.engine.SaveState
import com.trinity.sample.ui.components.labelRes
import kotlin.math.abs
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the user chose on the save screen, besides the quality. */
data class SaveChoice(
    /** In the order they were tapped. Never empty. */
    val places: List<Platform> = listOf(Platform.GALLERY),
    /** Several places in one go, which is Premium. */
    val isSeveral: Boolean = false,
    /** Null saves the whole video. */
    val part: SavePart? = null
) {
    val place: Platform get() = places.first()
}

/** 4K and HEVC are Premium. Without it the best free quality takes their place, so a project can always be saved. */
fun ExportProfile.allowed(isPremium: Boolean): ExportProfile = when {
    isPremium -> this
    resolution == VideoResolutionPreset.UHD_2160P -> copy(
        resolution = VideoResolutionPreset.FHD_1080P, videoCodec = VideoCodec.H264,
        videoBitRateKbps = Platform.suitableKbps(VideoResolutionPreset.FHD_1080P, frameRate)
    )
    else -> copy(videoCodec = VideoCodec.H264)
}

/**
 * Which files to make. For one place the video stays as it is. For several, each gets the shape that
 * fills its screen and its own settings, and places that want the same file share one.
 */
fun planOutputs(
    project: EditorSnapshot, title: String, profile: ExportProfile, choice: SaveChoice, isPremium: Boolean, nameOf: (Platform) -> String
): List<SaveOutput> {
    if (!choice.isSeveral || !isPremium || choice.places.size == 1) {
        return listOf(SaveOutput(listOf(choice.place), project, title, profile.allowed(isPremium)))
    }
    return choice.places.groupBy { place -> projectFor(place, project) to if (place == Platform.GALLERY) profile else place.settings(profile) }
        .map { (what, places) -> SaveOutput(places, what.first, "$title - ${places.joinToString(", ", transform = nameOf)}", what.second) }
}

private fun projectFor(place: Platform, project: EditorSnapshot): EditorSnapshot {
    val shape = place.shape ?: return project
    if (abs(ExportPlan.aspect(project) / (shape.ratio ?: return project) - 1f) < 0.02f) return project
    return project.copy(aspectRatio = shape, canvasConfig = project.canvasConfig.copy(aspectRatio = shape))
}

internal fun StudioViewModel.watchSaving() {
    viewModelScope.launch {
        container.saveCenter.state.collect { save ->
            val isNew = save is SaveState.Done && _uiState.value.save !is SaveState.Done
            _uiState.update { it.copy(save = save) }
            if (isNew) refreshLibrary()
        }
    }
    viewModelScope.launch { prefsRepo.premiumFlow.collect { on -> _uiState.update { it.copy(isPremium = on) } } }
    viewModelScope.launch {
        prefsRepo.placeFlow.collect { place ->
            _uiState.update { if (it.saveChoice.isSeveral) it else it.copy(saveChoice = it.saveChoice.copy(places = listOf(place))) }
        }
    }
}

/** Called when the user taps Save in the editor. A result that was already seen makes room for the next save. */
internal fun StudioViewModel.openSaving() {
    container.saveCenter.dismiss()
    _uiState.update { it.copy(saveChoice = it.saveChoice.copy(part = it.saveChoice.part?.within(it.totalDurationMs))) }
}

internal fun StudioViewModel.startSaving() {
    val state = _uiState.value
    if (state.clips.isEmpty()) return
    player.pause()
    saveNow()
    val app = getApplication<Application>()
    val outputs = planOutputs(state.project, state.projectTitle, state.exportProfile, state.saveChoice, state.isPremium) { app.getString(it.labelRes) }
    val request = SaveRequest(state.activeDraftId, state.projectTitle, state.filters, outputs, state.saveChoice.part?.within(state.totalDurationMs))
    if (!container.saveCenter.start(request)) say(R.string.save_one_at_a_time)
}

internal fun StudioViewModel.stopSaving() = container.saveCenter.stop()
internal fun StudioViewModel.dismissSaving() = container.saveCenter.dismiss()

internal fun StudioViewModel.choosePlace(place: Platform) {
    val choice = _uiState.value.saveChoice
    if (choice.isSeveral) {
        val places = if (place in choice.places) choice.places - place else choice.places + place
        if (places.isNotEmpty()) _uiState.update { it.copy(saveChoice = choice.copy(places = places)) }
        return
    }
    _uiState.update { it.copy(saveChoice = choice.copy(places = listOf(place))) }
    if (place != Platform.GALLERY) updateExportProfile(place::settings)
    viewModelScope.launch { prefsRepo.setPlace(place) }
}

internal fun StudioViewModel.setSeveralPlaces(on: Boolean) = _uiState.update {
    it.copy(saveChoice = it.saveChoice.copy(isSeveral = on, places = if (on) it.saveChoice.places else it.saveChoice.places.take(1)))
}

internal fun StudioViewModel.setSavePart(part: SavePart?) = _uiState.update {
    it.copy(saveChoice = it.saveChoice.copy(part = part?.within(it.totalDurationMs)))
}

internal fun StudioViewModel.setPremium(on: Boolean) {
    viewModelScope.launch {
        prefsRepo.setPremium(on)
        if (!on) {
            setSeveralPlaces(false)
            updateExportProfile { it.allowed(false) }
        }
    }
}

internal fun StudioViewModel.setCover(cover: Cover?) {
    edit { it.copy(cover = cover) }
}

/** Fills the screen of [place]. One Undo in the editor takes it back. */
internal fun StudioViewModel.useShapeOf(place: Platform) = setAspectRatio(place.shape ?: AspectRatioPreset.PORTRAIT_9_16)

internal suspend fun StudioViewModel.mayAskForNotifications(): Boolean = prefsRepo.mayAskForNotifications()

/** The cover the user made, for a project card. */
internal suspend fun StudioViewModel.coverPicture(project: EditorSnapshot) = container.coverPictures.of(project, _uiState.value.filters)

