package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.engine.Scene
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.labelRes
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.components.useLabel
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.roundToInt

/** The last call of a drag on a slider goes through this, so that one drag is one undo step. */
val LocalEndGesture = staticCompositionLocalOf { {} }

/** "+12", "-5" or a plain "0". */
fun signed(value: Float, unit: String = ""): String = value.roundToInt().let { if (it > 0) "+$it$unit" else "$it$unit" }

@Composable
internal fun percent(value: Float): String = stringResource(R.string.percent, (value * 100).roundToInt())

@Composable
internal fun PanelLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = TextSecondary, modifier = modifier.padding(horizontal = 20.dp))
}

/** The shape of the video, and what happens to the parts of a clip that do not fit it. */
@Composable
fun CanvasPanel(
    config: CanvasConfig,
    frame: Bitmap?,
    onSetAspectRatio: (AspectRatioPreset) -> Unit,
    onSetScaleMode: (CanvasScaleMode) -> Unit,
    onSetBlurIntensity: (Float) -> Unit,
    onSetBackground: (String, String?) -> Unit,
    onSetPhoto: (Uri) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        val shapes = rememberLazyListState(AspectRatioPreset.entries.indexOf(config.aspectRatio))
        LazyRow(state = shapes, horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(AspectRatioPreset.entries) { preset ->
                ShapeChoice(preset, config.aspectRatio == preset, frame) { onSetAspectRatio(preset) }
            }
        }
        val modes = CanvasScaleMode.entries
        Tabs(
            modes.map { stringResource(it.labelRes) }, modes.indexOf(config.scaleMode), { onSetScaleMode(modes[it]) },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        when (config.scaleMode) {
            CanvasScaleMode.BLUR_BG -> StudioLabeledSlider(
                stringResource(R.string.blur_amount), config.blurIntensity, 0.1f..1f, percent(config.blurIntensity), VideoBlue, onValueChange = onSetBlurIntensity
            )
            CanvasScaleMode.FIT -> BackgroundChoices(config, frame, onSetBackground, onSetPhoto)
            CanvasScaleMode.FILL -> Unit
        }
    }
}

/** The user's own picture in that shape, with the places it is for beside it. */
@Composable
private fun ShapeChoice(preset: AspectRatioPreset, selected: Boolean, frame: Bitmap?, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(18.dp)).background(if (selected) Color.White else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)
            .testTag("canvas_ratio_${preset.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            val ratio = preset.ratio ?: frame?.let { (it.width.toFloat() / it.height).coerceIn(0.4f, 2.5f) } ?: (3f / 4)
            Box(
                Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f).clip(RoundedCornerShape(8.dp)).background(Fill.Sky),
                contentAlignment = Alignment.Center
            ) {
                if (frame != null) Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (preset.ratio == null) Icon(StudioIcons.Clip, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        val ink = if (selected) Ink else TextPrimary
        Column {
            Text(stringResource(preset.useLabel), style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
            if (preset.ratio != null) Text(preset.label, style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.7f))
        }
    }
}

/** A round colour with a 48 dp touch area. */
@Composable
internal fun ColourDot(colours: List<Color>, name: String, selected: Boolean, onClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) 3.dp else 1.dp, label = "ring")
    Box(
        Modifier.size(52.dp).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }.padding(4.dp)
            .border(ring, if (selected) Color.White else Color.White.copy(alpha = 0.4f), CircleShape).padding(6.dp)
            .background(Brush.verticalGradient(colours), CircleShape)
    )
}

private val VioletLight = Color(0xFFB98CFF)

/** A slider with its name and its value above it. */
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
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
            Text(displayValue, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        StudioSlider(value, range, accent, label, onValueChange, LocalEndGesture.current, neutral = neutral)
    }
}

@Composable
fun ToolActionChip(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.press(onClick = onClick).background(Glass, CircleShape).heightIn(min = 48.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = TextPrimary, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
    }
}

@Composable
fun SelectablePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (selected) Color.White else Glass)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Ink else TextPrimary, maxLines = 1) }
}

/** Reads "#RRGGBB". Anything else is black. */
internal fun parseHexColor(hex: String): Color = Color(Scene.parseColor(hex))

/** How loud the video's own sound is. */
