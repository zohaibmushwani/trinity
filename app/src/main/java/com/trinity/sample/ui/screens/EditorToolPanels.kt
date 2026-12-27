package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.ui.components.EffectPicture
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.components.labelRes
import com.trinity.sample.ui.components.useLabel
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import com.trinity.sample.ui.theme.VideoBlueContainer
import kotlin.math.abs
import kotlin.math.roundToInt

/** Speed of one clip. The rest of a clip's tools are in the bottom bar. */
@Composable
fun SpeedPanel(clip: MediaClip, onSetSpeed: (Float) -> Unit, onSetSpeedCurve: (SpeedCurvePreset) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        PanelLabel(stringResource(R.string.speed_even))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 3f, 4f).forEach { speed ->
                SelectablePill(
                    label = stringResource(R.string.speed_value, if (speed % 1f == 0f) "%.0f".format(speed) else speed.toString()),
                    selected = clip.speedCurve == SpeedCurvePreset.NONE && abs(clip.speed - speed) < 0.05f,
                    accent = VideoBlue,
                    onClick = { onSetSpeed(speed) }
                )
            }
        }
        PanelLabel(stringResource(R.string.speed_changing))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            SpeedCurvePreset.entries.filter { it != SpeedCurvePreset.NONE }.forEach { curve ->
                SelectablePill(
                    label = stringResource(curve.labelRes),
                    selected = clip.speedCurve == curve,
                    accent = VideoBlue,
                    onClick = { onSetSpeedCurve(curve) }
                )
            }
        }
    }
}

@Composable
internal fun PanelLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
fun CanvasPanel(
    config: CanvasConfig,
    onSetAspectRatio: (AspectRatioPreset) -> Unit,
    onSetScaleMode: (CanvasScaleMode) -> Unit,
    onSetBlurIntensity: (Float) -> Unit,
    onSetBackground: (String, String?) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                val selected = config.aspectRatio == preset
                val ink = if (selected) VideoBlue else TextPrimary
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) VideoBlueContainer else StudioSurfaceHigh)
                        .border(2.dp, if (selected) VideoBlue else Color.Transparent, RoundedCornerShape(14.dp))
                        .selectable(selected = selected, role = Role.RadioButton) { onSetAspectRatio(preset) }
                        .widthIn(min = 76.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("canvas_ratio_${preset.name.lowercase()}")
                ) {
                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                        val ratio = preset.ratio
                        if (ratio == null) Icon(StudioIcons.Clip, null, tint = ink, modifier = Modifier.size(26.dp))
                        else Box(Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f).border(2.dp, ink, RoundedCornerShape(4.dp)))
                    }
                    Text(stringResource(preset.useLabel), style = MaterialTheme.typography.labelMedium, color = ink)
                    Text(preset.ratio?.let { preset.label }.orEmpty(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            CanvasScaleMode.entries.forEach { mode ->
                val selected = config.scaleMode == mode
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) VideoBlueContainer else StudioSurfaceHigh)
                        .border(2.dp, if (selected) VideoBlue else Color.Transparent, RoundedCornerShape(12.dp))
                        .selectable(selected = selected, role = Role.RadioButton) { onSetScaleMode(mode) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 14.dp)
                        .testTag("canvas_mode_${mode.name.lowercase()}")
                ) {
                    Text(stringResource(mode.labelRes), style = MaterialTheme.typography.labelMedium, color = if (selected) VideoBlue else TextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (config.scaleMode == CanvasScaleMode.BLUR_BG) {
            StudioLabeledSlider(
                label = stringResource(R.string.blur_amount),
                value = config.blurIntensity,
                range = 0.1f..1.0f,
                displayValue = "${(config.blurIntensity * 100).toInt()}%",
                accent = VideoBlue,
                onValueChange = onSetBlurIntensity
            )
        } else if (config.scaleMode == CanvasScaleMode.FIT) {
            val swatches = listOf(
                Triple("#08090C", null, R.string.colour_black),
                Triple("#161A2B", "#08090C", R.string.colour_slate),
                Triple("#2A1320", "#0C0A14", R.string.colour_rose),
                Triple("#0E2A2B", "#08090C", R.string.colour_teal),
                Triple("#FFFFFF", null, R.string.colour_white),
                Triple("#F7D488", "#F48FB1", R.string.colour_glow)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)
            ) {
                swatches.forEach { (top, bottom, name) ->
                    val topColor = parseHexColor(top)
                    val bottomColor = bottom?.let { parseHexColor(it) } ?: topColor
                    val selected = config.backgroundColorHex.equals(top, true) && config.gradientEndHex == bottom
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                                .border(if (selected) 3.dp else 1.dp, if (selected) VideoBlue else StudioOutline, CircleShape)
                                .clickable { onSetBackground(top, bottom) }
                        )
                        Text(stringResource(name), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }
        }
    }
}

/** [frame] is a picture from the user's own video, so every choice shows its real result. */
@Composable
fun FiltersPanel(
    filters: List<FilterPreset>,
    selectedFilterId: String,
    intensity: Float,
    frame: Bitmap?,
    renderPreview: suspend (Bitmap, FilterPreset) -> Bitmap?,
    onSelectFilter: (String) -> Unit,
    onIntensityChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        LazyRow(
            state = rememberLazyListState(filters.indexOfFirst { it.id == selectedFilterId }.minus(1).coerceAtLeast(0)),
            horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            items(filters, key = { it.id }) { filter ->
                val isNone = filter.id == "original"
                var picture by remember(filter.id, frame) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(filter.id, frame) {
                    if (frame != null) picture = if (isNone) frame else renderPreview(frame, filter)
                }
                PictureChoice(
                    label = if (isNone) stringResource(R.string.filter_none) else filter.name, selected = filter.id == selectedFilterId,
                    onClick = { onSelectFilter(filter.id) }, modifier = Modifier.testTag("filter_card_${filter.id}")
                ) {
                    picture?.let {
                        Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
        if (selectedFilterId != "original") {
            StudioLabeledSlider(
                stringResource(R.string.filter_strength), intensity, 0f..1f,
                stringResource(R.string.percent, (intensity * 100).toInt()), VideoBlue, onValueChange = onIntensityChange
            )
        }
    }
}

@Composable
fun EffectsPanel(
    effects: List<EffectPreset>,
    appliedCount: Int,
    frame: Bitmap?,
    onApplyEffect: (EffectPreset) -> Unit,
    onClearEffects: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(effects, key = { it.id }) { fx ->
                PictureChoice(fx.name, selected = false, onClick = { onApplyEffect(fx) }, modifier = Modifier.testTag("effect_card_${fx.id}")) {
                    EffectPicture(fx.effectType, frame?.asImageBitmap(), Modifier.fillMaxSize())
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp)
        ) {
            Text(stringResource(R.string.effects_hint), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
            if (appliedCount > 0) ToolActionChip(Icons.Outlined.DeleteOutline, stringResource(R.string.effects_clear), onClearEffects, tint = DangerRed)
        }
    }
}

@Composable
fun AdjustPanel(
    adjustments: ColorAdjustments,
    onUpdate: ((ColorAdjustments) -> ColorAdjustments) -> Unit,
    onReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        StudioLabeledSlider(stringResource(R.string.adjust_brightness), adjustments.brightness, -0.45f..0.45f, signed(adjustments.brightness * 100), VideoBlue) { v -> onUpdate { it.copy(brightness = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_contrast), adjustments.contrast, 0.6f..1.6f, signed((adjustments.contrast - 1f) * 100), VideoBlue, neutral = 1f) { v -> onUpdate { it.copy(contrast = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_saturation), adjustments.saturation, 0f..2f, signed((adjustments.saturation - 1f) * 100), VideoBlue, neutral = 1f) { v -> onUpdate { it.copy(saturation = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_warmth), adjustments.warmth, -0.5f..0.5f, signed(adjustments.warmth * 100), VideoBlue) { v -> onUpdate { it.copy(warmth = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_vignette), adjustments.vignette, 0f..0.8f, "${(adjustments.vignette * 100).toInt()}%", VideoBlue) { v -> onUpdate { it.copy(vignette = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_sharpen), adjustments.sharpen, 0f..1f, "${(adjustments.sharpen * 100).toInt()}%", VideoBlue) { v -> onUpdate { it.copy(sharpen = v) } }
        Box(Modifier.padding(horizontal = 16.dp)) { ToolActionChip(Icons.Outlined.Refresh, stringResource(R.string.reset), onReset) }
    }
}

/** "+12", "-5" or a plain "0". */
fun signed(value: Float, unit: String = ""): String = value.roundToInt().let { if (it > 0) "+$it$unit" else "$it$unit" }

/** The last call of a drag on a slider goes through this, so that one drag is one undo step. */
val LocalEndGesture = staticCompositionLocalOf { {} }

@Composable
fun StudioLabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    accent: Color,
    neutral: Float = 0f,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary, modifier = Modifier.width(92.dp))
        StudioSlider(value, range, accent, label, onValueChange, LocalEndGesture.current, Modifier.weight(1f), neutral)
        Text(
            displayValue, style = MaterialTheme.typography.labelMedium, color = TextSecondary, textAlign = TextAlign.End, maxLines = 1,
            modifier = Modifier.widthIn(min = 52.dp)
        )
    }
}

@Composable
fun ToolActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = TextPrimary,
    testTag: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
    }
}

@Composable
fun SelectablePill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent else StudioSurfaceHigh)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else TextPrimary, maxLines = 1)
    }
}

internal fun parseHexColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF08090C)
    }
}
