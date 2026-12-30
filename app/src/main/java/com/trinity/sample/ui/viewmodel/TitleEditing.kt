package com.trinity.sample.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TitleStyle
import com.trinity.sample.data.model.asTitleStyle
import com.trinity.sample.data.repository.TitleStyles
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.engine.TextFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The look a title has now, also one of a project made before looks. */
val TextOverlayItem.titleStyle: TitleStyle get() = look?.let { TitleStyle("", colorHex, it) } ?: style.asTitleStyle(colorHex)

private fun key(id: String) = "title:$id"

private fun EditorSnapshot.title(id: String) = textOverlays.find { it.id == id }

private fun EditorSnapshot.withTitle(id: String, change: (TextOverlayItem) -> TextOverlayItem) =
    copy(textOverlays = textOverlays.map { if (it.id == id) change(it) else it })

/** Puts an empty title in the middle of the picture. Adding it and typing it are one Undo. */
internal fun StudioViewModel.startTitle(): String {
    val (start, end) = roomAtPlayhead(4000L)
    val first = TitleStyles.First
    val item = TextOverlayItem(text = "", colorHex = first.colorHex, look = first.look, positionY = 0.5f, scale = 1.4f, startMs = start, endMs = end)
    endGesture()
    gesture(key(item.id)) { it.copy(textOverlays = it.textOverlays + item) }
    select(ItemRef(ItemKind.TEXT, item.id))
    return item.id
}

internal fun StudioViewModel.typeTitle(id: String, text: String) = gesture(key(id)) { p -> p.withTitle(id) { it.copy(text = text) } }

/** Changes anything but the words. With [isDragging] many small changes are one Undo until [endTitleGesture]. */
internal fun StudioViewModel.changeTitle(id: String, isDragging: Boolean, change: (TextOverlayItem) -> TextOverlayItem) {
    val title = _uiState.value.project.title(id) ?: return
    when {
        // Until something is typed, everything belongs to the step that adds the title.
        title.text.isBlank() -> gesture(key(id)) { p -> p.withTitle(id, change) }
        isDragging -> gesture("look:$id") { p -> p.withTitle(id, change) }
        else -> edit { p -> p.withTitle(id, change) }
    }
}

internal fun StudioViewModel.endTitleGesture(id: String) {
    if (_uiState.value.project.title(id)?.text?.isNotBlank() == true) endGesture()
}

/** Ends a visit. A title without words goes away, and a new one then leaves no trace in Undo. */
internal fun StudioViewModel.finishTitle(id: String) {
    val title = _uiState.value.project.title(id) ?: return
    if (title.text.isBlank()) gesture(key(id)) { p -> p.copy(textOverlays = p.textOverlays.filterNot { it.id == id }) }
    endGesture()
    // Spaces that were left at the end are not a change to undo.
    if (title.text.isNotBlank()) setProject(_uiState.value.project.withTitle(id) { it.copy(text = it.text.trim()) })
}

internal fun StudioViewModel.saveTitleStyle(style: TitleStyle) {
    viewModelScope.launch {
        container.ownStyles.save(style.colorHex, style.look)
        say(R.string.style_saved)
    }
}

internal fun StudioViewModel.removeTitleStyle(id: String) {
    viewModelScope.launch { container.ownStyles.remove(id) }
}

/** Adds the user's font file and puts the title in it. */
internal fun StudioViewModel.addFont(uri: Uri, titleId: String) {
    viewModelScope.launch {
        val font = withContext(Dispatchers.IO) { TextFonts.add(uri) }
        if (font == null) say(R.string.font_not_readable)
        else changeTitle(titleId, isDragging = false) { it.withLook { look -> look.copy(fontId = font.id) } }
    }
}

/** Changes the look and leaves the rest. An older title gets the look that it had. */
fun TextOverlayItem.withLook(change: (TextLook) -> TextLook): TextOverlayItem =
    titleStyle.let { copy(colorHex = it.colorHex, look = change(it.look)) }

internal fun StudioViewModel.changeSticker(id: String, isDragging: Boolean, change: (StickerOverlayItem) -> StickerOverlayItem) {
    val all = { p: EditorSnapshot -> p.copy(stickers = p.stickers.map { if (it.id == id) change(it) else it }) }
    if (isDragging) gesture("sticker:$id", all) else edit(all)
}
