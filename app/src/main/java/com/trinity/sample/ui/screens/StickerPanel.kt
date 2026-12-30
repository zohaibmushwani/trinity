package com.trinity.sample.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.repository.StickerCatalog
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.ShapePainter
import com.trinity.sample.ui.components.ColourChooser
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass

/** Stickers by kind, and the user's own pictures and videos. */
@Composable
fun StickerPanel(onAdd: (glyph: String, label: String, colorHex: String) -> Unit, onImport: (Uri) -> Unit, startTab: Int = 0) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onImport(uri) }
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    var colour by rememberSaveable { mutableStateOf("#FFE600") }
    val kinds = StickerCatalog.emoji
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                Modifier.padding(end = 6.dp).press { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
                    .background(Fill.Violet, CircleShape).heightIn(min = 48.dp).padding(horizontal = 16.dp).testTag("action_add_pip"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, null, tint = Color.White, modifier = Modifier.size(22.dp))
                Text(stringResource(R.string.stickers_own), style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
            }
            kinds.forEachIndexed { i, kind -> PillTab(stringResource(kind.label), tab == i, Modifier.testTag("stickers_${kind.id}")) { tab = i } }
            PillTab(stringResource(R.string.stickers_shapes), tab == kinds.size, Modifier.testTag("stickers_shapes")) { tab = kinds.size }
        }
        val padding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 14.dp)
        val kind = kinds.getOrNull(tab)
        if (kind != null) LazyVerticalGrid(GridCells.Adaptive(60.dp), Modifier.fillMaxWidth().weight(1f), contentPadding = padding) {
            // Screen readers have a name for every emoji in the user's language.
            items(kind.shown, key = { it }) { glyph -> StickerTile(glyph, glyph, "#FFFFFF", 0.62f, 58) { onAdd(glyph, glyph, "#FFFFFF") } }
        } else {
            ColourChooser(colour, { hex, _ -> colour = hex }, {})
            LazyVerticalGrid(GridCells.Adaptive(76.dp), Modifier.fillMaxWidth().weight(1f), contentPadding = padding) {
                items(ShapePainter.all, key = { it.glyph }) { shape ->
                    val name = stringResource(shape.label)
                    StickerTile(shape.glyph, name, colour, 0.52f, 68) { onAdd(shape.glyph, name, colour) }
                }
            }
        }
    }
}

/** Drawn as on the video. */
@Composable
private fun StickerTile(glyph: String, name: String, colour: String, size: Float, high: Int, onClick: () -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(high.dp).padding(3.dp).press(onClick = onClick).background(Glass.copy(alpha = 0.08f), RoundedCornerShape(16.dp)).semantics { contentDescription = name }.testTag("sticker_$glyph"),
        contentAlignment = Alignment.Center
    ) {
        val side = minOf(constraints.maxWidth, constraints.maxHeight)
        val picture = remember(glyph, colour, side) {
            // Wide shapes get smaller, so that they fit as well.
            val wanted = Picture.Text(glyph, TextStylePreset.OUTLINE, colour, size)
            val wide = OverlayPainter.measure(wanted, side, side).first
            OverlayPainter.paint(wanted.copy(size = size * minOf(1f, constraints.maxWidth * 0.94f / wide)), side, side)
        }
        with(LocalDensity.current) { Image(picture.asImageBitmap(), null, Modifier.size(picture.width.toDp(), picture.height.toDp())) }
    }
}

/** The colour of a drawn sticker that is on the video already. */
@Composable
fun StickerColourPanel(item: StickerOverlayItem, onChange: (isDragging: Boolean, hex: String) -> Unit) {
    ColourChooser(item.colorHex, { hex, drag -> onChange(drag, hex) }, LocalEndGesture.current, Modifier.padding(bottom = 16.dp))
}
