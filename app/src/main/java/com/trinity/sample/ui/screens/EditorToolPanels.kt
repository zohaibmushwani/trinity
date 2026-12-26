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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.ui.theme.AmberAudio
import com.trinity.sample.ui.theme.CoralRecord
import com.trinity.sample.ui.theme.CyanAccent
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VioletFx
import kotlin.math.abs

@Composable
fun EditClipPanel(
    clip: MediaClip?,
    clipCount: Int,
    selectedClipIndex: Int,
    onSplit: () -> Unit,
    onFreezeFrame: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onToggleMute: () -> Unit,
    onReplaceClip: () -> Unit,
    onDeleteClip: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSpeedCurve: (SpeedCurvePreset) -> Unit,
    onSetTransition: (TransitionPreset) -> Unit
) {
    if (clip == null) {
        Text("Add a clip to use editing controls.", color = TextMuted, modifier = Modifier.padding(16.dp))
        return
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)
        ) {
            ToolActionChip(Icons.Rounded.ContentCut, "Split", onSplit, testTag = "action_split_clip")
            ToolActionChip(Icons.Rounded.AcUnit, "Freeze", onFreezeFrame, tint = CyanAccent, testTag = "action_freeze_frame")
            ToolActionChip(Icons.Outlined.ContentCopy, "Duplicate", onDuplicate)
            ToolActionChip(
                if (clip.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                if (clip.isMuted) "Unmute" else "Mute",
                onToggleMute,
                tint = if (clip.isMuted) AmberAudio else TextPrimary
            )
            if (selectedClipIndex > 0) ToolActionChip(Icons.AutoMirrored.Rounded.ArrowBack, "Left", onMoveLeft)
            if (selectedClipIndex < clipCount - 1) ToolActionChip(Icons.AutoMirrored.Rounded.ArrowForward, "Right", onMoveRight)
            ToolActionChip(Icons.Outlined.SwapHoriz, "Replace", onReplaceClip)
            ToolActionChip(Icons.Outlined.DeleteOutline, "Delete", onDeleteClip, tint = CoralRecord)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                Icon(Icons.Rounded.Speed, null, tint = AmberAudio, modifier = Modifier.size(14.dp))
                Text("Speed & Curve", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(Modifier.weight(1f))
                Text(
                    if (clip.speedCurve != SpeedCurvePreset.NONE) clip.speedCurve.label else "${"%.2f".format(clip.speed)}x",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberAudio
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)
            ) {
                listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                    SelectablePill(
                        label = "${spd}x",
                        selected = clip.speedCurve == SpeedCurvePreset.NONE && abs(clip.speed - spd) < 0.05f,
                        accent = AmberAudio,
                        onClick = { onSetSpeed(spd) }
                    )
                }
                SpeedCurvePreset.entries.filter { it != SpeedCurvePreset.NONE }.forEach { curve ->
                    SelectablePill(
                        label = curve.label,
                        selected = clip.speedCurve == curve,
                        accent = VioletFx,
                        onClick = { onSetSpeedCurve(curve) }
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = CyanAccent, modifier = Modifier.size(14.dp))
            Text("Transition", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            TransitionPreset.entries.forEach { preset ->
                SelectablePill(
                    label = preset.label,
                    selected = clip.transitionAfter == preset,
                    accent = CyanAccent,
                    onClick = { onSetTransition(preset) }
                )
            }
        }
    }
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
                        .background(if (selected) CyanAccent.copy(alpha = 0.2f) else StudioSurfaceHigh)
                        .border(1.dp, if (selected) CyanAccent else StudioOutline, RoundedCornerShape(12.dp))
                        .clickable { onSetAspectRatio(preset) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("canvas_ratio_${preset.name.lowercase()}")
                ) {
                    Text(preset.label, style = MaterialTheme.typography.labelLarge, color = if (selected) CyanAccent else TextPrimary)
                    Text(preset.subtitle.substringBefore(" /"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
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
                        .background(if (selected) CoralRecord.copy(alpha = 0.22f) else StudioSurfaceHigh)
                        .border(1.dp, if (selected) CoralRecord else StudioOutline, RoundedCornerShape(12.dp))
                        .clickable { onSetScaleMode(mode) }
                        .padding(vertical = 9.dp)
                        .testTag("canvas_mode_${mode.name.lowercase()}")
                ) {
                    Text(mode.label, style = MaterialTheme.typography.labelMedium, color = if (selected) CoralRecord else TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(mode.description, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
                }
            }
        }

        if (config.scaleMode == CanvasScaleMode.BLUR_BG) {
            StudioLabeledSlider(
                label = "Blur Amount",
                value = config.blurIntensity,
                range = 0.1f..1.0f,
                displayValue = "${(config.blurIntensity * 100).toInt()}%",
                accent = CoralRecord,
                onValueChange = onSetBlurIntensity
            )
        } else if (config.scaleMode == CanvasScaleMode.FIT) {
            val swatches = listOf(
                Triple("#08090C", null, "Dark"),
                Triple("#161A2B", "#08090C", "Slate"),
                Triple("#2A1320", "#0C0A14", "Rose"),
                Triple("#0E2A2B", "#08090C", "Teal"),
                Triple("#FFFFFF", null, "White"),
                Triple("#F7D488", "#F48FB1", "Glow")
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
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                                .border(2.dp, if (selected) CyanAccent else StudioOutline, CircleShape)
                                .clickable { onSetBackground(top, bottom) }
                        )
                        Text(name, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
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
            StudioLabeledSlider("LUT Mix", intensity, 0f..1f, "${(intensity * 100).toInt()}%", CyanAccent, onIntensityChange)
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
                            .border(2.dp, if (selected) CyanAccent else StudioOutline, RoundedCornerShape(14.dp))
                    ) {
                        if (filter.thumbnailAssetPath != null) {
                            AsyncImage(
                                model = filter.thumbnailAssetPath,
                                contentDescription = filter.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("RAW", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        if (filter.lutAssetPath != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            ) {
                                Text("LUT", style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp), color = CyanAccent)
                            }
                        }
                        if (selected) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp).background(CyanAccent, CircleShape)) {
                                Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Text(filter.name, style = MaterialTheme.typography.labelSmall, color = if (selected) CyanAccent else TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    onUndoEffect: () -> Unit,
    onClearEffects: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
        ) {
            Text("Tap shader to add 2.2s FX span", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f))
            if (appliedCount > 0) {
                SelectablePill("Undo", false, VioletFx, onUndoEffect)
                SelectablePill("Clear ($appliedCount)", false, CoralRecord, onClearEffects)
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
                            Text("FX", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold), color = Color.White)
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
            Text("Color Grade", style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onReset).padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Outlined.Refresh, null, tint = CyanAccent, modifier = Modifier.size(14.dp))
                Text("Reset", style = MaterialTheme.typography.labelSmall, color = CyanAccent)
            }
        }
        StudioLabeledSlider("Brightness", adjustments.brightness, -0.45f..0.45f, "%+.0f".format(adjustments.brightness * 100), CyanAccent) { v -> onUpdate { it.copy(brightness = v) } }
        StudioLabeledSlider("Contrast", adjustments.contrast, 0.6f..1.6f, "%.2f".format(adjustments.contrast), CyanAccent) { v -> onUpdate { it.copy(contrast = v) } }
        StudioLabeledSlider("Saturation", adjustments.saturation, 0f..2f, "%.2f".format(adjustments.saturation), AmberAudio) { v -> onUpdate { it.copy(saturation = v) } }
        StudioLabeledSlider("Warmth", adjustments.warmth, -0.5f..0.5f, "%+.0f".format(adjustments.warmth * 100), CoralRecord) { v -> onUpdate { it.copy(warmth = v) } }
        StudioLabeledSlider("Vignette", adjustments.vignette, 0f..0.8f, "${(adjustments.vignette * 100).toInt()}%", VioletFx) { v -> onUpdate { it.copy(vignette = v) } }
        StudioLabeledSlider("Sharpen", adjustments.sharpen, 0f..1f, "${(adjustments.sharpen * 100).toInt()}%", CyanAccent) { v -> onUpdate { it.copy(sharpen = v) } }
    }
}

@Composable
fun StudioLabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(78.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = StudioOutline),
            modifier = Modifier.weight(1f).height(36.dp)
        )
        Text(displayValue, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextPrimary, modifier = Modifier.width(42.dp).padding(start = 6.dp))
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceHigh)
            .border(1.dp, StudioOutline.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = tint)
    }
}

@Composable
fun SelectablePill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else StudioSurfaceHigh)
            .border(1.dp, if (selected) accent else StudioOutline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium), color = if (selected) accent else TextSecondary, maxLines = 1)
    }
}

internal fun parseHexColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF08090C)
    }
}
