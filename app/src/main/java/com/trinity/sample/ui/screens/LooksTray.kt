package com.trinity.sample.ui.screens

import android.content.res.AssetManager
import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FaceStage
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.camera.LiveLooks
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.FilterGroup
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.engine.LookPreview
import com.trinity.sample.engine.TileMaker
import com.trinity.sample.ui.components.ChoiceGroup
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.GroupedChoices
import com.trinity.sample.ui.components.MovingPicture
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.choiceWidth
import com.trinity.sample.ui.components.rememberTileMaker
import com.trinity.sample.ui.theme.EffectViolet
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.StudioBackground

/** What can be drawn on faces: how, and the tab in the tray where it is chosen. */
class FaceTools(
    val newStage: () -> FaceStage,
    /** The second value is a picture of what the camera sees, the third true while recording, when there is little room. */
    val tab: @Composable (look: FaceLook, picture: Bitmap?, isSmall: Boolean, onChange: (FaceLook) -> Unit) -> Unit
)

internal enum class LooksTab(val title: Int) { FILTERS(R.string.label_filters), EFFECTS(R.string.camera_effects), FACES(R.string.camera_faces), BACKDROP(R.string.camera_backdrop) }

/**
 * All that changes the live picture, in one place at the bottom of it. [picture] is what the camera sees, without a look,
 * so every choice shows itself on it. [isSmall] is for while recording.
 */
@Composable
internal fun LooksTray(
    look: LiveLook, filters: List<FilterPreset>, effects: List<EffectPreset>, faces: FaceTools?, picture: Bitmap?, isSmall: Boolean,
    onChange: ((LiveLook) -> LiveLook) -> Unit, onDone: () -> Unit, tab: LooksTab, onTab: (LooksTab) -> Unit, modifier: Modifier = Modifier,
    backdrops: BackdropTools? = null
) {
    val tabs = LooksTab.entries.filter { (it != LooksTab.FACES || faces != null) && (it != LooksTab.BACKDROP || backdrops != null) }
    val shape = if (isSmall) RoundedCornerShape(24.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(StudioBackground.copy(alpha = if (isSmall) 0.55f else 0.82f))
            // A tap beside a choice must not reach the picture.
            .pointerInput(Unit) { detectTapGestures {} }
            .testTag("looks_tray")
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Tabs(tabs.map { stringResource(it.title) }, tabs.indexOf(tab).coerceAtLeast(0), { onTab(tabs[it]) }, Modifier.weight(1f).testTag("looks_tabs"), isTight = tabs.size > 3)
            GlassButton(Icons.Rounded.Check, stringResource(R.string.camera_looks_done), onDone, Modifier.testTag("looks_done"))
        }
        when (tab) {
            LooksTab.FILTERS -> {
                FilterRow(look, filters, picture, isSmall) { filter -> onChange { LiveLooks.choose(it, filter) } }
                if (look.hasFilter) Strength(R.string.filter_strength, look.filterStrength, isSmall) { v -> onChange { it.copy(filterStrength = v) } }
            }
            LooksTab.EFFECTS -> {
                EffectRow(look, effects, picture, isSmall) { type -> onChange { LiveLooks.choose(it, type) } }
                if (look.effect.hasStrength) Strength(R.string.effect_strength, look.effectStrength, isSmall) { v -> onChange { it.copy(effectStrength = v) } }
            }
            LooksTab.FACES -> faces?.tab?.invoke(look.faces, picture, isSmall) { changed -> onChange { it.copy(faces = changed) } }
            LooksTab.BACKDROP -> if (backdrops != null) BackdropPanel(look.backdrop, backdrops, picture, isSmall) { change -> onChange { it.copy(backdrop = change(it.backdrop)) } }
        }
        Box(Modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun Strength(label: Int, value: Float, isSmall: Boolean, onChange: (Float) -> Unit) {
    if (!isSmall) StudioLabeledSlider(stringResource(label), value, 0f..1f, percent(value), EffectViolet, onValueChange = onChange)
    else Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StudioSlider(value, 0f..1f, EffectViolet, stringResource(label), onChange, {}, Modifier.weight(1f))
        Text(percent(value), style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun FilterRow(look: LiveLook, filters: List<FilterPreset>, picture: Bitmap?, isSmall: Boolean, onChoose: (FilterPreset) -> Unit) {
    val assets = LocalContext.current.assets
    val names = FilterGroup.entries.associateWith { stringResource(it.title) }
    val groups = remember(filters, names) {
        FilterGroup.entries.mapIndexedNotNull { i, group ->
            // "None" is the first of all.
            val items = filters.filter { it.group == group || it.group == null && i == 0 }.sortedBy { it.id != FilterPreset.NONE }
            if (items.isEmpty()) null else ChoiceGroup(names.getValue(group), items)
        }
    }
    val chosen = filters.find { it.id == look.filterId } ?: filters.find { it.id == FilterPreset.NONE }
    Choices(groups, chosen, { it.id }, isSmall) { filter ->
        FilterChoice(filter, filter.id == chosen?.id, picture, assets, isSmall) { onChoose(filter) }
    }
}

@Composable
private fun FilterChoice(filter: FilterPreset, isChosen: Boolean, picture: Bitmap?, assets: AssetManager, isSmall: Boolean, onClick: () -> Unit) {
    var shown by remember(filter.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(filter.id, picture) {
        if (picture != null) shown = if (filter.id == FilterPreset.NONE) picture else LookPreview.render(assets, picture, filter)
    }
    PictureChoice(filter.name, isChosen, onClick, Modifier.testTag("live_filter_${filter.id}"), choiceWidth(), tileHeight(isSmall)) {
        shown?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            ?: Box(Modifier.fillMaxSize().background(Fill.Slate))
    }
}

/** Stands for no effect, before the others. */
private val NoEffect = EffectPreset(0, "", "", "", "")

@Composable
private fun EffectRow(look: LiveLook, effects: List<EffectPreset>, picture: Bitmap?, isSmall: Boolean, onChoose: (GlEffectType) -> Unit) {
    val names = EffectGroup.entries.map { stringResource(it.title) }
    val groups = remember(effects, names) {
        EffectGroup.entries.mapIndexed { i, group ->
            val items = group.types.mapNotNull { type -> effects.find { it.effectType == type } }
            ChoiceGroup(names[i], if (i == 0) listOf(NoEffect) + items else items)
        }.filter { it.items.isNotEmpty() }
    }
    val phase = rememberInfiniteTransition(label = "looks").animateFloat(
        0f, 1f, infiniteRepeatable(tween(TileMaker.EFFECT_MS, easing = LinearEasing)), label = "phase"
    )
    val tiles = rememberTileMaker()
    Choices(groups, groups.flatMap { it.items }.find { it.effectType == look.effect }, { it.id }, isSmall) { effect ->
        val isNone = effect === NoEffect
        PictureChoice(
            if (isNone) stringResource(R.string.camera_none) else effect.name, effect.effectType == look.effect, { onChoose(effect.effectType) },
            Modifier.testTag("live_effect_${effect.id}"), choiceWidth(), tileHeight(isSmall)
        ) {
            if (picture == null) Box(Modifier.fillMaxSize().background(Fill.Slate))
            MovingPicture(picture, effect.id to picture, Modifier.fillMaxSize(), { phase.value }) {
                if (picture == null || isNone) null else tiles.effect(effect.effectType, picture)
            }
        }
    }
}

private fun tileHeight(isSmall: Boolean) = if (isSmall) 72.dp else 100.dp

/** With the names of the groups when there is room, and only the row while recording. */
@Composable
private fun <T> Choices(groups: List<ChoiceGroup<T>>, chosen: T?, key: (T) -> Any, isSmall: Boolean, item: @Composable (T) -> Unit) {
    if (groups.isEmpty()) return
    if (!isSmall) {
        GroupedChoices(groups, chosen, key, item = item)
        return
    }
    val all = remember(groups) { groups.flatMap { it.items } }
    val at = all.indexOfFirst { chosen != null && key(it) == key(chosen) }
    val list = rememberLazyListState((at - 1).coerceAtLeast(0))
    LaunchedEffect(at) { if (at >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == at }) list.animateScrollToItem((at - 1).coerceAtLeast(0)) }
    LazyRow(Modifier.heightIn(min = 72.dp), list, horizontalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
        items(all, key = key) { item(it) }
    }
}
