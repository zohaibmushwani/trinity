package com.trinity.sample.domain.engine

/**
 * Generic bounded Undo/Redo stack implementing the Memento pattern.
 * Zero Android dependencies so it can be unit tested deterministically on the JVM.
 */
class CommandHistory<T>(private val maxCapacity: Int = 40) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val last: T? get() = undoStack.lastOrNull()
    val undoCount: Int get() = undoStack.size
    val redoCount: Int get() = redoStack.size

    /** Records the state BEFORE applying a mutating command. Clears redo branch. */
    fun push(previousState: T) {
        if (undoStack.size >= maxCapacity) {
            undoStack.removeFirst()
        }
        undoStack.addLast(previousState)
        redoStack.clear()
    }

    /** Moves one step backward and returns the restored state, or null if stack is empty. */
    fun undo(currentState: T): T? {
        if (undoStack.isEmpty()) return null
        val previous = undoStack.removeLast()
        redoStack.addLast(currentState)
        return previous
    }

    /** Moves one step forward and returns the re-applied state, or null if stack is empty. */
    fun redo(currentState: T): T? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        undoStack.addLast(currentState)
        return next
    }

    /** Takes back the last [push] if nothing changed since. */
    fun dropIfSame(state: T): Boolean = (undoStack.lastOrNull() == state).also { if (it) undoStack.removeLast() }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
