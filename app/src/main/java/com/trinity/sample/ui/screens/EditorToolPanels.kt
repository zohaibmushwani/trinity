package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Deblur
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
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
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.engine.Scene
import com.trinity.sample.ui.components.Dial
import com.trinity.sample.ui.components.DialPanel
import com.trinity.sample.ui.components.EffectPicture
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.labelRes
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.components.useLabel
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/** The last call of a drag on a slider goes through this, so that one drag is one undo step. */
val LocalEndGesture = staticCompositionLocalOf { {} }

/** "+12", "-5" or a plain "0". */
fun signed(value: Float, unit: String = ""): String = value.roundToInt().let { if (it > 0) "+$it$unit" else "$it$unit" }

@Composable
internal fun percent(value: Float): String = stringResource(R.string.percent, (value * 100).roundToInt())

/** What a filter is called on screen. */
@Composable
internal fun filterLabel(filter: FilterPreset?): String =
    if (filter == null || filter.id == "original") stringResource(R.string.filter_none) else filter.name

@Composable
internal fun PanelLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = TextSecondary, modifier = modifier.padding(horizontal = 20.dp))
}

/** One speed for the whole clip. */
@Composable
fun SpeedPanel(clip: MediaClip, onSetSpeed: (Float) -> Unit) {
    val isEven = clip.speedCurve == SpeedCurvePreset.NONE
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        DialPanel(
            listOf(
                Dial(
                    stringResource(R.string.speed_even), Icons.Rounded.Speed, if (isEven) log2(clip.speed) else 0f, -2f..2f,
                    if (isEven) stringResource(R.string.speed_value, "%.2f".format(clip.speed).trimEnd('0').trimEnd('.', ',')) else stringResource(clip.speedCurve.labelRes)
                ) { onSetSpeed((2f.pow(it) * 20).roundToInt() / 20f) }
            ),
            SeaLight, LocalEndGesture.current, ends = stringResource(R.string.speed_slower) to stringResource(R.string.speed_faster)
        )
        NewLength(clip)
    }
}

@Composable
private fun NewLength(clip: MediaClip) {
    val source = if (clip.isFreezeFrame) clip.durationMs else clip.safeTrimEndMs - clip.safeTrimStartMs
    PanelLabel(
        stringResource(
            R.string.speed_new_length, stringResource(R.string.seconds, "%.1f".format(source / 1000f)),
            stringResource(R.string.seconds, "%.1f".format(clip.effectiveDurationMs / 1000f))
        )
    )
}

private val SeaLight = Color(0xFF35D6C0)

/** Speed that changes during the clip: ready shapes, and a graph whose points can be dragged. */
@Composable
fun SpeedCurvePanel(
    clip: MediaClip,
    frame: Bitmap?,
    onSetSpeedCurve: (SpeedCurvePreset) -> Unit,
    onSetPoints: (List<SpeedPoint>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        val source = if (clip.isFreezeFrame) clip.durationMs else clip.safeTrimEndMs - clip.safeTrimStartMs
        val length = stringResource(
            R.string.speed_new_length, stringResource(R.string.seconds, "%.1f".format(source / 1000f)),
            stringResource(R.string.seconds, "%.1f".format(clip.effectiveDurationMs / 1000f))
        )
        SpeedGraph(clip.speedPoints.map { SpeedPoint(it.first, it.second) }, length, onSetPoints, LocalEndGesture.current)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(SpeedCurvePreset.entries.filter { it != SpeedCurvePreset.CUSTOM }) { curve ->
                PictureChoice(
                    stringResource(if (curve == SpeedCurvePreset.NONE) R.string.curve_none else curve.labelRes),
                    clip.speedCurve == curve, { onSetSpeedCurve(curve) }, width = 88.dp, height = 68.dp
                ) { SpeedCurvePicture(curve, frame) }
            }
        }
    }
}

private const val GraphSteps = 2f // The graph runs from 2 halvings to 2 doublings, so 1x is in the middle.
private const val MinGap = 0.05f
private const val MaxPoints = 9

/**
 * Speed over the clip. Drag a point up to go faster and down to go slower. A tap on an empty place
 * adds a point, and a tap on a point selects it so that it can be removed.
 */
@Composable
private fun SpeedGraph(points: List<SpeedPoint>, length: String, onChange: (List<SpeedPoint>) -> Unit, onEnd: () -> Unit) {
    val current by rememberUpdatedState(points)
    val change by rememberUpdatedState(onChange)
    val end by rememberUpdatedState(onEnd)
    var chosen by remember { mutableIntStateOf(-1) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val measurer = rememberTextMeasurer()
    // The graph does not grow with the text, so its numbers do not either.
    val label = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = with(LocalDensity.current) { 11.dp.toSp() })
    val description = stringResource(R.string.curve_graph)
    fun place(at: Float, speed: Float, w: Float, h: Float, edge: Float) = Offset(
        edge + (w - 2 * edge) * if (isRtl) 1 - at else at,
        edge + (h - 2 * edge) * (GraphSteps - log2(speed)) / (2 * GraphSteps)
    )
    Canvas(
        Modifier.fillMaxWidth().height(104.dp).padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(Glass)
            .testTag("speed_graph").semantics { contentDescription = description }
            .pointerInput(isRtl) {
                val edge = 16.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    fun shareAt(x: Float) = ((x - edge) / (w - 2 * edge)).let { if (isRtl) 1 - it else it }.coerceIn(0f, 1f)
                    fun speedAt(y: Float): Float {
                        val raw = 2f.pow(GraphSteps * (1 - 2 * ((y - edge) / (h - 2 * edge)).coerceIn(0f, 1f)))
                        // Sticks to normal speed, so it is easy to get back to it.
                        return if (abs(log2(raw)) < 0.12f) 1f else (raw * 20).roundToInt() / 20f
                    }
                    var list = current
                    var index = list.indices.minBy { (place(list[it].at, list[it].speed, w, h, edge) - down.position).getDistance() }
                    var isNew = false
                    if ((place(list[index].at, list[index].speed, w, h, edge) - down.position).getDistance() > 28.dp.toPx()) {
                        val at = shareAt(down.position.x)
                        if (list.size >= MaxPoints || list.any { abs(it.at - at) < MinGap }) return@awaitEachGesture
                        list = (list + SpeedPoint(at, speedAt(down.position.y))).sortedBy { it.at }
                        index = list.indexOfFirst { it.at == at }
                        isNew = true
                    }
                    down.consume()
                    chosen = index
                    if (isNew) change(list)
                    var moved = false
                    drag(down.id) { touch ->
                        if (!moved && (touch.position - down.position).getDistance() < viewConfiguration.touchSlop) return@drag
                        moved = true
                        touch.consume()
                        // The first and the last point stay at the ends of the clip.
                        val at = when (index) {
                            0 -> 0f
                            list.lastIndex -> 1f
                            else -> shareAt(touch.position.x).coerceIn(list[index - 1].at + MinGap, list[index + 1].at - MinGap)
                        }
                        list = list.mapIndexed { i, p -> if (i == index) SpeedPoint(at, speedAt(touch.position.y)) else p }
                        change(list)
                    }
                    end()
                }
            }
    ) {
        val edge = 16.dp.toPx()
        val w = size.width
        val h = size.height
        for (speed in listOf(4f, 1f, 0.25f)) {
            val y = place(0f, speed, w, h, edge).y
            drawLine(Color.White.copy(alpha = if (speed == 1f) 0.28f else 0.12f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
            val text = measurer.measure(if (speed == 0.25f) "0.25x" else "${speed.toInt()}x", label)
            drawText(text, topLeft = Offset(if (isRtl) 4.dp.toPx() else w - text.size.width - 4.dp.toPx(), (y - text.size.height).coerceAtLeast(0f)))
        }
        // Speed changes evenly in time per picture, so the line between two points bends a little.
        val line = Path()
        points.zipWithNext().forEachIndexed { i, (a, b) ->
            for (step in 0..12) {
                val u = step / 12f
                val spot = place(a.at + (b.at - a.at) * u, 1f / (1f / a.speed + (1f / b.speed - 1f / a.speed) * u), w, h, edge)
                if (i == 0 && step == 0) line.moveTo(spot.x, spot.y) else line.lineTo(spot.x, spot.y)
            }
        }
        drawPath(line, SeaLight, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        points.forEachIndexed { i, point ->
            val spot = place(point.at, point.speed, w, h, edge)
            drawCircle(Color.White, (if (i == chosen) 9.dp else 7.dp).toPx(), spot)
            if (i == chosen) drawCircle(SeaLight, 4.dp.toPx(), spot)
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        val point = points.getOrNull(chosen)
        Text(
            if (point == null) length
            else stringResource(R.string.speed_value, "%.2f".format(point.speed).trimEnd('0').trimEnd('.', ',')),
            style = if (point == null) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleLarge,
            color = if (point == null) TextSecondary else TextPrimary, modifier = Modifier.weight(1f)
        )
        if (point != null && chosen in 1 until points.lastIndex) {
            ToolActionChip(Icons.Rounded.DeleteOutline, stringResource(R.string.curve_delete_point), {
                onChange(points.filterIndexed { i, _ -> i != chosen })
                chosen = -1
                onEnd()
            }, Modifier.testTag("curve_delete"))
        }
    }
}

/** High is fast, low is slow, over the user's own clip. */
@Composable
private fun SpeedCurvePicture(curve: SpeedCurvePreset, frame: Bitmap?) {
    if (frame != null) Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxSize().background(Color(0xFF07403F).copy(alpha = 0.72f))) {
        val top = curve.points.maxOf { it.second }.coerceAtLeast(2f)
        val line = Path()
        curve.points.forEachIndexed { i, (at, speed) ->
            val x = size.width * (0.1f + 0.8f * if (isRtl) 1 - at else at)
            val y = size.height * (0.56f - 0.42f * speed / top)
            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        drawPath(line, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.cornerPathEffect(10.dp.toPx())))
    }
}

/** The shape of the video, and what happens to the parts of a clip that do not fit it. */
@Composable
fun CanvasPanel(
    config: CanvasConfig,
    frame: Bitmap?,
    onSetAspectRatio: (AspectRatioPreset) -> Unit,
    onSetScaleMode: (CanvasScaleMode) -> Unit,
    onSetBlurIntensity: (Float) -> Unit,
    onSetBackground: (String, String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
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
            CanvasScaleMode.FIT -> Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Backgrounds.forEach { (top, bottom, name) ->
                    val from = parseHexColor(top)
                    ColourDot(
                        listOf(from, bottom?.let(::parseHexColor) ?: from), stringResource(name),
                        config.backgroundColorHex.equals(top, true) && config.gradientEndHex == bottom
                    ) { onSetBackground(top, bottom) }
                }
            }
            CanvasScaleMode.FILL -> Unit
        }
    }
}

private val Backgrounds = listOf(
    Triple("#08090C", null, R.string.colour_black),
    Triple("#161A2B", "#08090C", R.string.colour_slate),
    Triple("#2A1320", "#0C0A14", R.string.colour_rose),
    Triple("#0E2A2B", "#08090C", R.string.colour_teal),
    Triple("#FFFFFF", null, R.string.colour_white),
    Triple("#F7D488", "#F48FB1", R.string.colour_glow)
)

/** The user's own picture in that shape, with the places it is for. */
@Composable
private fun ShapeChoice(preset: AspectRatioPreset, selected: Boolean, frame: Bitmap?, onClick: () -> Unit) {
    Column(
        Modifier.width(92.dp).clip(RoundedCornerShape(18.dp)).background(if (selected) Color.White else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag("canvas_ratio_${preset.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            val ratio = preset.ratio ?: (3f / 4)
            Box(
                Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f).clip(RoundedCornerShape(10.dp)).background(Fill.Sky),
                contentAlignment = Alignment.Center
            ) {
                if (frame != null) Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (preset.ratio == null) Icon(StudioIcons.Clip, null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        val ink = if (selected) Ink else TextPrimary
        Text(stringResource(preset.useLabel), style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center)
        if (preset.ratio != null) Text(preset.label, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.7f))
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
    val at = filters.indexOfFirst { it.id == selectedFilterId }
    val list = rememberLazyListState((at - 1).coerceAtLeast(0))
    // Follows a swipe on the video.
    LaunchedEffect(at) { if (at >= 0) list.animateScrollToItem((at - 1).coerceAtLeast(0)) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(filters, key = { it.id }) { filter ->
                var picture by remember(filter.id, frame) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(filter.id, frame) {
                    if (frame != null) picture = if (filter.id == "original") frame else renderPreview(frame, filter)
                }
                PictureChoice(
                    filterLabel(filter), filter.id == selectedFilterId, { onSelectFilter(filter.id) }, Modifier.testTag("filter_card_${filter.id}")
                ) {
                    picture?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                }
            }
        }
        if (selectedFilterId != "original") {
            StudioLabeledSlider(stringResource(R.string.filter_strength), intensity, 0f..1f, percent(intensity), VioletLight, onValueChange = onIntensityChange)
        } else if (filters.size > 1) {
            PanelLabel(stringResource(R.string.filter_swipe), Modifier.padding(vertical = 12.dp))
        }
    }
}

private val VioletLight = Color(0xFFB98CFF)

@Composable
fun EffectsPanel(
    effects: List<EffectPreset>,
    appliedCount: Int,
    frame: Bitmap?,
    onApplyEffect: (EffectPreset) -> Unit,
    onClearEffects: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(effects, key = { it.id }) { fx ->
                PictureChoice(fx.name, selected = false, onClick = { onApplyEffect(fx) }, modifier = Modifier.testTag("effect_card_${fx.id}")) {
                    EffectPicture(fx.effectType, frame?.asImageBitmap(), Modifier.fillMaxSize())
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp)
        ) {
            Text(stringResource(R.string.effects_hint), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
            if (appliedCount > 0) ToolActionChip(Icons.Rounded.DeleteOutline, stringResource(R.string.effects_clear), onClearEffects)
        }
    }
}

@Composable
fun AdjustPanel(
    adjustments: ColorAdjustments,
    onUpdate: ((ColorAdjustments) -> ColorAdjustments) -> Unit,
    onReset: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        DialPanel(
            listOf(
                Dial(stringResource(R.string.adjust_brightness), Icons.Rounded.LightMode, adjustments.brightness, -0.45f..0.45f, signed(adjustments.brightness * 100)) { v -> onUpdate { it.copy(brightness = v) } },
                Dial(stringResource(R.string.adjust_contrast), Icons.Rounded.Contrast, adjustments.contrast, 0.6f..1.6f, signed((adjustments.contrast - 1f) * 100), 1f) { v -> onUpdate { it.copy(contrast = v) } },
                Dial(stringResource(R.string.adjust_saturation), Icons.Rounded.Palette, adjustments.saturation, 0f..2f, signed((adjustments.saturation - 1f) * 100), 1f) { v -> onUpdate { it.copy(saturation = v) } },
                Dial(stringResource(R.string.adjust_warmth), Icons.Rounded.Thermostat, adjustments.warmth, -0.5f..0.5f, signed(adjustments.warmth * 100)) { v -> onUpdate { it.copy(warmth = v) } },
                Dial(stringResource(R.string.adjust_vignette), Icons.Rounded.Vignette, adjustments.vignette, 0f..0.8f, percent(adjustments.vignette)) { v -> onUpdate { it.copy(vignette = v) } },
                Dial(stringResource(R.string.adjust_sharpen), Icons.Rounded.Deblur, adjustments.sharpen, 0f..1f, percent(adjustments.sharpen)) { v -> onUpdate { it.copy(sharpen = v) } }
            ),
            VioletLight, LocalEndGesture.current
        )
        if (!adjustments.isDefault) ToolActionChip(Icons.Rounded.Refresh, stringResource(R.string.reset), onReset)
    }
}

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
@Composable
fun ClipVolumePanel(clip: MediaClip, onVolume: (Float) -> Unit, onToggleMute: () -> Unit) {
    val volume = if (clip.isMuted) 0f else clip.volume
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        DialPanel(
            listOf(Dial(stringResource(R.string.volume), Icons.AutoMirrored.Rounded.VolumeUp, volume, 0f..1f, percent(volume), onChange = onVolume)),
            SoundAmber, LocalEndGesture.current
        )
        ToolActionChip(
            if (clip.isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
            stringResource(if (clip.isMuted) R.string.tool_unmute else R.string.tool_mute), onToggleMute,
            Modifier.align(Alignment.CenterHorizontally).testTag("clip_mute")
        )
    }
}
