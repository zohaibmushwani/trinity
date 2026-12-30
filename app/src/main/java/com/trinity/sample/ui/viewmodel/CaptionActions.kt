package com.trinity.sample.ui.viewmodel

import android.app.Application
import com.trinity.sample.R
import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.domain.engine.CaptionEdits
import com.trinity.sample.domain.engine.CaptionFiles
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.TrimEdge

private fun StudioViewModel.editCaptions(change: (List<CaptionItem>) -> List<CaptionItem>): Boolean =
    edit { it.copy(captions = change(it.captions)) }

private val StudioViewModel.videoMs: Long get() = uiState.value.totalDurationMs

private fun key(id: String) = "caption words:$id"

private fun StudioViewModel.captionText(id: String) = uiState.value.project.captions.find { it.id == id }?.text

/** Adds a line at the playhead, moves there and returns its id. Adding an empty one and typing it are one Undo. */
internal fun StudioViewModel.addCaptionLine(text: String = ""): String {
    player.pause()
    val added = CaptionEdits.add(uiState.value.project.captions, playheadMs, videoMs, text)
    if (text.isBlank()) {
        endGesture()
        gesture(key(added.line.id)) { it.copy(captions = added.captions) }
    } else editCaptions { added.captions }
    player.seekTo(added.line.startMs)
    return added.line.id
}

/** Typing in one line is one undo step, until the cursor leaves it. */
internal fun StudioViewModel.typeCaption(id: String, text: String) =
    gesture(key(id)) { it.copy(captions = CaptionEdits.setText(it.captions, id, text)) }

internal fun StudioViewModel.endCaptionTyping(id: String) {
    // Until something is typed, everything belongs to the step that adds the line.
    if (captionText(id)?.isNotBlank() == true) endGesture()
}

/** Ends a visit. A line without words goes away, and a new one then leaves no trace in Undo. */
internal fun StudioViewModel.finishCaption(id: String) {
    if (captionText(id)?.isBlank() == true) gesture(key(id)) { p -> p.copy(captions = p.captions.filterNot { it.id == id }) }
    // The next line can be on its way already.
    endGesture(key(id))
}

internal fun StudioViewModel.deleteCaption(id: String) =
    if (captionText(id)?.isBlank() == true) finishCaption(id) else delete(ItemRef(ItemKind.CAPTION, id))

internal fun StudioViewModel.splitCaption(id: String, cursor: Int) {
    if (!editCaptions { CaptionEdits.split(it, id, cursor, playheadMs) }) say(R.string.message_caption_split)
}

internal fun StudioViewModel.joinCaption(id: String) {
    editCaptions { CaptionEdits.join(it, id) }
}

internal fun StudioViewModel.setCaptionEdge(id: String, edge: TrimEdge, toMs: Long) {
    val change = { p: EditorSnapshot -> p.copy(captions = CaptionEdits.setEdge(p.captions, id, edge, toMs, videoMs)) }
    if (captionText(id)?.isBlank() == true) gesture(key(id), change) else edit(change)
}

/** One undo step. [skipped] parts of the file were damaged. */
internal fun StudioViewModel.importCaptions(lines: List<CaptionFiles.Line>, replace: Boolean, skipped: Int) {
    val result = CaptionEdits.imported(uiState.value.project.captions, lines, videoMs, replace)
    editCaptions { result.captions }
    val words = getApplication<Application>().resources
    showToast(
        listOfNotNull(
            words.getQuantityString(R.plurals.captions_added, result.added, result.added),
            result.cut.takeIf { it > 0 }?.let { words.getQuantityString(R.plurals.captions_after_end, it, it) },
            skipped.takeIf { it > 0 }?.let { words.getQuantityString(R.plurals.captions_damaged, it, it) }
        ).joinToString(" ")
    )
}

internal fun StudioViewModel.addTappedCaptions(lines: List<CaptionItem>) {
    if (lines.isEmpty()) return
    editCaptions { old -> (old + lines).sortedBy { it.startMs } }
}

internal fun StudioViewModel.setCaptionLook(change: (CaptionStyle) -> CaptionStyle) {
    edit { it.copy(captionStyle = change(it.captionStyle)) }
}

/** For sliders: one drag is one undo step. */
internal fun StudioViewModel.dragCaptionStyle(key: String, change: (CaptionStyle) -> CaptionStyle) =
    gesture("caption style:$key") { it.copy(captionStyle = change(it.captionStyle)) }

/** Moves all captions up or down by a share of the picture's height. */
internal fun StudioViewModel.moveCaptions(dy: Float) =
    dragCaptionStyle("place") { it.copy(positionY = (it.positionY + dy).coerceIn(0.08f, 0.92f)) }
