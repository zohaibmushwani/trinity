package com.trinity.sample.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.TrinityApp
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.CountdownOption
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.ExportedVideoItem
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.FlashOption
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.Place
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.RecordSpeed
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.SpeedLimits
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.repository.FreezeFrameHelper
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.EditHistory
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.domain.engine.MixLimits
import com.trinity.sample.domain.engine.OwnMoves
import com.trinity.sample.domain.engine.RecycleBin
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.withoutEmptyWords
import com.trinity.sample.engine.ProjectPlayer
import com.trinity.sample.engine.SaveState
import java.util.UUID
import kotlin.math.roundToLong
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
    val recordSpeed: RecordSpeed = RecordSpeed.NORMAL,
    val countdownOption: CountdownOption = CountdownOption.OFF,
    val showGridGuide: Boolean = false,
    val isMuted: Boolean = false,
    /** The microphone while a song plays along. It is off at first, or the song would be heard twice. */
    val isMicOnWithSong: Boolean = false,
    /** Recorded clips that are not in the project yet. Until then its length and the place in the song are not known. */
    val recordingsOnTheWay: Int = 0,
    val useFrontCamera: Boolean = false,
    val flashOption: FlashOption = FlashOption.OFF,
    val exposureFraction: Float = 0.5f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val drafts: List<ProjectDraft> = emptyList(),
    val recentExports: List<ExportedVideoItem> = emptyList(),
    val exportProfile: ExportProfile = ExportProfile(),
    /** The one running or last save, of this project or another. */
    val save: SaveState? = null,
    val saveChoice: SaveChoice = SaveChoice(),
    val isPremium: Boolean = false,
    val isImporting: Boolean = false,
    val statusToast: String? = null,
    /** Filters and colours change only the clip on screen, not the whole video. */
    val isLookForClip: Boolean = false,
    /** From 0 to 1 while a clip is being turned around. */
    val reverseProgress: Float? = null
) {
    val clips: List<MediaClip> get() = project.clips
    val canvasConfig: CanvasConfig get() = project.canvasConfig
    val appliedEffects: List<EffectSegment> get() = project.appliedEffects
    val selectedFilterId: String get() = project.selectedFilterId
    val filterIntensity: Float get() = project.filterIntensity
    val totalDurationMs: Long get() = project.totalDurationMs

    /** The first song in the project. */
    val selectedMusic: SoundItem? get() = project.sounds.firstOrNull { it.kind == SoundKind.MUSIC }

    companion object {
        fun newProject(aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) = EditorSnapshot(
            aspectRatio = aspectRatio,
            canvasConfig = CanvasConfig(aspectRatio = aspectRatio),
            formatVersion = EditorSnapshot.CURRENT_FORMAT
        )
    }
}

/** [kept] outlives the app when Android closes it in the background. */
class StudioViewModel(application: Application, private val kept: SavedStateHandle = SavedStateHandle()) : AndroidViewModel(application) {
    internal val container = (application as TrinityApp).container
    private val catalogRepo = container.assetCatalogRepository
    internal val prefsRepo = container.preferencesRepository
    private val draftRepo = container.draftRepository

    private val history = EditHistory<EditorSnapshot>()
    internal val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    internal var reverseJob: Job? = null
    /** The next song is chosen for recording: it goes under the whole video, in place of the one before. */
    internal var isSongForCamera = false
    val player = ProjectPlayer(application, container.pcmCache)
    val voice = VoiceSession(
        application, player, viewModelScope, { _uiState.value.totalDurationMs }, { addVoice(it) },
        { say(R.string.message_microphone_unavailable) }, { say(R.string.message_voice_failed) }
    )
    internal val playheadMs: Long get() = player.positionMs.value

    /** Deleted projects and videos, until they can no longer be brought back. */
    internal val bin = RecycleBin(container.scope) { item ->
        if (item.isVideo) draftRepo.deleteExport(item.key) else draftRepo.deleteDraft(item.key)
        _uiState.update { state ->
            state.copy(drafts = state.drafts.filterNot { it.id == item.key }, recentExports = state.recentExports.filterNot { it.path == item.key })
        }
    }
    private var dragBase: EditorSnapshot? = null

    private data class Saved(val id: String, val title: String, val project: EditorSnapshot)

    private val saveLock = Mutex()
    /** The projects as they are on the phone. Only used with [saveLock]. */
    private val onPhone = HashMap<String, Saved>()

    /** Android can close the app in the background and later open the editor again. Its project is then read from the phone. */
    private val reopening = viewModelScope.launch {
        val wanted = kept.get<String>(OPEN_PROJECT)
        val fresh = _uiState.value.activeDraftId
        if (wanted != null) {
            val lost = readDrafts().find { it.id == wanted }
            if (lost != null && _uiState.value.activeDraftId == fresh && _uiState.value.clips.isEmpty()) open(lost)
        }
        viewModelScope.launch { _uiState.map { it.activeDraftId }.distinctUntilChanged().collect { kept[OPEN_PROJECT] = it } }
    }

    init {
        viewModelScope.launch {
            val filters = catalogRepo.loadFilters()
            val effects = catalogRepo.effects()
            _uiState.update { it.copy(filters = filters, effects = effects) }
        }
        viewModelScope.launch {
            prefsRepo.exportProfileFlow.collect { profile -> _uiState.update { it.copy(exportProfile = profile) } }
        }
        viewModelScope.launch {
            _uiState.map { it.project to it.filters }.distinctUntilChanged()
                .collect { (project, filters) -> player.setProject(project, filters) }
        }
        watchSaving()
        viewModelScope.launch { autosave() }
        viewModelScope.launch { MediaUtils.deleteUnusedMedia(application) }
        refreshLibrary()
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            readDrafts()
            // Every saved video has to be opened for this, which the projects do not wait for.
            val exports = draftRepo.listExports()
            _uiState.update { it.copy(recentExports = exports) }
        }
    }

    private suspend fun readDrafts(): List<ProjectDraft> = saveLock.withLock {
        val read = draftRepo.listDrafts()
        onPhone.clear()
        read.forEach { onPhone[it.id] = Saved(it.id, it.title, it.snapshot) }
        _uiState.update { state ->
            // What was changed since then is still on its way to the phone.
            val newer = state.drafts.associateBy { it.id }
            val known = read.map { draft -> newer[draft.id]?.takeIf { it.updatedAtMs > draft.updatedAtMs } ?: draft }
            state.copy(drafts = (known + state.drafts.filterNot { it.id in onPhone }).sortedByDescending { it.updatedAtMs })
        }
        read
    }

    fun clearToast() = _uiState.update { it.copy(statusToast = null) }
    fun showToast(message: String) = _uiState.update { it.copy(statusToast = message) }
    internal fun say(@StringRes text: Int, vararg values: Any) = showToast(getApplication<Application>().getString(text, *values))

    // --- Changing the project. Every change goes through one of these, so it can be undone. ---

    /** One change, one undo step. Returns false if nothing changed. */
    internal fun edit(change: (EditorSnapshot) -> EditorSnapshot): Boolean {
        endGesture()
        val before = _uiState.value.project
        val after = change(before)
        if (after == before) return false
        // Something that was on its way, such as a recorded clip, can come while a finger drags. The drag goes on from there.
        history.record(dragBase ?: before)
        dragBase = dragBase?.let(change)
        setProject(after)
        return true
    }

    /** Many small changes while a finger is down. They become one undo step per [key]. */
    internal fun gesture(key: String, change: (EditorSnapshot) -> EditorSnapshot) {
        val before = _uiState.value.project
        val after = change(before)
        if (after == before) return
        history.recordGesture(key, before)
        setProject(after)
    }

    /** Call when the finger leaves a slider or a dragged item. */
    fun endGesture() {
        if (history.endGesture(_uiState.value.project)) showHistory()
    }

    /** The same, but only if the changes with this [key] are still going on. */
    internal fun endGesture(key: String) {
        if (history.startOf(key) != null) endGesture()
    }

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

    internal fun setProject(project: EditorSnapshot) {
        _uiState.update { state ->
            val selection = state.selection?.takeIf { TimelineEditor.span(project, it) != null }
            state.copy(project = project, selection = selection, canUndo = history.canUndo, canRedo = history.canRedo)
        }
    }

    private fun showHistory() = _uiState.update { it.copy(canUndo = history.canUndo, canRedo = history.canRedo) }

    fun undo() {
        if (dragBase != null) return
        val clean = _uiState.value.project.withoutEmptyWords()
        // Something new without words is not a step of its own: taking it away is all there is to undo.
        if (clean != _uiState.value.project && history.endGesture(clean)) setProject(clean) else step(history::undo)
    }

    fun redo() {
        if (dragBase == null) step(history::redo)
    }

    /** Goes to the next state that looks different. Words that were still empty at the time do not come back. */
    private fun step(move: (EditorSnapshot) -> EditorSnapshot?) {
        val shown = _uiState.value.project
        var now = shown.withoutEmptyWords()
        do now = move(now)?.withoutEmptyWords() ?: break while (now == shown)
        setProject(now)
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

    internal fun clipAt(project: EditorSnapshot, atMs: Long): ItemRef? = TimelineEditor.clipAt(project, atMs)?.let { ItemRef(ItemKind.CLIP, it.id) }

    /** Start and end for a new item at the playhead, inside the video. */
    internal fun roomAtPlayhead(lengthMs: Long): Pair<Long, Long> {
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

    internal fun addClip(clip: MediaClip) = edit { it.copy(clips = it.clips + clip, selectedClipIndex = it.clips.size) }

    fun importVideoUri(uri: Uri, onComplete: ((Boolean) -> Unit)? = null) = importMedia(listOf(uri), onComplete)

    fun insertFreezeFrame() {
        val project = _uiState.value.project
        val at = playheadMs
        val ref = clipAt(project, at) ?: return
        val start = TimelineEditor.span(project, ref)?.startMs ?: return
        val clip = project.clips.first { it.id == ref.id }
        val projectId = _uiState.value.activeDraftId
        val sourceMs = clip.safeTrimStartMs + ClipTimeMap.of(clip).toSourceMs((at - start).toDouble()).roundToLong()
        viewModelScope.launch {
            // The still is cut, placed and coloured like the picture that stopped.
            val still = FreezeFrameHelper.createFreezeFrameClip(getApplication(), clip, sourceMs, 2000L)?.let {
                val pose = InterpolationEngine.poseOf(clip, at - start)
                it.copy(
                    framing = clip.framing, look = clip.look, keyframes = emptyList(),
                    place = Place(pose.scale, pose.offsetX, pose.offsetY, pose.rotationDeg, pose.opacity)
                )
            }
            if (still == null) {
                say(R.string.message_freeze_failed)
                return@launch
            }
            if (!isOpen(projectId)) return@launch
            val isPlaced = edit { p ->
                // Undo can have taken the clip away in the meantime.
                if (p.clips.none { it.id == ref.id }) return@edit p
                // The still goes exactly where the picture stopped, so the clip is cut there.
                val cut = TimelineEditor.split(p, ref, at)
                val index = cut.clips.indexOfFirst { it.id == ref.id }
                val isAtStart = cut === p && at - start < TimelineEditor.MIN_ITEM_MS
                cut.copy(clips = cut.clips.toMutableList().apply { add(if (isAtStart) index else index + 1, still) })
            }
            if (isPlaced) select(ItemRef(ItemKind.CLIP, still.id))
        }
    }

    internal fun editClip(id: String, change: (MediaClip) -> MediaClip): Boolean =
        edit { p -> p.copy(clips = p.clips.map { if (it.id == id) change(it) else it }) }

    internal fun gestureOnClip(key: String, id: String, change: (MediaClip) -> MediaClip) =
        gesture(key) { p -> p.copy(clips = p.clips.map { if (it.id == id) change(it) else it }) }

    fun setClipSpeed(id: String, speed: Float) = pace("speed:$id", id) {
        it.copy(speed = SpeedLimits.clip(speed), speedCurve = SpeedCurvePreset.NONE, curveFrom = 0f, curveTo = 1f)
    }

    fun setClipSpeedCurve(id: String, curve: SpeedCurvePreset) {
        editClip(id) { OwnMoves.follow(it, it.copy(speedCurve = curve, curveFrom = 0f, curveTo = 1f)) }
    }

    /** Changes the speed while a finger is down. The movement is always worked out from how it was before, so that it loses nothing on the way. */
    private fun pace(key: String, id: String, change: (MediaClip) -> MediaClip) {
        val start = history.startOf(key)?.clips?.find { it.id == id }
        gestureOnClip(key, id) { OwnMoves.follow(start ?: it, change(it)) }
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
    fun setClipCurvePoints(id: String, points: List<SpeedPoint>) = pace("curve:$id", id) {
        it.copy(speedCurve = SpeedCurvePreset.CUSTOM, curvePoints = points, curveFrom = 0f, curveTo = 1f)
    }

    fun setClipVolume(id: String, volume: Float) = gestureOnClip("volume:$id", id) {
        it.copy(volume = volume.coerceIn(0f, MixLimits.ITEM), isMuted = false)
    }

    fun setClipFades(id: String, fadeInMs: Long, fadeOutMs: Long) = gestureOnClip("fade:$id", id) {
        it.copy(fadeInMs = fadeInMs.coerceAtLeast(0L), fadeOutMs = fadeOutMs.coerceAtLeast(0L))
    }

    fun resetClipSound(id: String) = editClip(id) { it.copy(volume = 1f, isMuted = false, fadeInMs = 0L, fadeOutMs = 0L) }

    fun toggleClipMuted(id: String) {
        editClip(id) { it.copy(isMuted = !it.isMuted) }
    }

    fun addOrUpdateKeyframe(clipId: String, atMs: Long, scale: Float, offsetX: Float, offsetY: Float, rotationDeg: Float, opacity: Float) =
        gestureOnClip("pin:$clipId", clipId) { clip ->
            // The loudness of that moment stays.
            OwnMoves.set(clip, atMs, InterpolationEngine.poseOf(clip, atMs).copy(scale = scale, offsetX = offsetX, offsetY = offsetY, rotationDeg = rotationDeg, opacity = opacity))
        }

    fun removeKeyframe(clipId: String, keyframeId: String) {
        editClip(clipId) { clip -> clip.copy(keyframes = clip.keyframes.filterNot { it.id == keyframeId }) }
    }

    // --- Shape and colour ---

    internal fun editCanvas(change: (CanvasConfig) -> CanvasConfig) = edit { p ->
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

    // --- Effects, titles, captions, stickers and overlays ---

    fun clearEffects() {
        edit { it.copy(appliedEffects = emptyList()) }
    }

    fun addSticker(glyph: String, label: String, colorHex: String = "#FFFFFF") {
        val (start, end) = roomAtPlayhead(3500L)
        val item = StickerOverlayItem(glyph = glyph, label = label, colorHex = colorHex, startMs = start, endMs = end)
        edit { it.copy(stickers = it.stickers + item) }
        select(ItemRef(ItemKind.STICKER, item.id))
    }

    fun importPipMedia(uri: Uri) {
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch {
            projectReady()
            val projectId = _uiState.value.activeDraftId
            val app = getApplication<Application>()
            val isVideo = app.contentResolver.getType(uri).orEmpty().startsWith("video/")
            val (start, end) = roomAtPlayhead(4500L)
            var problem: Int? = null
            val item = if (isVideo) {
                MediaUtils.copyPickedVideo(app, uri) { problem = it }?.let {
                    PipOverlayItem(
                        path = it.path, displayName = it.displayName, isVideo = true, startMs = start,
                        endMs = minOf(start + it.durationMs, maxOf(end, _uiState.value.totalDurationMs)),
                        sourceDurationMs = it.durationMs, width = it.displayWidth, height = it.displayHeight, volume = if (it.isMuted) 0f else 1f
                    )
                }
            } else {
                MediaUtils.copyPickedPhoto(app, uri)?.let {
                    PipOverlayItem(
                        path = it.path, displayName = app.getString(R.string.picture_name), startMs = start, endMs = end,
                        width = it.width, height = it.height
                    )
                }
            }
            _uiState.update { it.copy(isImporting = false) }
            if (item == null) {
                say(problem ?: R.string.message_overlay_import_failed)
                return@launch
            }
            problem?.let { say(it) }
            if (!isOpen(projectId)) return@launch
            edit { it.copy(pipOverlays = it.pipOverlays + item) }
            select(ItemRef(ItemKind.VIDEO_OVERLAY, item.id))
        }
    }

    fun updatePip(id: String, transform: (PipOverlayItem) -> PipOverlayItem) = gesture("overlay:$id") { p ->
        p.copy(pipOverlays = p.pipOverlays.map { if (it.id == id) transform(it) else it })
    }

    // --- Sound ---

    fun updateSound(id: String, change: (SoundItem) -> SoundItem) = gesture("sound:$id") { p ->
        p.copy(sounds = p.sounds.map { if (it.id == id) change(it) else it })
    }

    /** Loudness of a sound file for drawing it on the timeline. */
    suspend fun soundLevels(path: String): List<Float> = container.soundLevels(path)

    // --- Projects ---

    /** Copying a file takes a while. Its result only goes into the project it was meant for, not into one that was opened since. */
    internal fun isOpen(projectId: String) = _uiState.value.activeDraftId == projectId

    /** Waits for the project that was open before Android closed the app. A picked file can come back before it. */
    internal suspend fun projectReady() = reopening.join()

    fun startNewProject(aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) {
        saveNow()
        open(ProjectDraft(title = getApplication<Application>().getString(R.string.untitled_project), snapshot = StudioUiState.newProject(aspectRatio)))
    }

    fun loadDraft(draft: ProjectDraft) {
        saveNow()
        // The open project is never older than its card on the first screen, and can still be undone.
        if (isOpen(draft.id)) rest() else open(draft)
    }

    /** Back to the start with nothing selected, as every project opens. */
    private fun rest() {
        voice.cancel()
        endGesture()
        player.pause()
        player.seekTo(0L)
        select(null)
    }

    private fun open(draft: ProjectDraft) {
        rest()
        history.clear()
        dragBase = null
        _uiState.update {
            it.copy(
                activeDraftId = draft.id, projectTitle = draft.title, project = draft.snapshot,
                canUndo = false, canRedo = false, saveChoice = it.saveChoice.copy(part = null)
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

    /** Saves at once, such as when the app goes to the background. The cards on the first screen show it right away. */
    fun saveNow() {
        val state = _uiState.value
        val current = Saved(state.activeDraftId, state.projectTitle, state.project)
        val card = state.drafts.find { it.id == current.id }
        if (current.project.clips.isNotEmpty() && (card?.title != current.title || card?.snapshot != current.project)) {
            val draft = ProjectDraft(current.id, current.title, updatedAtMs = System.currentTimeMillis(), snapshot = current.project)
            _uiState.update { now -> now.copy(drafts = listOf(draft) + now.drafts.filterNot { it.id == draft.id }) }
        }
        // Outlives this screen, so that closing the app cannot cut the saving short.
        container.scope.launch { save(current) }
    }

    /** Saves a project that is not open. */
    internal fun keep(draft: ProjectDraft) {
        _uiState.update { now -> now.copy(drafts = listOf(draft) + now.drafts.filterNot { it.id == draft.id }) }
        container.scope.launch { save(Saved(draft.id, draft.title, draft.snapshot)) }
    }

    private suspend fun save(current: Saved) = saveLock.withLock {
        if (current.project.clips.isEmpty() || current == onPhone[current.id]) return@withLock
        draftRepo.saveDraft(ProjectDraft(id = current.id, title = current.title, snapshot = current.project))
            .onSuccess {
                onPhone[current.id] = current
                refreshLibrary()
            }
            .onFailure { say(R.string.message_save_failed) }
        Unit
    }

    // --- Saving the video ---

    fun updateExportProfile(transform: (ExportProfile) -> ExportProfile) {
        val updated = transform(_uiState.value.exportProfile)
        _uiState.update { it.copy(exportProfile = updated) }
        viewModelScope.launch { prefsRepo.updateProfile(updated) }
    }

    override fun onCleared() {
        saveNow()
        player.close()
        voice.cancel()
    }

    private companion object {
        const val AUTOSAVE_MS = 1_500L
        const val OPEN_PROJECT = "open project"
    }
}
