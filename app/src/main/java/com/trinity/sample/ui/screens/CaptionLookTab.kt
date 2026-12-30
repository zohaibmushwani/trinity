package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.domain.engine.CaptionLook
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import kotlin.math.abs

private val CaptionLook.label: Int
    get() = when (this) {
        CaptionLook.CLASSIC -> R.string.captions_look_classic
        CaptionLook.BOLD -> R.string.captions_look_bold
        CaptionLook.SUNNY -> R.string.captions_look_sunny
        CaptionLook.BOX -> R.string.captions_look_box
        CaptionLook.PAPER -> R.string.captions_look_paper
        CaptionLook.GLOW -> R.string.captions_look_glow
        CaptionLook.NEON -> R.string.captions_look_neon
        CaptionLook.SHADOW -> R.string.captions_look_shadow
        CaptionLook.SUNSET -> R.string.captions_look_sunset
        CaptionLook.POP -> R.string.captions_look_pop
    }

/** Low, middle and high on the picture. */
private val Places = listOf(0.86f, 0.5f, 0.14f)

/** One look and one place for all captions. */
@Composable
internal fun CaptionLookTab(style: CaptionStyle, frame: Bitmap?, calls: CaptionCalls) {
    val end = LocalEndGesture.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val chosen = CaptionLook.of(style)
        val row = rememberLazyListState(((chosen?.ordinal ?: 0) - 1).coerceAtLeast(0))
        LazyRow(state = row, horizontalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(CaptionLook.entries) { look ->
                PictureChoice(
                    stringResource(look.label), look == chosen, { calls.setStyle(look::applyTo) },
                    Modifier.testTag("caption_look_${look.name.lowercase()}"), width = 104.dp, height = 100.dp
                ) { LookSample(look, style.wordHex != null, frame) }
            }
        }
        val isLit = style.wordHex != null
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(isLit, role = Role.Switch) { on ->
                calls.setStyle { it.copy(wordHex = if (on) (CaptionLook.of(it) ?: CaptionLook.CLASSIC).wordHex else null) }
            }.padding(horizontal = 20.dp).testTag("caption_word_light"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.captions_words_light), style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
            Switch(isLit, null)
        }
        StudioLabeledSlider(stringResource(R.string.captions_size), style.size, 0.6f..2f, percent(style.size), TextPlum, neutral = 1f) { size ->
            calls.dragStyle("size") { it.copy(size = size) }
        }
        Tabs(
            listOf(stringResource(R.string.captions_low), stringResource(R.string.captions_middle), stringResource(R.string.captions_high)),
            Places.indexOfFirst { abs(it - style.positionY) < 0.005f },
            { place ->
                end()
                calls.setStyle { it.copy(positionY = Places[place]) }
            },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        // Further right is higher on the picture.
        StudioLabeledSlider(
            stringResource(R.string.captions_height), 1f - style.positionY, 0.08f..0.92f, percent(1f - style.positionY), TextPlum, neutral = 0.08f
        ) { height -> calls.dragStyle("place") { it.copy(positionY = 1f - height) } }
    }
}

/** The look on the user's own picture, drawn by the same painter as the video. */
@Composable
private fun LookSample(look: CaptionLook, isWordLit: Boolean, frame: Bitmap?) {
    val words = stringResource(R.string.captions_sample)
    val sample = remember(look, isWordLit, words) {
        OverlayPainter.paint(
            Picture.Text(
                words, TextStylePreset.SUBTITLE, look.colorHex, 0.14f, look.look,
                word = if (isWordLit) 1 else -1, wordColor = if (isWordLit) look.wordHex else null
            ), 720, 720
        ).asImageBitmap()
    }
    if (frame != null) Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    else Box(Modifier.fillMaxSize().background(Fill.Slate))
    Box(Modifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, bottom = 24.dp), contentAlignment = Alignment.Center) {
        Image(sample, null, contentScale = ContentScale.Inside, modifier = Modifier.fillMaxSize())
    }
}
