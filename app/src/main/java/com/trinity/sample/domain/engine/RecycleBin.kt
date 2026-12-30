package com.trinity.sample.domain.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the user just deleted. It is hidden at once, but only [erase]d after a moment, so Undo needs
 * to restore nothing. If the app is closed before that, the thing is simply still there.
 */
class RecycleBin(private val scope: CoroutineScope, private val waitMs: Long = 6_000L, private val erase: suspend (Item) -> Unit) {
    /** [key] is the id of a project, or the path of a saved video. */
    data class Item(val key: String, val name: String, val isVideo: Boolean = false)

    private val _last = MutableStateFlow<Item?>(null)
    private val _hidden = MutableStateFlow<Set<String>>(emptySet())
    /** What Undo would bring back now. */
    val last: StateFlow<Item?> = _last
    /** The keys that must not be shown any more. */
    val hidden: StateFlow<Set<String>> = _hidden
    private var waiting: Job? = null

    fun put(item: Item) {
        // Only one thing can be undone. The one before is erased now.
        val before = _last.value
        waiting?.cancel()
        if (before != null && before != item) scope.launch { finish(before) }
        _hidden.update { it + item.key }
        _last.value = item
        waiting = scope.launch {
            delay(waitMs)
            _last.value = null
            finish(item)
        }
    }

    fun undo() {
        val item = _last.value ?: return
        waiting?.cancel()
        _last.value = null
        _hidden.update { it - item.key }
    }

    private suspend fun finish(item: Item) {
        erase(item)
        _hidden.update { it - item.key }
    }
}
