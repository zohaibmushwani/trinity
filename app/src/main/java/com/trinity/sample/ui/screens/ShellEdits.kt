package com.trinity.sample.ui.screens

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.data.repository.SampleScenes
import com.trinity.sample.domain.engine.RecycleBin
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.ui.viewmodel.StudioViewModel
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun StudioViewModel.muteClips(muted: Boolean) {
    edit { TimelineEditor.muteClips(it, muted) }
}

/** Three painted pictures, for someone who has no video at hand. */
internal fun StudioViewModel.addSamples() {
    // The button stays for a moment, and a second tap must not add them again.
    if (uiState.value.isImporting || uiState.value.clips.isNotEmpty()) return
    val projectId = uiState.value.activeDraftId
    _uiState.update { it.copy(isImporting = true) }
    val app = getApplication<Application>()
    viewModelScope.launch {
        val name = app.getString(R.string.picture_name)
        val clips = withContext(Dispatchers.IO) { SampleScenes.write(MediaUtils.mediaDir(app)).mapNotNull { MediaUtils.photoClip(it.path, name) } }
        _uiState.update { it.copy(isImporting = false) }
        if (!isOpen(projectId)) return@launch
        edit { it.copy(clips = it.clips + clips.mapIndexed { i, clip -> if (i < clips.lastIndex) clip.copy(transitionAfter = TransitionPreset.DISSOLVE) else clip }) }
    }
}

internal fun StudioViewModel.renameDraft(draft: ProjectDraft, name: String) {
    val title = name.trim()
    if (title.isEmpty() || title == draft.title) return
    if (draft.id == uiState.value.activeDraftId) {
        // It may still be open, and would be saved again under its old name.
        renameProject(title)
        saveNow()
    } else viewModelScope.launch { container.draftRepository.saveDraft(draft.copy(title = title)).onSuccess { refreshLibrary() } }
}

internal fun StudioViewModel.copyDraft(card: ProjectDraft) {
    // The open project can be newer than its card.
    val draft = if (isOpen(card.id)) uiState.value.let { card.copy(title = it.projectTitle, snapshot = it.project) } else card
    val title = getApplication<Application>().getString(R.string.copy_of, draft.title)
    viewModelScope.launch {
        container.draftRepository.saveDraft(draft.copy(id = UUID.randomUUID().toString(), title = title)).onSuccess { refreshLibrary() }
    }
}

/** Takes a project away. Until the bin forgets it, Undo brings it back as it was. */
internal fun StudioViewModel.discardDraft(id: String) {
    val draft = uiState.value.drafts.find { it.id == id } ?: return
    // An open project would be saved again by itself.
    if (id == uiState.value.activeDraftId) startNewProject()
    bin.put(RecycleBin.Item(id, draft.title))
}

internal fun StudioViewModel.discardVideo(path: String, name: String) = bin.put(RecycleBin.Item(path, name, isVideo = true))
