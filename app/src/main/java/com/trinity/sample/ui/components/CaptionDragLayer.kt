package com.trinity.sample.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.domain.engine.CaptionEdits
import com.trinity.sample.domain.engine.seenAt
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Scene
import kotlin.math.roundToInt

/**
 * The caption on the picture can be dragged up and down, which moves all captions by a share of the height.
 * A tap opens them. Titles and other things that a finger can take hold of come first.
 */
class CaptionTouch(val onOpen: () -> Unit, val onMove: (Float) -> Unit)

/** Where the caption is on a picture of this size, or null while there is none. */
@Composable
internal fun captionPlace(project: EditorSnapshot, positionMs: () -> Long, width: Int, height: Int): Rect? {
    val line by remember(project) {
        derivedStateOf { CaptionEdits.at(project.captions, project.seenAt(positionMs()))?.takeIf { it.text.isNotBlank() } }
    }
    val shown = line ?: return null
    val style = project.captionStyle
    val (w, h) = remember(shown, style, width, height) {
        OverlayPainter.measure(Scene.caption(shown, style).picture as Picture.Text, width, height)
    }
    // Never smaller than a finger.
    val touch = with(LocalDensity.current) { 48.dp.toPx() }
    val size = Size(maxOf(w.toFloat(), touch), maxOf(h.toFloat(), touch))
    return Rect(Offset((width - size.width) / 2, style.positionY * height - size.height / 2), size)
}

/** Tells screen readers where the caption is. Fingers are answered by the [PictureTouchLayer]. */
@Composable
internal fun BoxWithConstraintsScope.CaptionPlace(place: Rect, onOpen: () -> Unit) {
    val description = stringResource(R.string.captions_move)
    val size = with(LocalDensity.current) { place.size.toDpSize() }
    Box(
        Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset { IntOffset(place.left.roundToInt(), place.top.roundToInt()) }.size(size)
            .semantics {
                contentDescription = description
                onClick { onOpen(); true }
            }.testTag("caption_on_picture")
    )
}
