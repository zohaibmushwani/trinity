package com.trinity.sample.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.TrinityApp
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.CountdownOption
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.ExportUiState
import com.trinity.sample.data.model.ExportedVideoItem
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.FlashOption
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.RecordSpeed
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.repository.FreezeFrameHelper
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.data.repository.VoiceoverRecorder
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.EditHistory
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.engine.ProjectPlayer
import com.trinity.sample.engine.Waveform
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class StudioUiState(
    val activeDraftId: String = UUID.randomUUID().toString(),
    val projectTitle: String = "",
    val project: EditorSnapshot = newProject(),
    /** The item the user tapped on the timeline or the picture. */
    val selection: ItemRef? = null,
    val filters: List<FilterPreset> = emptyList(),
    val effects: List<EffectPreset> = emptyList(),
    val isRecordingVoiceover: Boolean = false,
    val musicLibrary: List<MusicTrack> = emptyList(),
    val recordSpeed: RecordSpeed = RecordSpeed.NORMAL,
    val countdownOption: CountdownOption = CountdownOption.OFF,
    val showGridGuide: Boolean = false,
    val isMuted: Boolean = false,
    val useFrontCamera: Boolean = false,
    val flashOption: FlashOption = FlashOption.OFF,
    val zoomFraction: Float = 0f,
    val exposureFraction: Float = 0.5f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val drafts: List<ProjectDraft> = emptyList(),
    val recentExports: List<ExportedVideoItem> = emptyList(),
    val exportProfile: ExportProfile = ExportProfile(),
    val exportState: ExportUiState = ExportUiState.Idle,
    val isImporting: Boolean = false,
    val statusToast: String? = null
) {
    val clips: List<MediaClip> get() = project.clips
    val canvasConfig: CanvasConfig get() = project.canvasConfig
    val adjustments: ColorAdjustments get() = project.adjustments
    val appliedEffects: List<EffectSegment> get() = project.appliedEffects
    val selectedFilterId: String get() = project.selectedFilterId
    val filterIntensity: Float get() = project.filterIntensity
    val totalDurationMs: Long get() = project.totalDurationMs
    val selectedFilter: FilterPreset? get() = filters.find { it.id == selectedFilterId } ?: filters.firstOrNull()

    /** The library track of the first song in the project. */
    val selectedMusic: MusicTrack?
        get() = project.sounds.firstOrNull { it.kind == SoundKind.MUSIC }
            ?.let { sound -> musicLibrary.find { it.path == sound.path } }

    companion object {
        fun newProject(aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) = EditorSnapshot(
            aspectRatio = aspectRatio,
            canvasConfig = CanvasConfig(aspectRatio = aspectRatio),
            formatVersion = EditorSnapshot.CURRENT_FORMAT
        )
    }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as TrinityApp).container
    private val catalogRepo = container.assetCatalogRepository
    private val prefsRepo = container.preferencesRepository
    private val draftRepo = container.draftRepository
    private val voiceoverRecorder = VoiceoverRecorder(application)

    private val history = EditHistory<EditorSnapshot>()
    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val player = ProjectPlayer(application, container.pcmCache)
    private val playheadMs: Long get() = player.positionMs.value

    private var exportJob: Job? = null
    private var dragBase: EditorSnapshot? = null

    private data class Saved(val id: String, val title: String, val project: EditorSnapshot)

    private val saveLock = Mutex()
    private var lastSaved: Saved? = null

    init {
        // A recording ends with the video, or when the video is paused. Not immediate, so that a
        // jump, which pauses and plays again at once, does not count.
        viewModelScope.launch(Dispatchers.Main) {
            player.isPlaying.collect { if (!it && voiceoverRecorder.isRecording) stopVoiceoverRecording() }
        }
        viewModelScope.launch {
            val filters = catalogRepo.loadFilters()
            val effects = catalogRepo.loadEffects()
            val bundledMusic = catalogRepo.ensureBundledMusicTrack()
            _uiState.update { it.copy(filters = filters, effects = effects, musicLibrary = it.musicLibrary + bundledMusic) }
        }
        viewModelScope.launch {
            prefsRepo.exportProfileFlow.collect { profile -> _uiState.update { it.copy(exportProfile = profile) } }
        }
        viewModelScope.launch {
            _uiState.map { it.project to it.filters }.distinctUntilChanged()
                .collect { (project, filters) -> player.setProject(project, filters) }
        }
        viewModelScope.launch { autosave() }
        viewModelScope.launch { MediaUtils.deleteUnusedMedia(application) }
        refreshLibrary()
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            val drafts = draftRepo.listDrafts()
            val exports = draftRepo.listExports()
            _uiState.update { it.copy(drafts = drafts, recentExports = exports) }
        }
    }

    fun clearToast() = _uiState.update { it.copy(statusToast = null) }
    fun showToast(message: String) = _uiState.update { it.copy(statusToast = message) }
    private fun say(@StringRes text: Int, vararg values: Any) = showToast(getApplication<Application>().getString(text, *values))

    // --- Changing the project. Every change goes through one of these, so it can be undone. ---

    /** One change, one undo step. Returns false if nothing changed. */
    private fun edit(change: (EditorSnapshot) -> EditorSnapshot): Boolean {
        endGesture()
        val before = _uiState.value.project
        val after = change(before)
        if (after == before) return false
        history.record(before)
        setProject(after)
        return true
    }

    /** Many small changes while a finger is down. They become one undo step per [key]. */
    private fun gesture(key: String, change: (EditorSnapshot) -> EditorSnapshot) {
        val before = _uiState.value.project
        val after = change(before)
        if (after == before) return
        history.recordGesture(key, before)
        setProject(after)
    }

    /** Call when the finger leaves a slider or a dragged item. */
    fun endGesture() = history.endGesture()

    /** During a timeline drag every step is worked out from the project as it was at the start. */
    fun startDrag() {
        endGesture()
        dragBase = _uiState.value.project
    }

    fun drag(change: (EditorSnapshot) -> EditorSnapshot) {
        val base = dragBase ?: return
        setProject(change(base))
    }

    fun endDrag() {
        val base = dragBase ?: return
        dragBase = null
        if (_uiState.value.project != base) {
            history.record(base)
            showHistory()
        }
    }

    private fun setProject(project: EditorSnapshot) {
        _uiState.update { state ->
            val selection = state.selection?.takeIf { TimelineEditor.span(project, it) != null }
            state.copy(project = project, selection = selection, canUndo = history.canUndo, canRedo = history.canRedo)
        }
    }

    private fun showHistory() = _uiState.update { it.copy(canUndo = history.canUndo, canRedo = history.canRedo) }

    fun undo() {
        if (dragBase != null) return
        history.undo(_uiState.value.project)?.let(::setProject)
    }

    fun redo() {
        if (dragBase != null) return
        history.redo(_uiState.value.project)?.let(::setProject)
    }

    // --- Timeline ---

    fun select(item: ItemRef?) = _uiState.update { state ->
        val index = if (item?.kind == ItemKind.CLIP) state.clips.indexOfFirst { it.id == item.id } else -1
        val project = if (index >= 0) state.project.copy(selectedClipIndex = index) else state.project
        state.copy(selection = item, project = project)
    }

    /** Splits the selected item, or the clip under the playhead. */
    fun split() {
        val at = playheadMs
        val project = _uiState.value.project
        val item = _uiState.value.selection ?: clipAt(project, at) ?: return
        if (!edit { TimelineEditor.split(it, item, at) }) say(R.string.message_split_too_close)
    }

    fun duplicate(item: ItemRef) {
        edit { TimelineEditor.duplicate(it, item) }
    }

    fun delete(item: ItemRef) {
        if (edit { TimelineEditor.delete(it, item) }) say(R.string.message_deleted)
    }

    /** Moves a clip one or more places. Dragging on the timeline does the same. */
    fun moveClip(id: String, by: Int) {
        edit { p -> TimelineEditor.reorder(p, id, p.clips.indexOfFirst { it.id == id } + by) }
    }

    private fun clipAt(project: EditorSnapshot, atMs: Long): ItemRef? = TimelineEditor.clipAt(project, atMs)?.let { ItemRef(ItemKind.CLIP, it.id) }

    /** Start and end for a new item at the playhead, inside the video. */
    private fun roomAtPlayhead(lengthMs: Long): Pair<Long, Long> {
        val end = _uiState.value.totalDurationMs.coerceAtLeast(3000L)
        // Near the end it starts earlier, so that it is long enough to see and to grab.
        val start = playheadMs.coerceIn(0L, (end - minOf(lengthMs, 2000L)).coerceAtLeast(0L))
        return start to (start + lengthMs).coerceAtMost(end)
    }

    // --- Camera Controls ---
    fun toggleCameraFacing() = _uiState.update { it.copy(useFrontCamera = !it.useFrontCamera, flashOption = FlashOption.OFF) }
    fun toggleGridGuide() = _uiState.update { it.copy(showGridGuide = !it.showGridGuide) }
    fun toggleMute() = _uiState.update { it.copy(isMuted = !it.isMuted) }
    fun setRecordSpeed(speed: RecordSpeed) = _uiState.update { it.copy(recordSpeed = speed) }
    fun setZoomFraction(fraction: Float) = _uiState.update { it.copy(zoomFraction = fraction.coerceIn(0f, 1f)) }
    fun setExposureFraction(fraction: Float) = _uiState.update { it.copy(exposureFraction = fraction.coerceIn(0f, 1f)) }

    fun cycleFlash() = _uiState.update { state ->
        state.copy(flashOption = if (state.flashOption == FlashOption.OFF) FlashOption.ON else FlashOption.OFF)
    }

    fun cycleCountdown() = _uiState.update { state ->
        val entries = CountdownOption.entries
        val next = entries[(state.countdownOption.ordinal + 1) % entries.size]
        state.copy(countdownOption = next)
    }

    // --- Clips ---

    fun addRecordedClip(path: String) {
        viewModelScope.launch {
            val speed = _uiState.value.recordSpeed.multiplier
            val name = getApplication<Application>().getString(R.string.clip_name, _uiState.value.clips.size + 1)
            val clip = MediaUtils.inspectVideoFile(path, name, isFromCamera = true, speed = speed)
            if (clip == null) say(R.string.message_clip_unreadable) else addClip(clip)
        }
    }

    private fun addClip(clip: MediaClip) = edit { it.copy(clips = it.clips + clip, selectedClipIndex = it.clips.size) }

    /** Adds a video at the end, or in place of the clip with [replaceId]. */
    fun importVideoUri(uri: Uri, replaceId: String? = null, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val clip = MediaUtils.copyPickedVideo(getApplication(), uri)
            _uiState.update { it.copy(isImporting = false) }
            when {
                clip == null -> say(R.string.message_video_import_failed)
                replaceId != null -> edit { p -> p.copy(clips = p.clips.map {
                    if (it.id == replaceId) clip.copy(transitionAfter = it.transitionAfter, transitionMs = it.transitionMs) else it
                }) }
                else -> addClip(clip)
            }
            onComplete?.invoke(clip != null)
        }
    }

    fun deleteLastRecordedClip() {
        _uiState.value.clips.lastOrNull()?.let { delete(ItemRef(ItemKind.CLIP, it.id)) }
    }

    fun insertFreezeFrame() {
        val project = _uiState.value.project
        val at = playheadMs
        val ref = clipAt(project, at) ?: return
        val start = TimelineEditor.span(project, ref)?.startMs ?: return
        val clip = project.clips.first { it.id == ref.id }
        val sourceMs = clip.safeTrimStartMs + ClipTimeMap.of(clip).toSourceMs((at - start).toDouble()).roundToLong()
        viewModelScope.launch {
            val still = FreezeFrameHelper.createFreezeFrameClip(getApplication(), clip, sourceMs, 2000L)
            if (still == null) {
                say(R.string.message_freeze_failed)
                return@launch
            }
            edit { p ->
                // The still goes exactly where the picture stopped, so the clip is cut there.
                val cut = TimelineEditor.split(p, ref, at)
                val index = cut.clips.indexOfFirst { it.id == ref.id }
                val isAtStart = cut === p && at - start < TimelineEditor.MIN_ITEM_MS
                cut.copy(clips = cut.clips.toMutableList().apply { add(if (isAtStart) index else index + 1, still) })
            }
            select(ItemRef(ItemKind.CLIP, still.id))
        }
    }

    private fun editClip(id: String, change: (MediaClip) -> MediaClip): Boolean =
        edit { p -> p.copy(clips = p.clips.map { if (it.id == id) change(it) else it }) }

    private fun gestureOnClip(key: String, id: String, change: (MediaClip) -> MediaClip) =
        gesture(key) { p -> p.copy(clips = p.clips.map { if (it.id == id) change(it) else it }) }

    fun setClipSpeed(id: String, speed: Float) = gestureOnClip("speed:$id", id) {
        it.copy(speed = speed.coerceIn(0.25f, 4.0f), speedCurve = SpeedCurvePreset.NONE, curveFrom = 0f, curveTo = 1f)
    }

    fun setClipSpeedCurve(id: String, curve: SpeedCurvePreset) {
        editClip(id) { it.copy(speedCurve = curve, curveFrom = 0f, curveTo = 1f) }
    }

    // --- Transitions. Each belongs to the clip before it. ---

    fun setTransition(clipId: String, transition: TransitionPreset) {
        editClip(clipId) { it.copy(transitionAfter = transition) }
        playTransition(clipId)
    }

    fun setTransitionLength(clipId: String, ms: Long) = gestureOnClip("transition:$clipId", clipId) { it.copy(transitionMs = ms) }

    fun useTransitionEverywhere(clipId: String) {
        val from = _uiState.value.clips.find { it.id == clipId } ?: return
        edit { p -> p.copy(clips = p.clips.map { it.copy(transitionAfter = from.transitionAfter, transitionMs = from.transitionMs) }) }
        say(R.string.message_transition_everywhere)
    }

    /** Shows the transition once, with a little of the video on both sides. */
    fun playTransition(clipId: String) {
        val project = _uiState.value.project
        val join = Joins.of(project.clips).find { it.clipId == clipId } ?: return
        // The player normally hears of a change a moment later.
        player.setProject(project, _uiState.value.filters)
        if (join.halfMs == 0L) {
            player.pause()
            player.seekTo(join.atMs)
        } else player.playPart((join.atMs - join.halfMs - 500).coerceAtLeast(0), join.atMs + join.halfMs + 400, join.atMs)
    }

    /** The user's own curve. The points cover what this clip shows, also when it is part of a split one. */
    fun setClipCurvePoints(id: String, points: List<SpeedPoint>) = gestureOnClip("curve:$id", id) {
        it.copy(speedCurve = SpeedCurvePreset.CUSTOM, curvePoints = points, curveFrom = 0f, curveTo = 1f)
    }

    fun setClipVolume(id: String, volume: Float) = gestureOnClip("volume:$id", id) {
        it.copy(volume = volume.coerceIn(0f, 2f), isMuted = false)
    }

    fun setClipFades(id: String, fadeInMs: Long, fadeOutMs: Long) = gestureOnClip("fade:$id", id) {
        it.copy(fadeInMs = fadeInMs.coerceAtLeast(0L), fadeOutMs = fadeOutMs.coerceAtLeast(0L))
    }

    fun resetClipSound(id: String) = editClip(id) { it.copy(volume = 1f, isMuted = false, fadeInMs = 0L, fadeOutMs = 0L) }

    fun setDuckMusic(on: Boolean) = edit { it.copy(duckMusic = on) }

    fun toggleClipMuted(id: String) {
        editClip(id) { it.copy(isMuted = !it.isMuted) }
    }

    fun addOrUpdateKeyframe(clipId: String, atMs: Long, scale: Float, offsetX: Float, offsetY: Float, rotationDeg: Float, opacity: Float) =
        gestureOnClip("pin:$clipId", clipId) { clip ->
            val near = clip.keyframes.find { abs(it.timeOffsetMs - atMs) < 120L }
            val pin = KeyframeItem(
                id = near?.id ?: UUID.randomUUID().toString(),
                timeOffsetMs = near?.timeOffsetMs ?: atMs.coerceIn(0L, clip.effectiveDurationMs),
                scale = scale.coerceIn(0.5f, 2.5f),
                offsetX = offsetX.coerceIn(-0.5f, 0.5f),
                offsetY = offsetY.coerceIn(-0.5f, 0.5f),
                rotationDeg = rotationDeg.coerceIn(-180f, 180f),
                opacity = opacity.coerceIn(0f, 1f)
            )
            clip.copy(keyframes = (clip.keyframes.filterNot { it.id == pin.id } + pin).sortedBy { it.timeOffsetMs })
        }

    fun removeKeyframe(clipId: String, keyframeId: String) {
        editClip(clipId) { clip -> clip.copy(keyframes = clip.keyframes.filterNot { it.id == keyframeId }) }
    }

    // --- Shape and colour ---

    private fun editCanvas(change: (CanvasConfig) -> CanvasConfig) = edit { p ->
        change(p.canvasConfig).let { p.copy(canvasConfig = it, aspectRatio = it.aspectRatio) }
    }

    fun setAspectRatio(preset: AspectRatioPreset) {
        editCanvas { it.copy(aspectRatio = preset) }
    }

    fun setCanvasScaleMode(mode: CanvasScaleMode) {
        editCanvas { it.copy(scaleMode = mode) }
    }

    fun setCanvasBlurIntensity(intensity: Float) = gesture("blur") {
        it.copy(canvasConfig = it.canvasConfig.copy(blurIntensity = intensity.coerceIn(0.1f, 1f)))
    }

    fun setCanvasBackground(topHex: String, bottomHex: String? = null) {
        editCanvas {
            it.copy(
                backgroundColorHex = topHex,
                gradientEndHex = bottomHex,
                scaleMode = if (it.scaleMode == CanvasScaleMode.FILL) CanvasScaleMode.FIT else it.scaleMode
            )
        }
    }

    fun selectFilter(filterId: String) {
        val preset = _uiState.value.filters.find { it.id == filterId }
        if (filterId == _uiState.value.selectedFilterId) return
        edit { it.copy(selectedFilterId = filterId, filterIntensity = preset?.defaultIntensity ?: 1.0f) }
    }

    fun setFilterIntensity(intensity: Float) = gesture("filter") { it.copy(filterIntensity = intensity.coerceIn(0f, 1f)) }

    fun updateAdjustments(transform: (ColorAdjustments) -> ColorAdjustments) =
        gesture("adjust") { it.copy(adjustments = transform(it.adjustments)) }

    fun resetAdjustments() {
        edit { it.copy(adjustments = ColorAdjustments()) }
    }

    // --- Effects, titles, captions, stickers and overlays ---

    fun applyEffect(preset: EffectPreset) {
        val (start, end) = roomAtPlayhead(2200L)
        val item = EffectSegment(preset = preset, startMs = start, endMs = end)
        edit { it.copy(appliedEffects = it.appliedEffects + item) }
    }

    fun removeLastEffect() {
        edit { it.copy(appliedEffects = it.appliedEffects.dropLast(1)) }
    }

    fun clearEffects() {
        edit { it.copy(appliedEffects = emptyList()) }
    }

    fun addTextOverlay(text: String, style: TextStylePreset, colorHex: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val (start, end) = roomAtPlayhead(4000L)
        val item = TextOverlayItem(text = clean, style = style, colorHex = colorHex, startMs = start, endMs = end)
        edit { it.copy(textOverlays = it.textOverlays + item) }
        select(ItemRef(ItemKind.TEXT, item.id))
    }

    fun addCaption(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val (start, end) = roomAtPlayhead(2800L)
        val item = CaptionItem(text = clean, startMs = start, endMs = end)
        edit { p -> p.copy(captions = (p.captions + item).sortedBy { it.startMs }) }
    }

    fun addSticker(glyph: String, label: String) {
        val (start, end) = roomAtPlayhead(3500L)
        val item = StickerOverlayItem(glyph = glyph, label = label, startMs = start, endMs = end)
        edit { it.copy(stickers = it.stickers + item) }
        select(ItemRef(ItemKind.STICKER, item.id))
    }

    fun importPipMedia(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val isVideo = app.contentResolver.getType(uri).orEmpty().startsWith("video/")
            val (start, end) = roomAtPlayhead(4500L)
            val item = if (isVideo) {
                MediaUtils.copyPickedVideo(app, uri)?.let {
                    PipOverlayItem(
                        path = it.path, displayName = it.displayName, isVideo = true, startMs = start,
                        endMs = minOf(start + it.durationMs, maxOf(end, _uiState.value.totalDurationMs)),
                        sourceDurationMs = it.durationMs, width = it.displayWidth, height = it.displayHeight
                    )
                }
            } else {
                MediaUtils.copyPickedImage(app, uri)?.let {
                    PipOverlayItem(path = it.absolutePath, displayName = app.getString(R.string.picture_name), startMs = start, endMs = end)
                }
            }
            if (item == null) {
                say(R.string.message_overlay_import_failed)
                return@launch
            }
            edit { it.copy(pipOverlays = it.pipOverlays + item) }
            select(ItemRef(ItemKind.VIDEO_OVERLAY, item.id))
        }
    }

    fun updatePip(id: String, transform: (PipOverlayItem) -> PipOverlayItem) = gesture("overlay:$id") { p ->
        p.copy(pipOverlays = p.pipOverlays.map { if (it.id == id) transform(it) else it })
    }

    /** Moves an item on the picture by a share of its width and height. */
    fun moveOnPicture(item: ItemRef, dx: Float, dy: Float) = gesture("move:${item.id}") { p ->
        fun x(value: Float) = (value + dx).coerceIn(0.02f, 0.98f)
        fun y(value: Float) = (value + dy).coerceIn(0.02f, 0.98f)
        when (item.kind) {
            ItemKind.TEXT -> p.copy(textOverlays = p.textOverlays.map {
                if (it.id == item.id) it.copy(positionX = x(it.positionX), positionY = y(it.positionY)) else it
            })
            ItemKind.STICKER -> p.copy(stickers = p.stickers.map {
                if (it.id == item.id) it.copy(positionX = x(it.positionX), positionY = y(it.positionY)) else it
            })
            ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = p.pipOverlays.map {
                if (it.id == item.id) it.copy(positionX = x(it.positionX), positionY = y(it.positionY)) else it
            })
            else -> p
        }
    }

    /** Resizes and turns a title, a sticker or an overlay. Overlays cannot turn yet. */
    fun transformOnPicture(item: ItemRef, scale: Float, rotationDeg: Float) = gesture("transform:${item.id}") { p ->
        val size = scale.coerceIn(0.4f, 4f)
        when (item.kind) {
            ItemKind.TEXT -> p.copy(textOverlays = p.textOverlays.map {
                if (it.id == item.id) it.copy(scale = size, rotationDeg = rotationDeg) else it
            })
            ItemKind.STICKER -> p.copy(stickers = p.stickers.map {
                if (it.id == item.id) it.copy(scale = size, rotationDeg = rotationDeg) else it
            })
            ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = p.pipOverlays.map {
                if (it.id == item.id) it.copy(scale = scale.coerceIn(0.1f, 1f)) else it
            })
            else -> p
        }
    }

    // --- Sound ---

    /** Adds the picked file to the library and to the project, and then calls [onAdded]. */
    fun importAudioUri(uri: Uri, onAdded: () -> Unit = {}) {
        viewModelScope.launch {
            val track = MediaUtils.copyPickedAudio(getApplication(), uri)
            if (track == null) {
                say(R.string.message_sound_import_failed)
                return@launch
            }
            _uiState.update { it.copy(musicLibrary = it.musicLibrary + track) }
            addMusic(track)
            onAdded()
        }
    }

    /** Adds a song at the playhead, no longer than the rest of the video. */
    fun addMusic(track: MusicTrack, fromMs: Long = track.startMs, toMs: Long = track.endMs) {
        val total = _uiState.value.totalDurationMs
        val start = playheadMs.takeIf { it < total - TimelineEditor.MIN_ITEM_MS } ?: 0L
        val room = if (total > 0) total - start else Long.MAX_VALUE
        val from = fromMs.coerceIn(0L, (track.durationMs - 500L).coerceAtLeast(0L))
        val to = toMs.coerceIn(minOf(from + 500L, track.durationMs), track.durationMs)
        val item = SoundItem(
            kind = SoundKind.MUSIC, path = track.path, title = track.title, sourceDurationMs = track.durationMs,
            startMs = start, trimStartMs = from, trimEndMs = minOf(to, from + minOf(room, track.durationMs)), fadeOutMs = 1000L
        )
        edit { it.copy(sounds = it.sounds + item) }
        select(ItemRef(ItemKind.SOUND, item.id))
        say(R.string.message_sound_added, track.title)
    }

    fun updateSound(id: String, change: (SoundItem) -> SoundItem) = gesture("sound:$id") { p ->
        p.copy(sounds = p.sounds.map { if (it.id == id) change(it) else it })
    }

    fun setOriginalVolume(volume: Float) = gesture("clip volume") { it.copy(originalVolume = volume.coerceIn(0f, 1f)) }
    fun setMusicVolume(volume: Float) = gesture("music volume") { it.copy(musicVolume = volume.coerceIn(0f, 1f)) }

    /** Loudness of a sound file for drawing it on the timeline. */
    suspend fun soundLevels(path: String): List<Float> = container.soundLevels(path)

    fun toggleBeatMarker() {
        val at = playheadMs
        edit { p ->
            val near = p.beatMarkersMs.firstOrNull { abs(it - at) < 180L }
            p.copy(beatMarkersMs = if (near != null) p.beatMarkersMs - near else (p.beatMarkersMs + at).sorted())
        }
    }

    fun findBeats() {
        viewModelScope.launch {
            val songs = _uiState.value.project.sounds.filter { it.kind == SoundKind.MUSIC }
            if (songs.isEmpty()) {
                say(R.string.message_beats_need_music)
                return@launch
            }
            val end = _uiState.value.totalDurationMs
            val beats = songs.flatMap { song ->
                Waveform.findBeats(soundLevels(song.path))
                    .filter { it in song.trimStartMs until song.trimEndMs }.map { it - song.trimStartMs + song.startMs }
            }.filter { it <= end }.distinct().sorted()
            if (beats.isEmpty()) {
                say(R.string.message_beats_none)
                return@launch
            }
            edit { it.copy(beatMarkersMs = beats) }
            say(R.string.message_beats_found, beats.size)
        }
    }

    fun clearBeatMarkers() {
        edit { it.copy(beatMarkersMs = emptyList()) }
    }

    fun startVoiceoverRecording() {
        player.pause()
        // The video plays while the voice is recorded, so that one can talk to what is seen.
        if (playheadMs >= _uiState.value.project.totalDurationMs - 50) player.seekTo(0L)
        voiceoverRecorder.start(playheadMs)
            .onSuccess {
                _uiState.update { it.copy(isRecordingVoiceover = true) }
                player.play(silent = true)
            }
            .onFailure { say(R.string.message_microphone_unavailable) }
    }

    fun stopVoiceoverRecording() {
        if (!voiceoverRecorder.isRecording) return
        _uiState.update { it.copy(isRecordingVoiceover = false) }
        player.pause()
        val number = _uiState.value.project.sounds.count { it.kind == SoundKind.VOICE } + 1
        viewModelScope.launch {
            voiceoverRecorder.stop(getApplication<Application>().getString(R.string.voice_name, number))
                .onSuccess { voice ->
                    edit { it.copy(sounds = it.sounds + voice) }
                    select(ItemRef(ItemKind.SOUND, voice.id))
                }
                .onFailure { say(R.string.message_voice_failed) }
        }
    }

    // --- Projects ---

    fun startNewProject(aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) {
        saveNow()
        open(ProjectDraft(title = getApplication<Application>().getString(R.string.untitled_project), snapshot = StudioUiState.newProject(aspectRatio)))
    }

    fun loadDraft(draft: ProjectDraft) {
        saveNow()
        lastSaved = Saved(draft.id, draft.title, draft.snapshot)
        open(draft)
    }

    private fun open(draft: ProjectDraft) {
        exportJob?.cancel()
        voiceoverRecorder.cancel()
        history.clear()
        dragBase = null
        player.pause()
        player.seekTo(0L)
        _uiState.update {
            it.copy(
                activeDraftId = draft.id, projectTitle = draft.title, project = draft.snapshot, selection = null,
                isRecordingVoiceover = false, canUndo = false, canRedo = false, exportState = ExportUiState.Idle
            )
        }
    }

    fun renameProject(newTitle: String) {
        val title = newTitle.trim()
        if (title.isNotEmpty()) _uiState.update { it.copy(projectTitle = title) }
    }

    @OptIn(FlowPreview::class)
    private suspend fun autosave() {
        _uiState.map { Saved(it.activeDraftId, it.projectTitle, it.project) }.distinctUntilChanged()
            .debounce(AUTOSAVE_MS).collect { save(it) }
    }

    /** Saves at once, such as when the app goes to the background. */
    fun saveNow() {
        val state = _uiState.value
        val current = Saved(state.activeDraftId, state.projectTitle, state.project)
        // Outlives this screen, so that closing the app cannot cut the saving short.
        container.scope.launch { save(current) }
    }

    private suspend fun save(current: Saved) = saveLock.withLock {
        if (current.project.clips.isEmpty() || current == lastSaved) return@withLock
        draftRepo.saveDraft(ProjectDraft(id = current.id, title = current.title, snapshot = current.project))
            .onSuccess {
                lastSaved = current
                refreshLibrary()
            }
            .onFailure { say(R.string.message_save_failed) }
        Unit
    }

    fun duplicateDraft(draftId: String) {
        viewModelScope.launch { draftRepo.duplicateDraft(draftId).onSuccess { refreshLibrary() } }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            // Otherwise the next automatic save would bring it back.
            if (draftId == _uiState.value.activeDraftId) open(ProjectDraft(snapshot = StudioUiState.newProject()))
            saveLock.withLock { draftRepo.deleteDraft(draftId) }.onSuccess {
                refreshLibrary()
                say(R.string.message_project_deleted)
            }
        }
    }

    fun deleteExport(path: String) {
        viewModelScope.launch { if (draftRepo.deleteExport(path)) refreshLibrary() }
    }

    // --- Saving the video ---

    fun updateExportProfile(transform: (ExportProfile) -> ExportProfile) {
        val updated = transform(_uiState.value.exportProfile)
        _uiState.update { it.copy(exportProfile = updated) }
        viewModelScope.launch { prefsRepo.updateProfile(updated) }
    }

    fun startExport() {
        val state = _uiState.value
        if (state.clips.isEmpty() || exportJob?.isActive == true) return
        player.pause()
        exportJob = viewModelScope.launch {
            _uiState.update { it.copy(exportState = ExportUiState.Exporting(0f, "")) }
            container.projectExporter.export(state.project, state.projectTitle, state.filters, state.exportProfile) { progress ->
                _uiState.update { it.copy(exportState = ExportUiState.Exporting(progress, "")) }
            }.onSuccess { done ->
                refreshLibrary()
                _uiState.update {
                    it.copy(
                        exportState = ExportUiState.Success(
                            outputPath = done.outputPath, fileSizeBytes = done.fileSizeBytes, durationMs = done.durationMs,
                            savedToGallery = done.savedToGallery, warnings = done.warnings
                        )
                    )
                }
            }.onFailure { error ->
                val reason = error.localizedMessage ?: getApplication<Application>().getString(R.string.message_export_failed)
                _uiState.update { it.copy(exportState = ExportUiState.Error(reason)) }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun resetExportState() = _uiState.update { it.copy(exportState = ExportUiState.Idle) }

    override fun onCleared() {
        saveNow()
        player.close()
        voiceoverRecorder.cancel()
    }

    private companion object {
        const val AUTOSAVE_MS = 1_500L
    }
}
