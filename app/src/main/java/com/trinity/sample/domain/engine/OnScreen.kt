package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot

/** The moment that is seen at [atMs]. A video that has ended stays on its last picture, so whatever is there is still on screen. */
fun EditorSnapshot.seenAt(atMs: Long): Long = if (clips.isEmpty()) atMs else atMs.coerceIn(0L, totalDurationMs - 1)

/** Without titles and captions in which nothing was typed. */
internal fun EditorSnapshot.withoutEmptyWords(): EditorSnapshot =
    if (textOverlays.none { it.text.isBlank() } && captions.none { it.text.isBlank() }) this
    else copy(textOverlays = textOverlays.filter { it.text.isNotBlank() }, captions = captions.filter { it.text.isNotBlank() })
