package com.trinity.sample.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.FrameEdits
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.PicturePose
import com.trinity.sample.domain.engine.TimelineEditor
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// How pictures sit in the frame, and getting them in.

/** Adds picked videos and photos at the end, in the order they were picked, as one change. */
internal fun StudioViewModel.importMedia(uris: List<Uri>, onComplete: ((Boolean) -> Unit)? = null) = import(uris, onComplete) { clips ->
    edit { FrameEdits.append(it, clips) }
}

/** Puts a picked video or photo in place of a clip. */
internal fun StudioViewModel.replaceClip(id: String, uri: Uri) = import(listOf(uri), null) { clips ->
    edit { FrameEdits.replace(it, id, clips.first()) }
}

private fun StudioViewModel.import(uris: List<Uri>, onComplete: ((Boolean) -> Unit)?, use: (List<MediaClip>) -> Unit) {
    if (uris.isEmpty()) return
    _uiState.update { it.copy(isImporting = true) }
    viewModelScope.launch {
        projectReady()
        val projectId = _uiState.value.activeDraftId
        val problems = mutableListOf<Int>()
        val clips = uris.mapNotNull { uri -> MediaUtils.copyPickedMedia(getApplication(), uri) { problems += it } }
        _uiState.update { it.copy(isImporting = false) }
        if (!isOpen(projectId)) return@launch
        if (clips.isNotEmpty()) use(clips)
        val failed = uris.size - clips.size
        if (failed > 0) {
            if (uris.size == 1) say(problems.firstOrNull() ?: R.string.message_media_failed) else say(R.string.message_media_some_failed, failed, uris.size)
        } else problems.firstOrNull()?.let { say(it) }
        onComplete?.invoke(clips.isNotEmpty())
    }
}

/** While fingers move, turn or resize something on the picture. Call endGesture when they leave. */
internal fun StudioViewModel.placeOnPicture(item: ItemRef, pose: PicturePose) {
    val project = _uiState.value.project
    val clip = if (item.kind == ItemKind.CLIP) project.clips.find { it.id == item.id } else null
    if (clip == null || clip.keyframes.isEmpty()) return gesture("place:${item.id}") { FrameEdits.place(it, item, pose) }
    // A clip that moves by itself keeps this place for this moment only.
    val at = (playheadMs - (TimelineEditor.span(project, item)?.startMs ?: 0L)).coerceIn(0L, clip.effectiveDurationMs)
    addOrUpdateKeyframe(clip.id, at, pose.scale, pose.x - 0.5f, pose.y - 0.5f, pose.rotationDeg, InterpolationEngine.poseOf(clip, at).opacity)
}

internal fun StudioViewModel.resetPlace(item: ItemRef) {
    endGesture()
    placeOnPicture(item, PicturePose())
    endGesture()
}

internal fun StudioViewModel.setFraming(item: ItemRef, framing: Framing, width: Int, height: Int) =
    edit { FrameEdits.frame(it, item, framing, width, height) }

/** Colours behind a video that does not fill the canvas. */
internal fun StudioViewModel.setBackgroundColours(topHex: String, bottomHex: String?) = editCanvas {
    it.copy(backgroundColorHex = topHex, gradientEndHex = bottomHex, backgroundImagePath = null, scaleMode = CanvasScaleMode.FIT)
}

internal fun StudioViewModel.setBackgroundPhoto(uri: Uri) {
    viewModelScope.launch {
        projectReady()
        val projectId = _uiState.value.activeDraftId
        val photo = MediaUtils.copyPickedPhoto(getApplication(), uri)
        if (photo == null) say(R.string.message_media_failed)
        else if (isOpen(projectId)) editCanvas { it.copy(backgroundImagePath = photo.path, scaleMode = CanvasScaleMode.FIT) }
    }
}
