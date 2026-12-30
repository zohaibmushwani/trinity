package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.camera.BackdropLook
import com.trinity.sample.camera.BackdropStatus
import com.trinity.sample.camera.Backdrops
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.SpeedSea
import com.trinity.sample.ui.theme.TextPrimary
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What is behind the person in the live camera. Each choice shows the person from [picture] in front of it. [isSmall] is for
 * while recording; the photo picker, which would end the recording, stays closed then.
 */
@Composable
internal fun BackdropPanel(
    look: BackdropLook, tools: BackdropTools, picture: Bitmap?, isSmall: Boolean, onChange: ((BackdropLook) -> BackdropLook) -> Unit
) {
    val status by tools.status.collectAsStateWithLifecycle(BackdropStatus.OFF)
    val scope = rememberCoroutineScope()
    var isUnreadable by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = tools.keepPhoto(uri)
            isUnreadable = path == null
            if (path != null) onChange { it.copy(id = BackdropLook.PHOTO, photo = path) }
        }
    }
    val person by produceState<ImageBitmap?>(null, picture) { value = picture?.let { tools.cutOut(it) }?.asImageBitmap() }

    fun choose(id: String?) {
        isUnreadable = false
        when {
            id != BackdropLook.PHOTO || look.photo != null && look.id != id -> onChange { it.copy(id = id) }
            !isSmall -> picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Hint(if (isUnreadable) R.string.backdrop_photo_gone else hintOf(status).takeIf { look.isOn })
        val choices = remember(isSmall, look.photo != null) {
            listOf(null, BackdropLook.BLUR) + listOfNotNull(BackdropLook.PHOTO.takeIf { !isSmall || look.photo != null }) + Backdrops.all.map { it.id }
        }
        val at = choices.indexOf(look.id).coerceAtLeast(0)
        val list = rememberLazyListState((at - 1).coerceAtLeast(0))
        LaunchedEffect(at) { if (list.layoutInfo.visibleItemsInfo.none { it.index == at }) list.animateScrollToItem((at - 1).coerceAtLeast(0)) }
        val wide = 88.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
        LazyRow(
            Modifier.fillMaxWidth().selectableGroup().testTag("backdrop_choices"), list,
            contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(choices, key = { it ?: "none" }) { id ->
                val name = when (id) {
                    null -> R.string.backdrop_none
                    BackdropLook.BLUR -> R.string.backdrop_blur
                    BackdropLook.PHOTO -> if (look.id == id && !isSmall) R.string.backdrop_photo_change else R.string.backdrop_photo
                    else -> Backdrops.find(id)!!.label
                }
                PictureChoice(
                    stringResource(name), id == look.id, { choose(id) }, Modifier.testTag("backdrop_${id ?: "none"}"), wide, if (isSmall) 72.dp else 108.dp
                ) {
                    when (id) {
                        null -> Whole(remember(picture) { picture?.asImageBitmap() })
                        BackdropLook.PHOTO -> if (look.photo == null) AddPhoto() else Place("photo ${look.photo}", person) { w, h -> Backdrops.photo(look.photo, w, h) }
                        BackdropLook.BLUR -> {
                            Whole(remember(picture) { picture?.let(::outOfFocus)?.asImageBitmap() })
                            person?.let { Whole(it) }
                        }
                        else -> Place(id, person) { w, h -> Backdrops.find(id)?.paint(w, h) }
                    }
                }
            }
        }
        if (look.id == BackdropLook.BLUR) {
            fun change(value: Float) = onChange { it.copy(blur = value) }
            if (!isSmall) StudioLabeledSlider(stringResource(R.string.backdrop_strength), look.blur, 0f..1f, percent(look.blur), SpeedSea, onValueChange = ::change)
            else Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioSlider(look.blur, 0f..1f, SpeedSea, stringResource(R.string.backdrop_strength), ::change, {}, Modifier.weight(1f))
                Text(percent(look.blur), style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

@StringRes
private fun hintOf(status: BackdropStatus): Int? = when (status) {
    BackdropStatus.GETTING_READY -> R.string.backdrop_getting_ready
    BackdropStatus.NOBODY -> R.string.backdrop_nobody
    BackdropStatus.PHOTO_GONE -> R.string.backdrop_photo_gone
    BackdropStatus.NOT_ON_THIS_PHONE -> R.string.backdrop_not_here
    BackdropStatus.OFF, BackdropStatus.PERSON -> null
}

/** It opens upward, so that nothing moves away under a finger. */
@Composable
private fun Hint(@StringRes message: Int?) {
    // Keeps its words while it closes.
    val shown = remember { intArrayOf(R.string.backdrop_nobody) }
    if (message != null) shown[0] = message
    AnimatedVisibility(message != null) {
        Text(
            stringResource(shown[0]), style = MaterialTheme.typography.titleSmall, color = TextPrimary, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }.testTag("backdrop_hint")
        )
    }
}

/** Heads are in the upper half, and the name of the choice is at the bottom. */
private val NearTheTop = BiasAlignment(0f, -0.75f)

@Composable
private fun Whole(picture: ImageBitmap?) {
    if (picture == null) Box(Modifier.fillMaxSize().background(Fill.Slate))
    else Image(picture, null, Modifier.fillMaxSize(), alignment = NearTheTop, contentScale = ContentScale.Crop)
}

@Composable
private fun Place(key: String, person: ImageBitmap?, paint: (Int, Int) -> Bitmap?) {
    val place by produceState(SmallPlaces.made[key], key) {
        if (value == null) value = withContext(Dispatchers.Default) { runCatching { paint(SmallPlaces.WIDE, SmallPlaces.HIGH) }.getOrNull()?.asImageBitmap()?.also { SmallPlaces.made[key] = it } }
    }
    Whole(place)
    if (person != null) Whole(person)
}

@Composable
private fun AddPhoto() = Box(Modifier.fillMaxSize().background(Fill.Sea).padding(bottom = 26.dp), contentAlignment = Alignment.Center) {
    Icon(Icons.Rounded.AddPhotoAlternate, null, tint = Color.White, modifier = Modifier.size(30.dp))
}

/** Made very small and large again in steps, without which the large pixels would show. */
private fun outOfFocus(picture: Bitmap): Bitmap = listOf(2, 4, 8, 16, 8, 4, 2, 1).fold(picture) { last, part ->
    Bitmap.createScaledBitmap(last, (picture.width / part).coerceAtLeast(1), (picture.height / part).coerceAtLeast(1), true)
}

/** Painted once. */
private object SmallPlaces {
    const val WIDE = 240
    const val HIGH = 320
    val made = ConcurrentHashMap<String, ImageBitmap>()
}
