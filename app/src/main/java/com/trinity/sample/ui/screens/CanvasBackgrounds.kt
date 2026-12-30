package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.StudioSurfaceHigh

internal class CanvasColour(val top: String, val bottom: String?, @StringRes val name: Int)

internal val CanvasColours = listOf(
    CanvasColour("#08090C", null, R.string.colour_black), CanvasColour("#FFFFFF", null, R.string.colour_white),
    CanvasColour("#4A4954", null, R.string.colour_grey), CanvasColour("#F4E9DA", null, R.string.colour_cream),
    CanvasColour("#F9B7C9", null, R.string.colour_pink), CanvasColour("#E5484D", null, R.string.colour_red),
    CanvasColour("#F28C38", null, R.string.colour_orange), CanvasColour("#F6C945", null, R.string.colour_yellow),
    CanvasColour("#A8E0C8", null, R.string.colour_mint), CanvasColour("#3E9B6B", null, R.string.colour_green),
    CanvasColour("#7CC0F0", null, R.string.colour_sky), CanvasColour("#2F5FDE", null, R.string.colour_blue),
    CanvasColour("#7B55D9", null, R.string.colour_violet), CanvasColour("#7A4F36", null, R.string.colour_brown)
)

internal val CanvasBlends = listOf(
    CanvasColour("#F7D488", "#F48FB1", R.string.colour_glow), CanvasColour("#FF9A6B", "#D9486E", R.string.colour_coral),
    CanvasColour("#5B8DEF", "#8E5BEF", R.string.colour_evening), CanvasColour("#A8E063", "#3FA66B", R.string.colour_meadow),
    CanvasColour("#2C9CB0", "#0F2027", R.string.colour_ocean), CanvasColour("#161A2B", "#08090C", R.string.colour_slate),
    CanvasColour("#2A1320", "#0C0A14", R.string.colour_rose), CanvasColour("#0E2A2B", "#08090C", R.string.colour_teal)
)

/** What lies behind a video that does not fill the canvas: the user's own photo, a blend or a colour. */
@Composable
internal fun BackgroundChoices(config: CanvasConfig, frame: Bitmap?, onColour: (String, String?) -> Unit, onPhoto: (Uri) -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onPhoto(uri) }
    val path = config.backgroundImagePath
    fun isOn(colour: CanvasColour) = path == null && config.backgroundColorHex.equals(colour.top, true) &&
        (config.gradientEndHex?.equals(colour.bottom, true) ?: (colour.bottom == null))
    val photo by produceState<Bitmap?>(null, path) { value = FilmstripCache.getRepresentativeThumbnail(path, isImage = true) }
    val choices = CanvasColours + CanvasBlends
    // Opens with the chosen one in sight, and with the photo before it when that is near.
    val list = rememberLazyListState((choices.indexOfFirst(::isOn) - 2).coerceAtLeast(0))
    LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(horizontal = 14.dp)) {
        item {
            BackgroundTile(
                stringResource(R.string.frame_your_photo), path != null, frame.takeIf { path != null },
                { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.testTag("background_photo")
            ) {
                photo?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                if (path == null) Column(
                    Modifier.fillMaxSize().background(Fill.Violet).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    Text(
                        stringResource(R.string.frame_your_photo), style = MaterialTheme.typography.labelSmall, color = Color.White,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        items(choices) { ColourTile(it, isOn(it), frame, onColour) }
    }
}

@Composable
private fun ColourTile(colour: CanvasColour, selected: Boolean, frame: Bitmap?, onColour: (String, String?) -> Unit) {
    val from = parseHexColor(colour.top)
    val fill = remember(colour) { Brush.verticalGradient(listOf(from, colour.bottom?.let(::parseHexColor) ?: from)) }
    BackgroundTile(stringResource(colour.name), selected, frame, { onColour(colour.top, colour.bottom) }) { Box(Modifier.fillMaxSize().background(fill)) }
}

/** The background with the user's picture on it, a little smaller than the canvas so that both are seen. */
@Composable
private fun BackgroundTile(
    name: String, selected: Boolean, frame: Bitmap?, onClick: () -> Unit, modifier: Modifier = Modifier, behind: @Composable BoxScope.() -> Unit
) {
    val ring by animateColorAsState(if (selected) Color.White else Color.Transparent, label = "ring")
    Box(
        modifier.size(66.dp, 84.dp).border(3.dp, ring, RoundedCornerShape(18.dp)).padding(5.dp).clip(RoundedCornerShape(13.dp)).background(StudioSurfaceHigh)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        behind()
        if (frame != null) {
            val aspect = (frame.width.toFloat() / frame.height).coerceIn(0.4f, 2.5f)
            val size = if (aspect < 56f / 74f) Modifier.fillMaxHeight(0.62f) else Modifier.fillMaxWidth(0.7f)
            Image(
                frame.asImageBitmap(), null, contentScale = ContentScale.Crop,
                modifier = size.aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 56f / 74f).shadow(4.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
            )
        }
    }
}
