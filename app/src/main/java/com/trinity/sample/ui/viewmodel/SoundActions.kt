package com.trinity.sample.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.BundledSounds
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.data.repository.SoundSource
import com.trinity.sample.domain.engine.Balance
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.SoundBalance
import com.trinity.sample.domain.engine.SoundPlace
import com.trinity.sample.domain.engine.SoundPlacing
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.takeOutSound
import com.trinity.sample.domain.engine.withGroup
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.engine.groupVolume
import com.trinity.sample.engine.isGroupMuted
import kotlin.math.abs
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// --- Adding sounds ---

/** Copies a chosen sound into the app if it is not there yet, and puts it on the timeline. Returns false if it did not get there. */
internal suspend fun StudioViewModel.addSound(
    source: SoundSource, title: String, durationMs: Long, partMs: LongRange, place: SoundPlace, kind: SoundKind
): Boolean {
    val projectId = _uiState.value.activeDraftId
    val app = getApplication<Application>()
    var length = durationMs
    val path = when (source) {
        is SoundSource.Stored -> source.path
        is SoundSource.Bundled -> BundledSounds.file(app, source.id)
        is SoundSource.OnPhone -> MediaUtils.copyPickedAudio(app, source.uri)?.let {
            length = it.durationMs
            it.path
        }
    }
    if (path == null) {
        say(R.string.message_sound_import_failed)
        return false
    }
    if (!isOpen(projectId)) return false
    val sound = SoundItem(
        kind = kind, path = path, title = title, sourceDurationMs = length, trimStartMs = partMs.first, trimEndMs = minOf(partMs.last, length)
    )
    val isForCamera = isSongForCamera && kind == SoundKind.MUSIC
    // The video is still going to grow, so the song is not cut off where it ends now.
    val items = if (isForCamera) SoundPlacing.items(sound, SoundPlace.FROM_START, 0L, 0L)
    else SoundPlacing.items(sound, place, _uiState.value.totalDurationMs, playheadMs)
    if (items.isEmpty()) return false
    edit { p -> p.copy(sounds = p.sounds.filterNot { isForCamera && it.kind == SoundKind.MUSIC } + items) }
    select(ItemRef(ItemKind.SOUND, items.first().id))
    say(R.string.message_sound_added, title)
    return true
}

/** The sound of a video from the gallery, without its pictures. */
internal fun StudioViewModel.addSoundOfVideo(uri: Uri) {
    _uiState.update { it.copy(isImporting = true) }
    viewModelScope.launch {
        projectReady()
        val projectId = _uiState.value.activeDraftId
        val track = MediaUtils.copySoundOfVideo(getApplication(), uri, getApplication<Application>().getString(R.string.sound_of_video))
        _uiState.update { it.copy(isImporting = false) }
        if (track == null) say(R.string.message_video_without_sound)
        else if (isOpen(projectId)) addSound(SoundSource.Stored(track.path), track.title, track.durationMs, 0L..track.durationMs, SoundPlace.AT_LINE, SoundKind.ORIGINAL)
    }
}

/** Makes the sound of a clip a sound of its own, at the same place, and turns the sound of the clip off. */
internal fun StudioViewModel.takeSoundOut(clipId: String) {
    viewModelScope.launch {
        val clip = _uiState.value.clips.find { it.id == clipId } ?: return@launch
        if (clip.isFreezeFrame || soundLevels(clip.path).isEmpty()) return@launch say(R.string.message_no_sound)
        var taken: SoundItem? = null
        edit { p ->
            val index = p.clips.indexOfFirst { it.id == clipId }
            val start = TimelineEditor.span(p, ItemRef(ItemKind.CLIP, clipId))?.startMs
            if (index < 0 || start == null) return@edit p
            val sound = p.clips[index].takeOutSound(start, getApplication<Application>().getString(R.string.taken_sound_name, index + 1))
            taken = sound
            p.copy(sounds = p.sounds + sound, clips = p.clips.map { if (it.id == clipId) it.copy(isMuted = true) else it })
        }
        taken?.let {
            select(ItemRef(ItemKind.SOUND, it.id))
            say(R.string.message_sound_taken)
        }
    }
}

/** Keeps a finished voice recording. Saved at once, because the app may be on its way to the background. */
internal fun StudioViewModel.addVoice(voice: SoundItem) {
    val number = _uiState.value.project.sounds.count { it.kind == SoundKind.VOICE } + 1
    val named = voice.copy(title = getApplication<Application>().getString(R.string.voice_name, number))
    edit { it.copy(sounds = it.sounds + named) }
    select(ItemRef(ItemKind.SOUND, named.id))
    saveNow()
    say(R.string.message_voice_added)
}

// --- The mixer ---

internal fun StudioViewModel.setGroupVolume(group: MixGroup, volume: Float) = gesture("mix:$group") { it.withGroup(group, volume, false) }

internal fun StudioViewModel.toggleGroup(group: MixGroup) {
    edit { it.withGroup(group, it.groupVolume(group), !it.isGroupMuted(group)) }
}

internal fun StudioViewModel.setBalance(balance: Balance, measured: Map<MixGroup, Float>) {
    edit { SoundBalance.apply(it, balance, measured) }
}

internal fun StudioViewModel.setDuckMusic(on: Boolean) {
    edit { it.copy(duckMusic = on) }
}

internal fun StudioViewModel.setDuckLevel(level: Float) = gesture("duck") { it.copy(duckLevel = level.coerceIn(0f, 1f)) }

internal fun StudioViewModel.toggleSoundMuted(id: String) = edit { p ->
    // A sound that was turned down to nothing comes back at its usual loudness.
    p.copy(sounds = p.sounds.map {
        if (it.id != id) it else if (it.volume == 0f) it.copy(volume = 1f, isMuted = false) else it.copy(isMuted = !it.isMuted)
    })
}

// --- Beats ---

internal fun StudioViewModel.toggleBeatMarker() {
    val at = playheadMs
    edit { p ->
        val near = p.beatMarkersMs.firstOrNull { abs(it - at) < 180L }
        p.copy(beatMarkersMs = if (near != null) p.beatMarkersMs - near else (p.beatMarkersMs + at).sorted())
    }
}

internal fun StudioViewModel.findBeats() {
    viewModelScope.launch {
        val projectId = _uiState.value.activeDraftId
        val songs = _uiState.value.project.sounds.filter { it.kind == SoundKind.MUSIC }
        if (songs.isEmpty()) return@launch say(R.string.message_beats_need_music)
        val end = _uiState.value.totalDurationMs
        // A song that is repeated is only listened to once.
        val found = HashMap<String, List<Long>>()
        val beats = songs.flatMap { song ->
            SoundPlacing.heardAt(song, found.getOrPut(song.path) { container.pcmCache.beats(song.path) })
        }.filter { it <= end }.distinct().sorted()
        if (!isOpen(projectId)) return@launch
        if (beats.isEmpty()) return@launch say(R.string.message_beats_none)
        edit { it.copy(beatMarkersMs = beats) }
        say(R.string.message_beats_found, beats.size)
    }
}

internal fun StudioViewModel.clearBeatMarkers() {
    edit { it.copy(beatMarkersMs = emptyList()) }
}

internal fun StudioViewModel.cutOnBeats() {
    val before = _uiState.value.project
    edit(SoundPlacing::cutOnBeats)
    val moved = movedCuts(before, _uiState.value.project)
    if (moved == 0) say(R.string.message_beats_cut_none) else say(R.string.message_beats_cut, moved)
}

private fun movedCuts(before: EditorSnapshot, after: EditorSnapshot): Int =
    before.clips.zip(after.clips).count { (a, b) -> a.effectiveDurationMs != b.effectiveDurationMs }
