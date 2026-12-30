package com.trinity.sample.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.Platform
import com.trinity.sample.data.repository.ExportResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One file to make. Places that want the same share it. */
data class SaveOutput(val places: List<Platform>, val project: EditorSnapshot, val title: String, val profile: ExportProfile)

/** Everything a save needs, as it was when the user tapped Save. Later edits do not change it. */
data class SaveRequest(
    val projectId: String, val title: String, val filters: List<FilterPreset>, val outputs: List<SaveOutput>, val part: SavePart? = null
)

data class SavedVideo(val places: List<Platform>, val file: ExportResult)

/** What the one running or last save is doing. */
sealed interface SaveState {
    val projectId: String
    val title: String

    /** [secondsLeft] is null while it is too early to say, and 0 when it is nearly done. */
    data class Working(
        override val projectId: String, override val title: String, val progress: Float = 0f, val secondsLeft: Int? = null,
        val video: Int = 1, val videos: Int = 1
    ) : SaveState

    /** [problems] tells which of several videos could not be made. */
    data class Done(
        override val projectId: String, override val title: String, val videos: List<SavedVideo>, val problems: List<String> = emptyList(),
        val hasCover: Boolean = false
    ) : SaveState

    data class Failed(override val projectId: String, override val title: String, val message: String) : SaveState
}

/** What [SaveCenter] needs from the phone. */
interface SaveTools {
    /** Clears up after a save that was cut short, and returns its project and title, or null. */
    suspend fun leftover(): Pair<String, String>?
    suspend fun problem(request: SaveRequest): String?
    suspend fun make(request: SaveRequest, output: SaveOutput, onProgress: (Float) -> Unit): Result<ExportResult>
    /** Adds the cover to the gallery. False if there is none. */
    suspend fun addCover(request: SaveRequest, output: SaveOutput, result: ExportResult): Boolean
    /** Called when saving starts and when it is over, whatever happened. */
    fun onStart(request: SaveRequest)
    fun onEnd()
    fun unknownProblem(): String
    fun cutShort(title: String): String
    fun nowMs(): Long
}

/**
 * Runs one save at a time, for as long as the app lives. Screens only watch it, so leaving one does not
 * stop the save.
 */
class SaveCenter(private val scope: CoroutineScope, private val tools: SaveTools) {
    private val _state = MutableStateFlow<SaveState?>(null)
    val state: StateFlow<SaveState?> = _state.asStateFlow()
    private var job: Job? = null

    private val clearing = scope.launch {
        tools.leftover()?.let { (id, title) -> _state.compareAndSet(null, SaveState.Failed(id, title, tools.cutShort(title))) }
    }

    /** Returns false if another save is still running. */
    fun start(request: SaveRequest): Boolean {
        if (job?.isActive == true || request.outputs.isEmpty()) return false
        _state.value = SaveState.Working(request.projectId, request.title, videos = request.outputs.size)
        val stopped = job
        job = scope.launch {
            // One that was just stopped still has to put its file away.
            stopped?.join()
            // Otherwise the clearing could take away the new file.
            clearing.join()
            tools.onStart(request)
            try {
                val result = try {
                    run(request)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    SaveState.Failed(request.projectId, request.title, tools.unknownProblem())
                }
                ensureActive()
                _state.value = result
            } finally {
                tools.onEnd()
            }
        }
        return true
    }

    private suspend fun run(request: SaveRequest): SaveState {
        tools.problem(request)?.let { return SaveState.Failed(request.projectId, request.title, it) }
        val sizes = request.outputs.map { output ->
            ExportPlan.of(output.project, output.profile.resolution.shortSide, output.profile.frameRate, part = request.part)
                .let { it.width.toFloat() * it.height * it.videoFrames }
        }
        val saved = mutableListOf<SavedVideo>()
        val problems = mutableListOf<String>()
        var hasCover = false
        val clock = TimeLeft()
        request.outputs.forEachIndexed { i, output ->
            val before = sizes.take(i).sum()
            var shownAt = 0L
            tools.make(request, output) { share ->
                val progress = ((before + sizes[i] * share) / sizes.sum()).coerceIn(0f, 1f)
                val now = tools.nowMs()
                val left = clock.update(progress, now)
                if (now - shownAt >= SHOW_EVERY_MS || share == 0f) {
                    shownAt = now
                    // Not after Stop, which can come in between.
                    _state.update {
                        if (it is SaveState.Working) SaveState.Working(request.projectId, request.title, progress, left, i + 1, request.outputs.size) else it
                    }
                }
            }.onSuccess {
                saved += SavedVideo(output.places, it)
                hasCover = tools.addCover(request, output, it) || hasCover
            }.onFailure { problems += it.localizedMessage ?: tools.unknownProblem() }
        }
        return if (saved.isEmpty()) SaveState.Failed(request.projectId, request.title, problems.first())
        else SaveState.Done(request.projectId, request.title, saved, problems.distinct(), hasCover)
    }

    /** Stops the running save and removes the half-made file. */
    fun stop() {
        job?.cancel()
        _state.value = null
    }

    /** Stops the running save because of [message]. */
    fun fail(message: String) {
        val working = _state.value as? SaveState.Working ?: return
        job?.cancel()
        _state.value = SaveState.Failed(working.projectId, working.title, message)
    }

    /** Forgets the result of the last save. Does nothing while one is running. */
    fun dismiss() {
        if (_state.value !is SaveState.Working) _state.value = null
    }

    private companion object {
        const val SHOW_EVERY_MS = 200L
    }
}
