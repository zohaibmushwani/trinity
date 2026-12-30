package com.trinity.sample.ui.viewmodel

import android.app.Application
import com.trinity.sample.R
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.camera.LiveLooks
import com.trinity.sample.camera.Recorded
import com.trinity.sample.camera.RecordingEnd
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.SongGoesOn
import com.trinity.sample.domain.engine.TimelineEditor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What is chosen on the camera. It lasts as long as the app and never changes the project. */
internal val StudioViewModel.liveLook: MutableStateFlow<LiveLook> get() = container.liveLook

internal fun StudioViewModel.changeLiveLook(change: (LiveLook) -> LiveLook) = liveLook.update(change)

/** Whether the next clip is recorded with the microphone. [hasSong] is for a clip with a song. */
internal fun StudioUiState.wantsMic(hasSong: Boolean): Boolean = if (hasSong) isMicOnWithSong else !isMuted

/** The person wants to be heard, but the phone does not let them yet. With a song the microphone is meant to be off at first. */
internal fun StudioUiState.needsMicAnswer(hasSong: Boolean, mayUseMic: Boolean): Boolean = !mayUseMic && (wantsMic(hasSong) || !hasSong)

/** The microphone button. True if the phone has to be asked for the microphone now. */
internal fun StudioViewModel.tapMic(hasSong: Boolean, mayUseMic: Boolean): Boolean {
    if (_uiState.value.needsMicAnswer(hasSong, mayUseMic)) return true
    if (hasSong) toggleMicWithSong() else toggleMute()
    return _uiState.value.needsMicAnswer(hasSong, mayUseMic)
}

internal fun StudioViewModel.toggleMicWithSong() {
    val isOn = !_uiState.value.isMicOnWithSong
    _uiState.update { it.copy(isMicOnWithSong = isOn) }
    if (isOn && !voice.hasHeadphones()) say(R.string.camera_song_silent)
}

/** Takes the music away. The clips stay as they are. */
internal fun StudioViewModel.removeSongs() {
    if (edit { p -> p.copy(sounds = p.sounds.filterNot { it.kind == SoundKind.MUSIC }) }) say(R.string.camera_song_removed)
}

/** The open project as it is now, for [addRecording]. */
internal fun StudioViewModel.openDraft(): ProjectDraft =
    _uiState.value.run { ProjectDraft(id = activeDraftId, title = projectTitle, snapshot = project) }

/**
 * Puts a new recording at the end of the project it was made for, also when another one was opened or the app was left in the
 * meantime. [madeFor] is that project as it was when the recording began.
 */
internal fun StudioViewModel.addRecording(recorded: Recorded, madeFor: ProjectDraft) {
    val file = recorded.file
    when (recorded.end) {
        RecordingEnd.TOO_SHORT -> say(R.string.camera_too_short)
        RecordingEnd.STORAGE_FULL -> say(R.string.camera_storage_full)
        else -> if (file == null) say(R.string.message_recording_failed)
    }
    if (file == null) return
    _uiState.update { it.copy(recordingsOnTheWay = it.recordingsOnTheWay + 1) }
    // Outlives this screen, so that closing the app does not lose what was recorded.
    container.scope.launch {
        try {
            add(recorded, file, madeFor)
        } finally {
            _uiState.update { it.copy(recordingsOnTheWay = it.recordingsOnTheWay - 1) }
        }
    }
}

private suspend fun StudioViewModel.add(recorded: Recorded, file: File, madeFor: ProjectDraft) {
    val before = if (isOpen(madeFor.id)) _uiState.value.clips else madeFor.snapshot.clips
    val name = getApplication<Application>().getString(R.string.clip_name, before.size + 1)
    val whole = withContext(Dispatchers.IO) { MediaUtils.inspectVideoFile(file.path, name, isFromCamera = true, speed = recorded.speed) }
    val song = recorded.song
    val clip = if (whole == null || song == null) whole else {
        val placed = song.place(whole, withContext(Dispatchers.IO) { MediaUtils.pictureTimes(file, FIRST_PICTURES) }, recorded.longestMs)
        if (placed == null) {
            // It was stopped before the song was heard.
            say(R.string.camera_too_short)
            withContext(Dispatchers.IO) { file.delete() }
            return
        }
        placed
    }
    if (clip == null) {
        if (recorded.end != RecordingEnd.STORAGE_FULL) say(R.string.message_recording_failed)
        return
    }
    if (recorded.end == RecordingEnd.CUT_SHORT) say(R.string.camera_cut_short)
    // Its look is in the picture already, so the colours of the project stay off it.
    fun grow(p: EditorSnapshot): EditorSnapshot {
        val longer = p.copy(clips = p.clips + clip.copy(look = LiveLooks.forClip(p)), selectedClipIndex = p.clips.size)
        return if (song == null) longer else SongGoesOn.until(longer, p.totalDurationMs, longer.totalDurationMs)
    }
    if (isOpen(madeFor.id)) {
        edit(::grow)
        // The app may be on its way out, and the usual saving waits a moment.
        saveNow()
    } else {
        val newest = _uiState.value.drafts.find { it.id == madeFor.id } ?: madeFor
        keep(newest.copy(snapshot = grow(newest.snapshot), updatedAtMs = System.currentTimeMillis()))
    }
}

/** Takes the last clip away. Returns the project without it, for as long as that can be undone, or null if there was none. */
internal fun StudioViewModel.removeLastClip(): EditorSnapshot? {
    val last = _uiState.value.clips.lastOrNull() ?: return null
    return if (edit { TimelineEditor.delete(it, ItemRef(ItemKind.CLIP, last.id)) }) _uiState.value.project else null
}

/** Enough to tell which picture of the camera was the first in the file. */
private const val FIRST_PICTURES = 90
