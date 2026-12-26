package com.trinity.sample.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.model.VoiceoverTrack
import com.trinity.sample.data.repository.AudioWaveformExtractor
import com.trinity.sample.data.repository.FreezeFrameHelper
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.data.repository.VoiceoverRecorder
import com.trinity.sample.domain.engine.CommandHistory
import com.trinity.sample.domain.engine.EditorToolExtension
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class StudioUiState(
    val activeDraftId: String = UUID.randomUUID().toString(),
    val projectTitle: String = "Untitled Edit",
    val clips: List<MediaClip> = emptyList(),
    val selectedClipIndex: Int = 0,
    val filters: List<FilterPreset> = emptyList(),
    val selectedFilterId: String = "original",
    val filterIntensity: Float = 1.0f,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val canvasConfig: CanvasConfig = CanvasConfig(),
    val effects: List<EffectPreset> = emptyList(),
    val appliedEffects: List<EffectSegment> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val selectedTextId: String? = null,
    val captions: List<CaptionItem> = emptyList(),
    val stickers: List<StickerOverlayItem> = emptyList(),
    val selectedStickerId: String? = null,
    val pipOverlays: List<PipOverlayItem> = emptyList(),
    val selectedPipId: String? = null,
    val voiceovers: List<VoiceoverTrack> = emptyList(),
    val isRecordingVoiceover: Boolean = false,
    val beatMarkersMs: List<Long> = emptyList(),
    val bgmPeaks: List<Float> = emptyList(),
    val musicLibrary: List<MusicTrack> = emptyList(),
    val selectedMusic: MusicTrack? = null,
    val originalVolume: Float = 1.0f,
    val musicVolume: Float = 0.7f,
    val musicFadeIn: Boolean = false,
    val musicFadeOut: Boolean = true,
    val recordSpeed: RecordSpeed = RecordSpeed.NORMAL,
    val countdownOption: CountdownOption = CountdownOption.OFF,
    val showGridGuide: Boolean = false,
    val isMuted: Boolean = false,
    val useFrontCamera: Boolean = false,
    val flashOption: FlashOption = FlashOption.OFF,
    val beautyLevel: Float = 0.25f,
    val zoomFraction: Float = 0f,
    val exposureFraction: Float = 0.5f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val drafts: List<ProjectDraft> = emptyList(),
    val recentExports: List<ExportedVideoItem> = emptyList(),
    val extensions: List<EditorToolExtension> = emptyList(),
    val exportProfile: ExportProfile = ExportProfile(),
    val exportState: ExportUiState = ExportUiState.Idle,
    val isImporting: Boolean = false,
    val statusToast: String? = null
) {
    val aspectRatio: AspectRatioPreset
        get() = canvasConfig.aspectRatio

    val selectedFilter: FilterPreset?
        get() = filters.find { it.id == selectedFilterId } ?: filters.firstOrNull()

    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }

    val selectedClip: MediaClip?
        get() = clips.getOrNull(selectedClipIndex) ?: clips.firstOrNull()

    fun toSnapshot(): EditorSnapshot = EditorSnapshot(
        clips = clips,
        selectedClipIndex = selectedClipIndex,
        appliedEffects = appliedEffects,
        textOverlays = textOverlays,
        captions = captions,
        stickers = stickers,
        pipOverlays = pipOverlays,
        voiceovers = voiceovers,
        beatMarkersMs = beatMarkersMs,
        bgmPeaks = bgmPeaks,
        adjustments = adjustments,
        aspectRatio = canvasConfig.aspectRatio,
        canvasConfig = canvasConfig,
        selectedFilterId = selectedFilterId,
        filterIntensity = filterIntensity,
        selectedMusic = selectedMusic,
        originalVolume = originalVolume,
        musicVolume = musicVolume,
        musicFadeIn = musicFadeIn,
        musicFadeOut = musicFadeOut
    )
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as TrinityApp).container
    private val catalogRepo = container.assetCatalogRepository
    private val prefsRepo = container.preferencesRepository
    private val bakedExportStrategy = container.bakedExportStrategy
    private val fastRemuxStrategy = container.fastRemuxStrategy
    private val timelineMath = container.timelineMathEngine
    private val draftRepo = container.draftRepository
    private val voiceoverRecorder = VoiceoverRecorder(application)

    private val history = CommandHistory<EditorSnapshot>(maxCapacity = 40)
    private val _uiState = MutableStateFlow(StudioUiState(extensions = container.registeredExtensions))
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var exportJob: Job? = null

    init {
        viewModelScope.launch {
            val filters = catalogRepo.loadFilters()
            val effects = catalogRepo.loadEffects()
            val bundledMusic = catalogRepo.ensureBundledMusicTrack()
            _uiState.update { state ->
                state.copy(
                    filters = filters,
                    effects = effects,
                    musicLibrary = listOf(bundledMusic)
                )
            }
        }
        viewModelScope.launch {
            prefsRepo.exportProfileFlow.collect { profile ->
                _uiState.update { it.copy(exportProfile = profile) }
            }
        }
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

    private fun pushHistory() {
        history.push(_uiState.value.toSnapshot())
        _uiState.update { it.copy(canUndo = history.canUndo, canRedo = history.canRedo) }
    }

    private fun applySnapshot(snapshot: EditorSnapshot) {
        _uiState.update {
            it.copy(
                clips = snapshot.clips,
                selectedClipIndex = snapshot.selectedClipIndex.coerceIn(0, (snapshot.clips.size - 1).coerceAtLeast(0)),
                appliedEffects = snapshot.appliedEffects,
                textOverlays = snapshot.textOverlays,
                captions = snapshot.captions,
                stickers = snapshot.stickers,
                pipOverlays = snapshot.pipOverlays,
                voiceovers = snapshot.voiceovers,
                beatMarkersMs = snapshot.beatMarkersMs,
                bgmPeaks = snapshot.bgmPeaks,
                adjustments = snapshot.adjustments,
                canvasConfig = snapshot.canvasConfig,
                selectedFilterId = snapshot.selectedFilterId,
                filterIntensity = snapshot.filterIntensity,
                selectedMusic = snapshot.selectedMusic,
                originalVolume = snapshot.originalVolume,
                musicVolume = snapshot.musicVolume,
                musicFadeIn = snapshot.musicFadeIn,
                musicFadeOut = snapshot.musicFadeOut,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
    }

    fun undo() {
        val restored = history.undo(_uiState.value.toSnapshot()) ?: return
        applySnapshot(restored)
        showToast("Undid last action")
    }

    fun redo() {
        val restored = history.redo(_uiState.value.toSnapshot()) ?: return
        applySnapshot(restored)
        showToast("Redid action")
    }

    // --- Camera Controls ---
    fun toggleCameraFacing() = _uiState.update { it.copy(useFrontCamera = !it.useFrontCamera, flashOption = FlashOption.OFF) }
    fun toggleGridGuide() = _uiState.update { it.copy(showGridGuide = !it.showGridGuide) }
    fun toggleMute() = _uiState.update { it.copy(isMuted = !it.isMuted) }
    fun setRecordSpeed(speed: RecordSpeed) = _uiState.update { it.copy(recordSpeed = speed) }
    fun setBeautyLevel(level: Float) = _uiState.update { it.copy(beautyLevel = level.coerceIn(0f, 1f)) }
    fun setZoomFraction(fraction: Float) = _uiState.update { it.copy(zoomFraction = fraction.coerceIn(0f, 1f)) }
    fun setExposureFraction(fraction: Float) = _uiState.update { it.copy(exposureFraction = fraction.coerceIn(0f, 1f)) }

    fun cycleFlash() = _uiState.update { state ->
        val next = when (state.flashOption) {
            FlashOption.OFF -> FlashOption.ON
            FlashOption.ON -> FlashOption.AUTO
            FlashOption.AUTO -> FlashOption.OFF
        }
        state.copy(flashOption = next)
    }

    fun cycleCountdown() = _uiState.update { state ->
        val entries = CountdownOption.entries
        val next = entries[(state.countdownOption.ordinal + 1) % entries.size]
        state.copy(countdownOption = next)
    }

    // --- Clips, Curves, Keyframes & Freeze Frame ---
    fun addRecordedClip(path: String) {
        viewModelScope.launch {
            val speed = _uiState.value.recordSpeed.multiplier
            val clipCount = _uiState.value.clips.size + 1
            val clip = MediaUtils.inspectVideoFile(path, "Clip $clipCount", isFromCamera = true, speed = speed)
            if (clip != null) {
                pushHistory()
                _uiState.update { state ->
                    val updated = state.clips + clip
                    state.copy(
                        clips = updated,
                        selectedClipIndex = updated.lastIndex,
                        statusToast = "Saved ${clip.displayName} (${MediaUtils.formatCompactDuration(clip.effectiveDurationMs)})"
                    )
                }
            } else {
                showToast("Could not read recorded clip.")
            }
        }
    }

    fun importVideoUri(uri: Uri, replaceIndex: Int? = null, onComplete: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val clip = MediaUtils.copyPickedVideoToCache(getApplication(), uri)
            _uiState.update { it.copy(isImporting = false) }
            if (clip != null) {
                pushHistory()
                _uiState.update { state ->
                    val list = state.clips.toMutableList()
                    val newIndex = if (replaceIndex != null && replaceIndex in list.indices) {
                        list[replaceIndex] = clip
                        replaceIndex
                    } else {
                        list.add(clip)
                        list.lastIndex
                    }
                    state.copy(
                        clips = list,
                        selectedClipIndex = newIndex,
                        statusToast = if (replaceIndex != null) "Replaced clip" else "Imported ${clip.displayName}"
                    )
                }
                onComplete?.invoke(true)
            } else {
                showToast("Unable to import selected video.")
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteLastRecordedClip() {
        if (_uiState.value.clips.isEmpty()) return
        pushHistory()
        _uiState.update { state ->
            val updated = state.clips.dropLast(1)
            state.copy(
                clips = updated,
                selectedClipIndex = updated.lastIndex.coerceAtLeast(0),
                statusToast = "Removed last segment"
            )
        }
    }

    fun removeClipAt(index: Int) {
        if (index !in _uiState.value.clips.indices) return
        pushHistory()
        _uiState.update { state ->
            val updated = state.clips.toMutableList().apply { removeAt(index) }
            state.copy(
                clips = updated,
                selectedClipIndex = state.selectedClipIndex.coerceAtMost((updated.size - 1).coerceAtLeast(0)),
                statusToast = "Clip removed"
            )
        }
    }

    fun selectClip(index: Int) {
        _uiState.update { state ->
            if (index in state.clips.indices) state.copy(selectedClipIndex = index) else state
        }
    }

    fun splitAtPlayhead(playheadMs: Long) {
        val current = _uiState.value.clips
        val splitResult = timelineMath.splitClipAt(current, playheadMs)
        if (splitResult == null) {
            showToast("Move playhead at least 0.3s away from clip edges to split.")
            return
        }
        pushHistory()
        _uiState.update { it.copy(clips = splitResult, statusToast = "Split at ${MediaUtils.formatTimeMs(playheadMs)}") }
    }

    fun insertFreezeFrameAt(playheadMs: Long) {
        val clips = _uiState.value.clips
        val loc = timelineMath.locatePlayhead(clips, playheadMs) ?: return
        val target = clips.getOrNull(loc.clipIndex) ?: return
        viewModelScope.launch {
            val freeze = FreezeFrameHelper.createFreezeFrameClip(getApplication(), target, loc.localPositionMs, 2000L)
            if (freeze == null) {
                showToast("Could not capture freeze frame.")
                return@launch
            }
            pushHistory()
            _uiState.update { state ->
                val list = state.clips.toMutableList()
                val insertAt = (loc.clipIndex + 1).coerceAtMost(list.size)
                list.add(insertAt, freeze)
                state.copy(clips = list, selectedClipIndex = insertAt, statusToast = "Inserted 2s Freeze Frame")
            }
        }
    }

    fun duplicateClip(index: Int) {
        val current = _uiState.value.clips
        if (index !in current.indices) return
        pushHistory()
        val updated = timelineMath.duplicateClip(current, index)
        _uiState.update {
            it.copy(clips = updated, selectedClipIndex = (index + 1).coerceAtMost(updated.lastIndex), statusToast = "Clip duplicated")
        }
    }

    fun moveClip(fromIndex: Int, toIndex: Int) {
        val current = _uiState.value.clips
        val updated = timelineMath.moveClip(current, fromIndex, toIndex)
        if (updated == current) return
        pushHistory()
        _uiState.update { it.copy(clips = updated, selectedClipIndex = toIndex.coerceIn(updated.indices)) }
    }

    fun setClipSpeed(index: Int, speed: Float) {
        if (index !in _uiState.value.clips.indices) return
        pushHistory()
        _uiState.update { state ->
            val updated = state.clips.toMutableList()
            updated[index] = updated[index].copy(speed = speed.coerceIn(0.25f, 4.0f), speedCurve = SpeedCurvePreset.NONE)
            state.copy(clips = updated)
        }
    }

    fun setClipSpeedCurve(index: Int, curve: SpeedCurvePreset) {
        if (index !in _uiState.value.clips.indices) return
        pushHistory()
        _uiState.update { state ->
            val updated = state.clips.toMutableList()
            updated[index] = updated[index].copy(speedCurve = curve)
            state.copy(clips = updated, statusToast = "Speed curve: ${curve.label}")
        }
    }

    fun toggleClipMuted(index: Int) {
        if (index !in _uiState.value.clips.indices) return
        pushHistory()
        _uiState.update { state ->
            val updated = state.clips.toMutableList()
            updated[index] = updated[index].copy(isMuted = !updated[index].isMuted)
            state.copy(clips = updated)
        }
    }

    fun setClipTransition(index: Int, transition: TransitionPreset) {
        if (index !in _uiState.value.clips.indices) return
        pushHistory()
        _uiState.update { state ->
            val updated = state.clips.toMutableList()
            updated[index] = updated[index].copy(transitionAfter = transition)
            state.copy(clips = updated, statusToast = "Transition: ${transition.label}")
        }
    }

    fun updateClipTrim(index: Int, startMs: Long, endMs: Long) {
        if (index !in _uiState.value.clips.indices) return
        _uiState.update { state ->
            val updated = state.clips.toMutableList()
            updated[index] = timelineMath.trimClip(updated[index], startMs, endMs)
            state.copy(clips = updated)
        }
    }

    fun addOrUpdateKeyframe(
        clipIndex: Int,
        localTimeOffsetMs: Long,
        scale: Float,
        offsetX: Float,
        offsetY: Float,
        rotationDeg: Float,
        opacity: Float
    ) {
        if (clipIndex !in _uiState.value.clips.indices) return
        pushHistory()
        _uiState.update { state ->
            val list = state.clips.toMutableList()
            val clip = list[clipIndex]
            val existingIdx = clip.keyframes.indexOfFirst { kotlin.math.abs(it.timeOffsetMs - localTimeOffsetMs) < 120L }
            val pin = KeyframeItem(
                id = if (existingIdx >= 0) clip.keyframes[existingIdx].id else UUID.randomUUID().toString(),
                timeOffsetMs = localTimeOffsetMs.coerceIn(0L, clip.effectiveDurationMs),
                scale = scale.coerceIn(0.5f, 2.5f),
                offsetX = offsetX.coerceIn(-0.5f, 0.5f),
                offsetY = offsetY.coerceIn(-0.5f, 0.5f),
                rotationDeg = rotationDeg.coerceIn(-180f, 180f),
                opacity = opacity.coerceIn(0f, 1f)
            )
            val kfs = clip.keyframes.toMutableList()
            if (existingIdx >= 0) kfs[existingIdx] = pin else kfs.add(pin)
            list[clipIndex] = clip.copy(keyframes = kfs.sortedBy { it.timeOffsetMs })
            state.copy(clips = list, statusToast = if (existingIdx >= 0) "Updated keyframe" else "Added keyframe pin")
        }
    }

    fun removeKeyframe(clipIndex: Int, keyframeId: String) {
        if (clipIndex !in _uiState.value.clips.indices) return
        pushHistory()
        _uiState.update { state ->
            val list = state.clips.toMutableList()
            val clip = list[clipIndex]
            list[clipIndex] = clip.copy(keyframes = clip.keyframes.filterNot { it.id == keyframeId })
            state.copy(clips = list, statusToast = "Removed keyframe")
        }
    }

    // --- Canvas, Filters & Grading ---
    fun setAspectRatio(preset: AspectRatioPreset) {
        if (_uiState.value.canvasConfig.aspectRatio == preset) return
        pushHistory()
        _uiState.update { it.copy(canvasConfig = it.canvasConfig.copy(aspectRatio = preset)) }
    }

    fun setCanvasScaleMode(mode: CanvasScaleMode) {
        if (_uiState.value.canvasConfig.scaleMode == mode) return
        pushHistory()
        _uiState.update { it.copy(canvasConfig = it.canvasConfig.copy(scaleMode = mode)) }
    }

    fun setCanvasBlurIntensity(intensity: Float) {
        _uiState.update { it.copy(canvasConfig = it.canvasConfig.copy(blurIntensity = intensity.coerceIn(0.1f, 1f))) }
    }

    fun setCanvasBackground(topHex: String, bottomHex: String? = null) {
        pushHistory()
        _uiState.update {
            it.copy(
                canvasConfig = it.canvasConfig.copy(
                    backgroundColorHex = topHex,
                    gradientEndHex = bottomHex,
                    scaleMode = if (it.canvasConfig.scaleMode == CanvasScaleMode.FILL) CanvasScaleMode.FIT else it.canvasConfig.scaleMode
                )
            )
        }
    }

    fun selectFilter(filterId: String) {
        if (_uiState.value.selectedFilterId == filterId) return
        pushHistory()
        val preset = _uiState.value.filters.find { it.id == filterId }
        _uiState.update {
            it.copy(selectedFilterId = filterId, filterIntensity = preset?.defaultIntensity ?: 1.0f)
        }
    }

    fun setFilterIntensity(intensity: Float) = _uiState.update { it.copy(filterIntensity = intensity.coerceIn(0f, 1f)) }

    fun updateAdjustments(transform: (ColorAdjustments) -> ColorAdjustments) {
        _uiState.update { it.copy(adjustments = transform(it.adjustments)) }
    }

    fun resetAdjustments() {
        if (_uiState.value.adjustments.isDefault) return
        pushHistory()
        _uiState.update { it.copy(adjustments = ColorAdjustments(), statusToast = "Adjustments reset") }
    }

    // --- Effects ---
    fun applyEffectAtPlayhead(preset: EffectPreset, playheadMs: Long) {
        pushHistory()
        _uiState.update { state ->
            val maxDur = state.totalDurationMs.coerceAtLeast(3000L)
            val start = playheadMs.coerceIn(0L, (maxDur - 500L).coerceAtLeast(0L))
            val end = (start + 2200L).coerceAtMost(maxDur)
            val segment = EffectSegment(preset = preset, startMs = start, endMs = end)
            state.copy(appliedEffects = state.appliedEffects + segment, statusToast = "FX: ${preset.name}")
        }
    }

    fun undoLastEffect() {
        if (_uiState.value.appliedEffects.isEmpty()) return
        pushHistory()
        _uiState.update { it.copy(appliedEffects = it.appliedEffects.dropLast(1)) }
    }

    fun clearEffects() {
        if (_uiState.value.appliedEffects.isEmpty()) return
        pushHistory()
        _uiState.update { it.copy(appliedEffects = emptyList()) }
    }

    // --- Text Overlays & Captions ---
    fun addTextOverlay(text: String, style: TextStylePreset, colorHex: String, playheadMs: Long) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            showToast("Enter text before adding.")
            return
        }
        pushHistory()
        val maxDur = _uiState.value.totalDurationMs.coerceAtLeast(3000L)
        val start = playheadMs.coerceIn(0L, (maxDur - 500L).coerceAtLeast(0L))
        val end = (start + 4000L).coerceAtMost(maxDur)
        val item = TextOverlayItem(text = clean, style = style, colorHex = colorHex, startMs = start, endMs = end)
        _uiState.update { state ->
            state.copy(textOverlays = state.textOverlays + item, selectedTextId = item.id, statusToast = "Added title")
        }
    }

    fun selectTextOverlay(id: String?) = _uiState.update { it.copy(selectedTextId = id) }

    fun updateTextOverlay(id: String, transform: (TextOverlayItem) -> TextOverlayItem) {
        _uiState.update { state ->
            state.copy(textOverlays = state.textOverlays.map { if (it.id == id) transform(it) else it })
        }
    }

    fun removeTextOverlay(id: String) {
        pushHistory()
        _uiState.update { state ->
            state.copy(
                textOverlays = state.textOverlays.filterNot { it.id == id },
                selectedTextId = if (state.selectedTextId == id) null else state.selectedTextId
            )
        }
    }

    fun addCaption(text: String, playheadMs: Long, durationMs: Long = 2800L) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        pushHistory()
        val maxDur = _uiState.value.totalDurationMs.coerceAtLeast(3000L)
        val start = playheadMs.coerceIn(0L, (maxDur - 400L).coerceAtLeast(0L))
        val end = (start + durationMs).coerceAtMost(maxDur)
        val item = CaptionItem(text = clean, startMs = start, endMs = end)
        _uiState.update { it.copy(captions = (it.captions + item).sortedBy { c -> c.startMs }, statusToast = "Added caption") }
    }

    fun updateCaption(id: String, text: String) {
        _uiState.update { state ->
            state.copy(captions = state.captions.map { if (it.id == id) it.copy(text = text) else it })
        }
    }

    fun removeCaption(id: String) {
        pushHistory()
        _uiState.update { state -> state.copy(captions = state.captions.filterNot { it.id == id }) }
    }

    // --- Stickers & PIP ---
    fun addSticker(glyph: String, label: String, playheadMs: Long) {
        pushHistory()
        val maxDur = _uiState.value.totalDurationMs.coerceAtLeast(3000L)
        val start = playheadMs.coerceIn(0L, (maxDur - 500L).coerceAtLeast(0L))
        val end = (start + 3500L).coerceAtMost(maxDur)
        val item = StickerOverlayItem(glyph = glyph, label = label, startMs = start, endMs = end)
        _uiState.update {
            it.copy(stickers = it.stickers + item, selectedStickerId = item.id, statusToast = "Added $label")
        }
    }

    fun selectSticker(id: String?) = _uiState.update { it.copy(selectedStickerId = id) }

    fun updateSticker(id: String, transform: (StickerOverlayItem) -> StickerOverlayItem) {
        _uiState.update { state ->
            state.copy(stickers = state.stickers.map { if (it.id == id) transform(it) else it })
        }
    }

    fun removeSticker(id: String) {
        pushHistory()
        _uiState.update { state ->
            state.copy(
                stickers = state.stickers.filterNot { it.id == id },
                selectedStickerId = if (state.selectedStickerId == id) null else state.selectedStickerId
            )
        }
    }

    fun importPipMedia(uri: Uri, playheadMs: Long) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val mime = ctx.contentResolver.getType(uri).orEmpty()
            val isVideo = mime.startsWith("video/")
            val copied = if (isVideo) {
                MediaUtils.copyPickedVideoToCache(ctx, uri)?.let { it.path to it.displayName }
            } else {
                copyPickedImageToCache(uri)?.let { it to "PIP Image" }
            }
            if (copied == null) {
                showToast("Could not import overlay media.")
                return@launch
            }
            pushHistory()
            val maxDur = _uiState.value.totalDurationMs.coerceAtLeast(3000L)
            val start = playheadMs.coerceIn(0L, (maxDur - 500L).coerceAtLeast(0L))
            val end = (start + 4500L).coerceAtMost(maxDur)
            val pip = PipOverlayItem(
                path = copied.first,
                displayName = copied.second,
                isVideo = isVideo,
                startMs = start,
                endMs = end
            )
            _uiState.update {
                it.copy(pipOverlays = it.pipOverlays + pip, selectedPipId = pip.id, statusToast = "Added PIP overlay")
            }
        }
    }

    private fun copyPickedImageToCache(uri: Uri): String? {
        return runCatching {
            val ctx = getApplication<Application>()
            val dir = File(ctx.cacheDir, "pip").apply { mkdirs() }
            val out = File(dir, "pip_${UUID.randomUUID()}.jpg")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            if (out.length() > 0L) out.absolutePath else null
        }.getOrNull()
    }

    fun selectPip(id: String?) = _uiState.update { it.copy(selectedPipId = id) }

    fun updatePip(id: String, transform: (PipOverlayItem) -> PipOverlayItem) {
        _uiState.update { state ->
            state.copy(pipOverlays = state.pipOverlays.map { if (it.id == id) transform(it) else it })
        }
    }

    fun removePip(id: String) {
        pushHistory()
        _uiState.update { state ->
            state.copy(
                pipOverlays = state.pipOverlays.filterNot { it.id == id },
                selectedPipId = if (state.selectedPipId == id) null else state.selectedPipId
            )
        }
    }

    // --- Music, Waveform, Beat Markers & Voiceover ---
    fun importAudioUri(uri: Uri) {
        viewModelScope.launch {
            val track = MediaUtils.copyPickedAudioToCache(getApplication(), uri)
            if (track != null) {
                val peaks = AudioWaveformExtractor.extractPeaks(track.path, bucketCount = 72)
                _uiState.update { state ->
                    state.copy(
                        musicLibrary = state.musicLibrary + track,
                        selectedMusic = track,
                        bgmPeaks = peaks,
                        statusToast = "Added ${track.title}"
                    )
                }
            } else {
                showToast("Could not import audio file.")
            }
        }
    }

    fun selectMusicTrack(track: MusicTrack, startMs: Long = track.startMs, endMs: Long = track.endMs) {
        pushHistory()
        val safeStart = startMs.coerceIn(0L, (track.durationMs - 500L).coerceAtLeast(0L))
        val safeEnd = endMs.coerceIn(safeStart + 500L, track.durationMs)
        _uiState.update {
            it.copy(selectedMusic = track.copy(startMs = safeStart, endMs = safeEnd), statusToast = "Music set: ${track.title}")
        }
        viewModelScope.launch {
            val peaks = AudioWaveformExtractor.extractPeaks(track.path, bucketCount = 72)
            if (peaks.isNotEmpty()) {
                _uiState.update { it.copy(bgmPeaks = peaks) }
            }
        }
    }

    fun removeMusic() {
        if (_uiState.value.selectedMusic == null) return
        pushHistory()
        _uiState.update { it.copy(selectedMusic = null, bgmPeaks = emptyList()) }
    }

    fun toggleBeatMarker(playheadMs: Long) {
        pushHistory()
        _uiState.update { state ->
            val nearby = state.beatMarkersMs.firstOrNull { kotlin.math.abs(it - playheadMs) < 180L }
            val updated = if (nearby != null) {
                state.beatMarkersMs - nearby
            } else {
                (state.beatMarkersMs + playheadMs).sorted()
            }
            state.copy(
                beatMarkersMs = updated,
                statusToast = if (nearby != null) "Removed beat marker" else "Beat pin at ${MediaUtils.formatTimeMs(playheadMs)}"
            )
        }
    }

    fun autoSuggestBeats() {
        val peaks = _uiState.value.bgmPeaks
        val dur = _uiState.value.totalDurationMs.coerceAtLeast(5000L)
        if (peaks.isEmpty()) {
            showToast("Add a music track first to detect beats.")
            return
        }
        val detected = AudioWaveformExtractor.suggestBeatMarkers(peaks, dur)
        if (detected.isEmpty()) {
            showToast("No strong beat peaks found.")
            return
        }
        pushHistory()
        _uiState.update { it.copy(beatMarkersMs = detected, statusToast = "Pinned ${detected.size} beat markers") }
    }

    fun clearBeatMarkers() {
        if (_uiState.value.beatMarkersMs.isEmpty()) return
        pushHistory()
        _uiState.update { it.copy(beatMarkersMs = emptyList()) }
    }

    fun startVoiceoverRecording(playheadMs: Long) {
        voiceoverRecorder.start(playheadMs).onSuccess {
            _uiState.update { it.copy(isRecordingVoiceover = true, statusToast = "Recording voiceover…") }
        }.onFailure { err ->
            showToast(err.localizedMessage ?: "Mic unavailable.")
        }
    }

    fun stopVoiceoverRecording() {
        if (!voiceoverRecorder.isRecording) return
        val nextNum = _uiState.value.voiceovers.size + 1
        _uiState.update { it.copy(isRecordingVoiceover = false) }
        viewModelScope.launch {
            voiceoverRecorder.stopAndBuildTrack(nextNum).onSuccess { vo ->
                pushHistory()
                _uiState.update {
                    it.copy(voiceovers = it.voiceovers + vo, statusToast = "Saved ${vo.label}")
                }
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Voiceover save failed.")
            }
        }
    }

    fun removeVoiceover(id: String) {
        pushHistory()
        _uiState.update { state -> state.copy(voiceovers = state.voiceovers.filterNot { it.id == id }) }
    }

    fun setOriginalVolume(vol: Float) = _uiState.update { it.copy(originalVolume = vol.coerceIn(0f, 1f)) }
    fun setMusicVolume(vol: Float) = _uiState.update { it.copy(musicVolume = vol.coerceIn(0f, 1f)) }
    fun setMusicFadeIn(enabled: Boolean) = _uiState.update { it.copy(musicFadeIn = enabled) }
    fun setMusicFadeOut(enabled: Boolean) = _uiState.update { it.copy(musicFadeOut = enabled) }

    // --- Draft Management ---
    fun startNewProject(aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) {
        exportJob?.cancel()
        voiceoverRecorder.cancel()
        history.clear()
        _uiState.update {
            it.copy(
                activeDraftId = UUID.randomUUID().toString(),
                projectTitle = "Untitled Edit",
                clips = emptyList(),
                selectedClipIndex = 0,
                appliedEffects = emptyList(),
                textOverlays = emptyList(),
                selectedTextId = null,
                captions = emptyList(),
                stickers = emptyList(),
                selectedStickerId = null,
                pipOverlays = emptyList(),
                selectedPipId = null,
                voiceovers = emptyList(),
                isRecordingVoiceover = false,
                beatMarkersMs = emptyList(),
                bgmPeaks = emptyList(),
                adjustments = ColorAdjustments(),
                canvasConfig = CanvasConfig(aspectRatio = aspectRatio),
                selectedFilterId = "original",
                filterIntensity = 1.0f,
                selectedMusic = null,
                canUndo = false,
                canRedo = false,
                exportState = ExportUiState.Idle
            )
        }
    }

    fun renameProject(newTitle: String) {
        _uiState.update { it.copy(projectTitle = newTitle.trim().ifBlank { "Untitled Edit" }) }
    }

    fun saveCurrentDraft(silent: Boolean = false) {
        val state = _uiState.value
        if (state.clips.isEmpty()) return
        val draft = ProjectDraft(
            id = state.activeDraftId,
            title = state.projectTitle,
            updatedAtMs = System.currentTimeMillis(),
            snapshot = state.toSnapshot()
        )
        viewModelScope.launch {
            draftRepo.saveDraft(draft).onSuccess {
                refreshLibrary()
                if (!silent) showToast("Draft saved: ${it.title}")
            }.onFailure {
                if (!silent) showToast("Could not save draft.")
            }
        }
    }

    fun loadDraft(draft: ProjectDraft) {
        history.clear()
        _uiState.update { it.copy(activeDraftId = draft.id, projectTitle = draft.title, exportState = ExportUiState.Idle) }
        applySnapshot(draft.snapshot)
        showToast("Opened ${draft.title}")
    }

    fun duplicateDraft(draftId: String) {
        viewModelScope.launch {
            draftRepo.duplicateDraft(draftId).onSuccess {
                refreshLibrary()
                showToast("Draft duplicated")
            }
        }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            draftRepo.deleteDraft(draftId).onSuccess {
                refreshLibrary()
                showToast("Draft deleted")
            }
        }
    }

    fun deleteExport(path: String) {
        viewModelScope.launch {
            if (draftRepo.deleteExport(path)) {
                refreshLibrary()
                showToast("Export deleted")
            }
        }
    }

    // --- Export ---
    fun updateExportProfile(transform: (ExportProfile) -> ExportProfile) {
        val updated = transform(_uiState.value.exportProfile)
        _uiState.update { it.copy(exportProfile = updated) }
        viewModelScope.launch { prefsRepo.updateProfile(updated) }
    }

    fun startExport() {
        val state = _uiState.value
        if (state.clips.isEmpty()) {
            _uiState.update { it.copy(exportState = ExportUiState.Error("No clips to export.")) }
            return
        }
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            val useBaked = state.exportProfile.bakeShaders
            _uiState.update {
                it.copy(
                    exportState = ExportUiState.Exporting(
                        0f,
                        if (useBaked) "Initializing OpenGL shader encoder…" else "Starting fast MP4 remux…"
                    )
                )
            }
            val result = if (useBaked) {
                bakedExportStrategy.exportWithSnapshot(
                    snapshot = state.toSnapshot(),
                    activeFilter = state.selectedFilter,
                    profile = state.exportProfile,
                    onProgress = { p, msg -> _uiState.update { it.copy(exportState = ExportUiState.Exporting(p, msg)) } }
                )
            } else {
                fastRemuxStrategy.export(
                    clips = state.clips,
                    profile = state.exportProfile,
                    onProgress = { p, msg -> _uiState.update { it.copy(exportState = ExportUiState.Exporting(p, msg)) } }
                )
            }
            result.fold(
                onSuccess = { res ->
                    refreshLibrary()
                    _uiState.update {
                        it.copy(
                            exportState = ExportUiState.Success(
                                outputPath = res.outputPath,
                                fileSizeBytes = res.fileSizeBytes,
                                durationMs = res.durationMs,
                                savedToGallery = res.savedToGallery,
                                warnings = res.warnings,
                                bakedShaders = useBaked
                            )
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(exportState = ExportUiState.Error(error.localizedMessage ?: "Export failed."))
                    }
                }
            )
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun resetExportState() = _uiState.update { it.copy(exportState = ExportUiState.Idle) }

    fun resetProject() = startNewProject()

    override fun onCleared() {
        super.onCleared()
        voiceoverRecorder.cancel()
    }
}
