package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot

/** The steps of the guided first video, in the order they are shown. */
enum class GuideStep { PICK, TRIM, WORDS, MUSIC, SAVE, DONE }

/** What the app remembers about the guide after it is closed. */
interface GuideStore {
    var isOver: Boolean
    /** The project that is being made with the guide. */
    var projectId: String?
}

/**
 * The guided first video. The step is always read from the project itself, so an undo, a turned
 * phone or an app that was closed in the middle can never leave it at the wrong place.
 */
class FirstVideoGuide(private val store: GuideStore) {
    val projectId: String? get() = store.projectId
    /** The guide is offered once. After it ended it only starts when the user asks for it. */
    val isOffered: Boolean get() = !store.isOver

    fun start(projectId: String) {
        store.projectId = projectId
    }

    /** Skipped, declined or finished. */
    fun end() {
        store.isOver = true
        store.projectId = null
    }

    /** Null when the open project is not the one being made with the guide. */
    fun step(openId: String, project: EditorSnapshot, isSaved: Boolean): GuideStep? =
        if (store.projectId != openId) null else stepOf(project, isSaved)

    companion object {
        /** How long a picture is shown until the user changes it. */
        const val STILL_MS = 3000L

        fun stepOf(p: EditorSnapshot, isSaved: Boolean): GuideStep = when {
            p.clips.isEmpty() -> GuideStep.PICK
            isSaved -> GuideStep.DONE
            p.clips.none { clip ->
                if (clip.isFreezeFrame) clip.durationMs != STILL_MS else clip.safeTrimStartMs > 0L || clip.safeTrimEndMs < clip.durationMs
            } -> GuideStep.TRIM
            p.textOverlays.all { it.text.isBlank() } && p.captions.all { it.text.isBlank() } -> GuideStep.WORDS
            p.sounds.isEmpty() -> GuideStep.MUSIC
            else -> GuideStep.SAVE
        }
    }
}
