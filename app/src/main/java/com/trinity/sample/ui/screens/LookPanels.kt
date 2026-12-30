package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.trinity.sample.ui.components.choiceWidth
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.TextPrimary
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Deblur
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.FilterGroup
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.domain.engine.ClipLooks
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.engine.LookPreview
import com.trinity.sample.ui.components.ChoiceGroup
import com.trinity.sample.ui.components.Dial
import com.trinity.sample.ui.components.DialPanel
import com.trinity.sample.ui.components.GroupedChoices
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addOwnFilter
import com.trinity.sample.ui.viewmodel.adjustColours
import com.trinity.sample.ui.viewmodel.deleteOwnFilter
import com.trinity.sample.ui.viewmodel.followWholeVideo
import com.trinity.sample.ui.viewmodel.lookOnlyForClip
import com.trinity.sample.ui.viewmodel.resetColours
import com.trinity.sample.ui.viewmodel.selectFilter
import com.trinity.sample.ui.viewmodel.setFilterIntensity

private val VioletLight = Color(0xFFB98CFF)

/** Filters or colours, for the whole video or for the clip on screen. */
@Composable
internal fun LookPanel(isColours: Boolean, state: StudioUiState, viewModel: StudioViewModel, position: State<Long>, frame: Bitmap?) {
    val clip by remember(state.project) { derivedStateOf { TimelineEditor.clipAt(state.project, position.value) } }
    // It opens for the clip if that has its own look, because then a change for the whole video is not what is seen.
    LaunchedEffect(Unit) { viewModel.lookOnlyForClip(clip?.look != null) }
    DisposableEffect(Unit) { onDispose { viewModel.lookOnlyForClip(false) } }
    val look = ClipLooks.of(state.project, clip?.id.takeIf { state.isLookForClip })
    Column {
        val scope: (@Composable () -> Unit)? = if (state.clips.size < 2) null else ({ LookScope(state.isLookForClip, viewModel::lookOnlyForClip) })
        if (isColours) AdjustPanel(look.adjustments, viewModel::adjustColours, viewModel::resetColours, scope) else {
            val assets = LocalContext.current.assets
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) viewModel.addOwnFilter(uri) }
            FiltersPanel(
                state.filters, look.filterId, look.filterIntensity, frame, { picture, filter -> LookPreview.render(assets, picture, filter) },
                viewModel::selectFilter, viewModel::setFilterIntensity,
                // Phones do not know the type of a .cube file.
                onAddOwn = { picker.launch(arrayOf("*/*")) }, onDeleteOwn = viewModel::deleteOwnFilter, scope = scope
            )
        }
        if (state.isLookForClip && clip?.look != null) ToolActionChip(
            Icons.Rounded.Refresh, stringResource(R.string.look_same_as_video), { viewModel.followWholeVideo() },
            Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).testTag("look_follow")
        )
    }
}

/** Shows what a change is for, and switches between the two. */
@Composable
internal fun LookScope(isForClip: Boolean, onChange: (Boolean) -> Unit) {
    val ink = if (isForClip) Ink else TextPrimary
    Row(
        Modifier.clip(CircleShape).background(if (isForClip) Color.White else Color.Transparent).border(1.5.dp, if (isForClip) Color.White else VioletLight, CircleShape)
            .toggleable(isForClip, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp).padding(start = 10.dp, end = 14.dp).testTag("look_scope"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Rounded.SwapHoriz, null, tint = if (isForClip) Ink else VioletLight, modifier = Modifier.size(22.dp))
        Text(
            stringResource(if (isForClip) R.string.look_this_clip else R.string.look_whole_video), style = MaterialTheme.typography.labelLarge, color = ink,
            maxLines = 1
        )
    }
}

internal val FilterGroup.title: Int
    get() = when (this) {
        FilterGroup.BRIGHT -> R.string.filters_bright
        FilterGroup.WARM -> R.string.filters_warm
        FilterGroup.COOL -> R.string.filters_cool
        FilterGroup.FILM -> R.string.filters_film
        FilterGroup.BOLD -> R.string.filters_bold
        FilterGroup.OWN -> R.string.filters_own
    }

/** Stands for the button that adds a filter, among the filters. */
private val AddOwn = FilterPreset(id = "add own", name = "", folderName = "", group = FilterGroup.OWN)

/** [frame] is a picture from the user's own video, so every choice shows its real result. */
@Composable
fun FiltersPanel(
    filters: List<FilterPreset>,
    selectedFilterId: String,
    intensity: Float,
    frame: Bitmap?,
    renderPreview: suspend (Bitmap, FilterPreset) -> Bitmap?,
    onSelectFilter: (String) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onAddOwn: (() -> Unit)? = null,
    onDeleteOwn: (FilterPreset) -> Unit = {},
    scope: (@Composable () -> Unit)? = null
) {
    val selected = filters.find { it.id == selectedFilterId }
    val names = FilterGroup.entries.associateWith { stringResource(it.title) }
    val groups = remember(filters, names, onAddOwn != null) {
        FilterGroup.entries.mapNotNull { group ->
            // "None" comes first, before the first group.
            val items = filters.filter { it.group == group || it.group == null && group == FilterGroup.entries.first() } +
                listOfNotNull(AddOwn.takeIf { group == FilterGroup.OWN && onAddOwn != null })
            if (items.isEmpty()) null else ChoiceGroup(names.getValue(group), items)
        }
    }
    var deleting by remember { mutableStateOf<FilterPreset?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        GroupedChoices(groups, selected, { it.id }, before = scope) { filter ->
            val tag = Modifier.testTag(if (filter === AddOwn) "filter_add" else "filter_card_${filter.id}")
            if (filter === AddOwn) PictureChoice(stringResource(R.string.filter_add_own), false, { onAddOwn?.invoke() }, tag, choiceWidth(), 100.dp) {
                Box(Modifier.fillMaxSize().padding(bottom = 30.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.FileOpen, null, tint = VioletLight, modifier = Modifier.size(32.dp))
                }
            } else {
                var picture by remember(filter.id, frame) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(filter.id, frame) {
                    if (frame != null) picture = if (filter.id == FilterPreset.NONE) frame else renderPreview(frame, filter)
                }
                PictureChoice(filter.name, filter.id == selectedFilterId, { onSelectFilter(filter.id) }, tag, choiceWidth(), 100.dp) {
                    picture?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                }
            }
        }
        if (selected != null && selected.id != FilterPreset.NONE) {
            StudioLabeledSlider(stringResource(R.string.filter_strength), intensity, 0f..1f, percent(intensity), VioletLight, onValueChange = onIntensityChange)
            if (selected.group == FilterGroup.OWN && onAddOwn != null) ToolActionChip(
                Icons.Rounded.DeleteOutline, stringResource(R.string.filter_delete), { deleting = selected },
                Modifier.align(Alignment.CenterHorizontally).testTag("filter_delete")
            )
        } else if (filters.size > 1) {
            PanelLabel(stringResource(R.string.filter_swipe), Modifier.padding(vertical = 12.dp))
        }
    }
    deleting?.let { filter ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_question, filter.name)) },
            text = { Text(stringResource(R.string.filter_delete_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteOwn(filter)
                    deleting = null
                }) { Text(stringResource(R.string.tool_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
fun AdjustPanel(
    adjustments: ColorAdjustments,
    onUpdate: ((ColorAdjustments) -> ColorAdjustments) -> Unit,
    onReset: () -> Unit,
    scope: (@Composable () -> Unit)? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        if (scope != null) Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            scope()
            if (!adjustments.isDefault) ToolActionChip(Icons.Rounded.Refresh, stringResource(R.string.reset), onReset)
        }
        DialPanel(
            listOf(
                Dial(stringResource(R.string.adjust_brightness), Icons.Rounded.LightMode, adjustments.brightness, -0.45f..0.45f, signed(adjustments.brightness * 100)) { v -> onUpdate { it.copy(brightness = v) } },
                Dial(stringResource(R.string.adjust_contrast), Icons.Rounded.Contrast, adjustments.contrast, 0.6f..1.6f, signed((adjustments.contrast - 1f) * 100), 1f) { v -> onUpdate { it.copy(contrast = v) } },
                Dial(stringResource(R.string.adjust_saturation), Icons.Rounded.Palette, adjustments.saturation, 0f..2f, signed((adjustments.saturation - 1f) * 100), 1f) { v -> onUpdate { it.copy(saturation = v) } },
                Dial(stringResource(R.string.adjust_warmth), Icons.Rounded.Thermostat, adjustments.warmth, -0.5f..0.5f, signed(adjustments.warmth * 100)) { v -> onUpdate { it.copy(warmth = v) } },
                Dial(stringResource(R.string.adjust_tint), Icons.Rounded.InvertColors, adjustments.tint, -0.5f..0.5f, signed(adjustments.tint * 100)) { v -> onUpdate { it.copy(tint = v) } },
                Dial(stringResource(R.string.adjust_highlights), Icons.Rounded.WbSunny, adjustments.highlights, -0.5f..0.5f, signed(adjustments.highlights * 100)) { v -> onUpdate { it.copy(highlights = v) } },
                Dial(stringResource(R.string.adjust_shadows), Icons.Rounded.NightsStay, adjustments.shadows, -0.5f..0.5f, signed(adjustments.shadows * 100)) { v -> onUpdate { it.copy(shadows = v) } },
                Dial(stringResource(R.string.adjust_fade), Icons.Rounded.BlurOn, adjustments.fade, 0f..1f, percent(adjustments.fade)) { v -> onUpdate { it.copy(fade = v) } },
                Dial(stringResource(R.string.adjust_vignette), Icons.Rounded.Vignette, adjustments.vignette, 0f..0.8f, percent(adjustments.vignette)) { v -> onUpdate { it.copy(vignette = v) } },
                Dial(stringResource(R.string.adjust_sharpen), Icons.Rounded.Deblur, adjustments.sharpen, 0f..1f, percent(adjustments.sharpen)) { v -> onUpdate { it.copy(sharpen = v) } }
            ),
            VioletLight, LocalEndGesture.current
        )
        if (scope == null && !adjustments.isDefault) ToolActionChip(Icons.Rounded.Refresh, stringResource(R.string.reset), onReset)
    }
}
