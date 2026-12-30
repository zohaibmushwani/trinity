package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.camera.FaceEffect
import com.trinity.sample.camera.FaceEffects
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FacePicture
import com.trinity.sample.camera.FaceStatus
import com.trinity.sample.camera.Makeup
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What can be put on a face in the live camera, for the bottom of the record screen: stickers, makeup and smoother or
 * lighter skin, which can all be worn together. The camera itself shows the result, so the choices are small; [isSmall]
 * makes them lower still. [status] comes from the face stage; a line above the choices says when it sees no face.
 */
@Composable
fun FaceEffectsPanel(look: FaceLook, status: FaceStatus, onChange: (FaceLook) -> Unit, modifier: Modifier = Modifier, isSmall: Boolean = false) {
    var tab by rememberSaveable { mutableIntStateOf(STICKERS) }
    Column(modifier.fillMaxWidth()) {
        FaceHint(look, status)
        Tabs(
            listOf(stringResource(R.string.face_tab_stickers), stringResource(R.string.face_tab_makeup), stringResource(R.string.face_tab_beauty)),
            tab, { tab = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).testTag("face_tabs")
        )
        when (tab) {
            STICKERS -> Choices(remember { stickers() }, look.effectId, isSmall) {
                onChange(look.copy(effectId = it))
            }
            MAKEUP -> {
                Choices(remember { makeups() }, look.makeupId, isSmall) {
                    onChange(look.copy(makeupId = it))
                }
                if (look.makeupId != null) Amount(R.string.makeup_strength, look.makeupStrength, "makeup_strength") { onChange(look.copy(makeupStrength = it)) }
            }
            else -> {
                Amount(R.string.face_smooth, look.smooth, "face_smooth") { onChange(look.copy(smooth = it)) }
                Amount(R.string.face_bright, look.bright, "face_bright") { onChange(look.copy(bright = it)) }
            }
        }
    }
}

private const val STICKERS = 0
private const val MAKEUP = 1

/**
 * Something to wear, or nothing when [id] is null. [draw] makes its small picture, wide and high in pixels, and [cut] says
 * which part of it a low choice shows.
 */
private class Choice(val id: String?, @param:StringRes val label: Int, val key: String, val cut: Alignment, val draw: (Int, Int) -> Bitmap)

private fun stickers() = (listOf<FaceEffect?>(null) + FaceEffects.all).map {
    Choice(it?.id, it?.label ?: R.string.face_none, "sticker ${it?.id}", Alignment.Center) { w, h -> FacePicture.choice(it, w, h) }
}

/** Lips are at the bottom. */
private fun makeups() = (listOf<Makeup?>(null) + Makeup.all).map {
    Choice(it?.id, it?.label ?: R.string.face_none, "makeup ${it?.id}", Alignment.BottomCenter) { w, h -> FacePicture.choice(it, w, h) }
}

@Composable
private fun Choices(choices: List<Choice>, chosen: String?, isSmall: Boolean, onChoose: (String?) -> Unit) {
    val selected = choices.indexOfFirst { it.id == chosen }.coerceAtLeast(0)
    val scroll = rememberLazyListState((selected - 1).coerceAtLeast(0))
    // Large text gets wider choices, so that a name is not broken.
    val wide = 92.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    LazyRow(
        Modifier.fillMaxWidth().selectableGroup().testTag("face_choices"), scroll,
        contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(choices, key = { _, choice -> choice.key }) { i, choice ->
            PictureChoice(
                stringResource(choice.label), i == selected, { onChoose(choice.id) },
                Modifier.testTag("face_${choice.id ?: "none"}"), width = wide, height = if (isSmall) 72.dp else 108.dp
            ) { ChoicePicture(choice) }
        }
    }
}

@Composable
private fun Amount(@StringRes name: Int, value: Float, tag: String, onChange: (Float) -> Unit) {
    val label = stringResource(name)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            label, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(100.dp)
        )
        StudioSlider(value, 0f..1f, TextPlum, label, onChange, {}, Modifier.weight(1f).testTag(tag))
        Text(
            stringResource(R.string.face_percent, (value * 100).roundToInt()), style = MaterialTheme.typography.labelLarge,
            color = TextSecondary, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.widthIn(min = 44.dp)
        )
    }
}

/** It opens upward, so that nothing moves away under a finger. */
@Composable
private fun FaceHint(look: FaceLook, status: FaceStatus) {
    val message = if (look.isOn) hintOf(status) else null
    // Keeps its words while it closes.
    val shown = remember { intArrayOf(R.string.face_show) }
    if (message != null) shown[0] = message
    AnimatedVisibility(message != null) {
        Text(
            stringResource(shown[0]), style = MaterialTheme.typography.titleSmall, color = TextPrimary, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }.testTag("face_hint")
        )
    }
}

@StringRes
private fun hintOf(status: FaceStatus): Int? = when (status) {
    FaceStatus.NO_FACE -> R.string.face_show
    FaceStatus.GETTING_READY -> R.string.face_getting_ready
    FaceStatus.NOT_ON_THIS_PHONE -> R.string.face_not_here
    FaceStatus.OFF, FaceStatus.FACE -> null
}

@Composable
private fun ChoicePicture(choice: Choice) {
    val picture by produceState(ChoicePictures.made[choice.key], choice.key) {
        if (value == null) value = withContext(Dispatchers.Default) { ChoicePictures.make(choice) }
    }
    picture?.let { Image(it, null, Modifier.fillMaxSize(), alignment = choice.cut, contentScale = ContentScale.Crop) }
}

/** Drawn once, because fur and petals take a moment. */
private object ChoicePictures {
    private const val CHOICE_WIDE = 246
    private const val CHOICE_HIGH = 294
    val made = ConcurrentHashMap<String, ImageBitmap>()

    fun make(choice: Choice): ImageBitmap = choice.draw(CHOICE_WIDE, CHOICE_HIGH).asImageBitmap().also { made[choice.key] = it }
}
