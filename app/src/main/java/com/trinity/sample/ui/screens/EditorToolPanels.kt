package com.trinity.sample.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.ui.components.labelRes
import com.trinity.sample.ui.components.useLabel
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs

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
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                val selected = config.aspectRatio == preset
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) VideoBlue.copy(alpha = 0.2f) else StudioSurfaceHigh)
                        .border(1.dp, if (selected) VideoBlue else StudioOutline, RoundedCornerShape(12.dp))
                        .clickable { onSetAspectRatio(preset) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("canvas_ratio_${preset.name.lowercase()}")
                ) {
                    Text(if (preset == AspectRatioPreset.ORIGINAL) stringResource(preset.useLabel) else preset.label, style = MaterialTheme.typography.labelLarge, color = if (selected) VideoBlue else TextPrimary)
                    if (preset != AspectRatioPreset.ORIGINAL) Text(stringResource(preset.useLabel), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        ) {
            CanvasScaleMode.entries.forEach { mode ->
                val selected = config.scaleMode == mode
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) VideoBlue.copy(alpha = 0.22f) else StudioSurfaceHigh)
                        .border(1.dp, if (selected) VideoBlue else StudioOutline, RoundedCornerShape(12.dp))
                        .clickable { onSetScaleMode(mode) }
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

@Composable
fun FiltersPanel(
    filters: List<FilterPreset>,
    selectedFilterId: String,
    intensity: Float,
    onSelectFilter: (String) -> Unit,
    onIntensityChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        if (selectedFilterId != "original") {
            StudioLabeledSlider(stringResource(R.string.filter_strength), intensity, 0f..1f, "${(intensity * 100).toInt()}%", VideoBlue, onIntensityChange)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)
        ) {
            filters.forEach { filter ->
                val selected = filter.id == selectedFilterId
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.width(68.dp).clickable { onSelectFilter(filter.id) }.testTag("filter_card_${filter.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioSurfaceBright)
                            .border(2.dp, if (selected) VideoBlue else StudioOutline, RoundedCornerShape(14.dp))
                    ) {
                        if (filter.thumbnailAssetPath != null) {
                            AsyncImage(
                                model = filter.thumbnailAssetPath,
                                contentDescription = filter.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(stringResource(R.string.filter_none), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        if (selected) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp).background(VideoBlue, CircleShape)) {
                                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Text(filter.name, style = MaterialTheme.typography.labelSmall, color = if (selected) VideoBlue else TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun EffectsPanel(
    effects: List<EffectPreset>,
    appliedCount: Int,
    onApplyEffect: (EffectPreset) -> Unit,
    onClearEffects: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
        ) {
            Text(stringResource(R.string.effects_hint), style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f))
            if (appliedCount > 0) {
                SelectablePill(stringResource(R.string.effects_clear), false, VideoBlue, onClearEffects)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)
        ) {
            effects.forEach { fx ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.width(72.dp).clickable { onApplyEffect(fx) }.testTag("effect_card_${fx.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(fx.accentColor.copy(alpha = 0.48f), StudioSurfaceHigh)))
                            .border(1.dp, fx.accentColor.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                                    }
                    }
                    Text(fx.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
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
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onReset).heightIn(min = 48.dp).padding(horizontal = 8.dp)
            ) {
                Icon(Icons.Outlined.Refresh, null, tint = VideoBlue, modifier = Modifier.size(14.dp))
                Text(stringResource(R.string.reset), style = MaterialTheme.typography.labelSmall, color = VideoBlue)
            }
        }
        StudioLabeledSlider(stringResource(R.string.adjust_brightness), adjustments.brightness, -0.45f..0.45f, "%+.0f".format(adjustments.brightness * 100), VideoBlue) { v -> onUpdate { it.copy(brightness = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_contrast), adjustments.contrast, 0.6f..1.6f, "%.2f".format(adjustments.contrast), VideoBlue) { v -> onUpdate { it.copy(contrast = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_saturation), adjustments.saturation, 0f..2f, "%.2f".format(adjustments.saturation), VideoBlue) { v -> onUpdate { it.copy(saturation = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_warmth), adjustments.warmth, -0.5f..0.5f, "%+.0f".format(adjustments.warmth * 100), VideoBlue) { v -> onUpdate { it.copy(warmth = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_vignette), adjustments.vignette, 0f..0.8f, "${(adjustments.vignette * 100).toInt()}%", VideoBlue) { v -> onUpdate { it.copy(vignette = v) } }
        StudioLabeledSlider(stringResource(R.string.adjust_sharpen), adjustments.sharpen, 0f..1f, "${(adjustments.sharpen * 100).toInt()}%", VideoBlue) { v -> onUpdate { it.copy(sharpen = v) } }
    }
}

/** The last call of a drag on a slider goes through this, so that one drag is one undo step. */
val LocalEndGesture = staticCompositionLocalOf { {} }

@Composable
fun StudioLabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary, modifier = Modifier.width(92.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = LocalEndGesture.current,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = StudioSurfaceBright),
            modifier = Modifier.weight(1f).semantics { contentDescription = label }
        )
        Text(
            displayValue, style = MaterialTheme.typography.labelMedium, color = TextSecondary, textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 48.dp)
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
