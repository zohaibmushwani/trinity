package com.trinity.sample.domain.engine

/**
 * Undo history where a whole drag counts as one step. While updates keep arriving with the
 * same key, only the state before the first one is kept. [endGesture] closes the step.
 */
class EditHistory<T>(maxSteps: Int = 40) {
    private val steps = CommandHistory<T>(maxSteps)
    private var openKey: Any? = null

    val canUndo: Boolean get() = steps.canUndo
    val canRedo: Boolean get() = steps.canRedo

    /** Records the state before a change. */
    fun record(before: T) {
        openKey = null
        steps.push(before)
    }

    /** Records the state before the first of a run of changes, such as a slider drag. */
    fun recordGesture(key: Any, before: T) {
        if (openKey == key) return
        steps.push(before)
        openKey = key
    }

    /** The state before the run of changes that is going on with this [key], or null. */
    fun startOf(key: Any): T? = if (openKey == key) steps.last else null

    fun endGesture() {
        openKey = null
    }

    /** The same, but a run that ended where it began leaves no step. Returns true in that case. */
    fun endGesture(now: T): Boolean {
        val isNothing = openKey != null && steps.dropIfSame(now)
        openKey = null
        return isNothing
    }

    fun undo(current: T): T? {
        openKey = null
        return steps.undo(current)
    }

    fun redo(current: T): T? {
        openKey = null
        return steps.redo(current)
    }

    fun clear() {
        openKey = null
        steps.clear()
    }
}
