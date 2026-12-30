package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.SpeedLimits
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.labelRes
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

private val SeaLight = Color(0xFF35D6C0)
private val QuickSpeeds = listOf(0.5f, 1f, 1.5f, 2f, 4f, 10f)

/** "2×", "1.05×". */
@Composable
private fun times(speed: Float): String =
    stringResource(R.string.speed_value, "%.2f".format(speed).let { if (it.any { c -> c == '.' || c == ',' }) it.trimEnd('0').trimEnd('.', ',') else it })

@Composable
private fun lengths(clip: MediaClip): String = stringResource(
    R.string.speed_new_length, stringResource(R.string.seconds, "%.1f".format(clip.sourceSpanMs / 1000f)),
    stringResource(R.string.seconds, "%.1f".format(clip.effectiveDurationMs / 1000f))
)

/** One speed for the whole clip. */
@Composable
fun SpeedPanel(clip: MediaClip, onSetSpeed: (Float) -> Unit, onKeepPitch: (Boolean) -> Unit) {
    val isEven = clip.speedCurve == SpeedCurvePreset.NONE
    val end = LocalEndGesture.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                if (isEven) times(clip.speed) else stringResource(clip.speedCurve.labelRes),
                style = MaterialTheme.typography.headlineMedium, color = TextPrimary, modifier = Modifier.testTag("speed_now")
            )
            Text(
                lengths(clip), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.End,
                modifier = Modifier.weight(1f).padding(bottom = 4.dp).testTag("speed_length")
            )
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            StudioSlider(
                SpeedLimits.shareOf(if (isEven) clip.speed else 1f), 0f..1f, SeaLight, stringResource(R.string.tool_speed),
                { onSetSpeed(SpeedLimits.atShare(it)) }, end, neutral = SpeedLimits.shareOf(1f)
            )
            RulerNumbers()
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            QuickSpeeds.forEach { speed ->
                SelectablePill(times(speed), isEven && clip.speed == speed) {
                    onSetSpeed(speed)
                    end()
                }
            }
        }
        KeepVoices(clip.keepPitch, onKeepPitch)
    }
}

/** Numbers under the ruler, because its steps are not even. Like the ruler, they do not grow with the text. */
@Composable
private fun RulerNumbers() {
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        // The knob keeps half of its own width away from both ends.
        val inset = 7.dp
        listOf(0.1f, 0.25f, 1f, 4f, 100f).forEach { speed ->
            Text(
                times(speed), style = MaterialTheme.typography.labelSmall.copy(fontSize = with(LocalDensity.current) { 11.dp.toSp() }), color = TextSecondary, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                modifier = Modifier.offset(x = (inset + (maxWidth - inset * 2) * SpeedLimits.shareOf(speed) - 24.dp).coerceIn((-6).dp, maxWidth - 42.dp)).width(48.dp)
            )
        }
    }
}

@Composable
private fun KeepVoices(on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp).padding(horizontal = 20.dp)
            .testTag("keep_voices"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.speed_keep_voices), style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(
                stringResource(if (on) R.string.speed_voices_kept else R.string.speed_voices_change),
                style = MaterialTheme.typography.labelMedium, color = TextSecondary
            )
        }
        Switch(on, null)
    }
}

/** Speed that changes during the clip: ready shapes, and a graph whose points can be dragged. */
@Composable
fun SpeedCurvePanel(
    clip: MediaClip,
    frame: Bitmap?,
    onSetSpeedCurve: (SpeedCurvePreset) -> Unit,
    onSetPoints: (List<SpeedPoint>) -> Unit,
    onKeepPitch: (Boolean) -> Unit,
    startWithGraph: Boolean = clip.speedCurve == SpeedCurvePreset.CUSTOM
) {
    var tab by rememberSaveable { mutableIntStateOf(if (startWithGraph) 1 else 0) }
    val points = clip.speedPoints.map { SpeedPoint(it.first, SpeedLimits.point(it.second)) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Tabs(
            listOf(stringResource(R.string.curve_shapes), stringResource(R.string.curve_draw)), tab, { tab = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        if (tab == 0) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                val wide = maxWidth / 4
                Column {
                    SpeedCurvePreset.entries.chunked(4).forEach { row ->
                        Row {
                            row.forEach { curve ->
                                val own = curve == SpeedCurvePreset.CUSTOM
                                val shape = if (own && clip.speedCurve == curve) points.map { it.at to it.speed } else if (own) OwnShape else curve.points
                                PictureChoice(
                                    stringResource(if (curve == SpeedCurvePreset.NONE) R.string.curve_none else curve.labelRes), clip.speedCurve == curve,
                                    {
                                        // A second tap on a shape opens it, to change it.
                                        if (own || clip.speedCurve == curve && curve != SpeedCurvePreset.NONE) tab = 1 else onSetSpeedCurve(curve)
                                    },
                                    Modifier.testTag("curve_${curve.name.lowercase()}"), width = wide, height = 84.dp
                                ) { SpeedCurvePicture(shape, frame) }
                            }
                        }
                    }
                }
            }
            PanelLabel(lengths(clip))
        } else {
            SpeedGraph(points, lengths(clip), clip.speedCurve != SpeedCurvePreset.NONE, onSetPoints, { onSetSpeedCurve(SpeedCurvePreset.NONE) }, LocalEndGesture.current)
        }
        KeepVoices(clip.keepPitch, onKeepPitch)
    }
}

private val OwnShape = listOf(0f to 1f, 0.3f to 2.4f, 0.65f to 0.5f, 1f to 1.6f)

private const val MinGap = 0.05f
private const val MaxPoints = 9

/** Where point [index] goes for a finger at [wanted]. After a cut its neighbours can be so near that it has no room to move. */
internal fun between(points: List<SpeedPoint>, index: Int, wanted: Float): Float {
    val first = points[index - 1].at + MinGap
    val last = points[index + 1].at - MinGap
    return if (first < last) wanted.coerceIn(first, last) else points[index].at
}

private val GraphLines = listOf(10f to "10×", 1f to "1×", 0.1f to "0.1×")

/**
 * Speed over the clip. Drag a point up to go faster and down to go slower. A tap on an empty place
 * adds a point, and a tap on a point selects it so that it can be removed.
 */
@Composable
private fun SpeedGraph(
    points: List<SpeedPoint>, length: String, canReset: Boolean, onChange: (List<SpeedPoint>) -> Unit, onReset: () -> Unit, onEnd: () -> Unit
) {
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
        // From 0.1x to 10x, so normal speed is in the middle.
        edge + (h - 2 * edge) * (1 - log10(speed)) / 2
    )
    Canvas(
        Modifier.fillMaxWidth().height(116.dp).padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(Glass)
            .testTag("speed_graph").semantics { contentDescription = description }
            .pointerInput(isRtl) {
                val edge = 16.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    fun shareAt(x: Float) = ((x - edge) / (w - 2 * edge)).let { if (isRtl) 1 - it else it }.coerceIn(0f, 1f)
                    fun speedAt(y: Float): Float {
                        val raw = 10f.pow(1 - 2 * ((y - edge) / (h - 2 * edge)).coerceIn(0f, 1f))
                        // Sticks to normal speed, so it is easy to get back to it.
                        return if (abs(log10(raw)) < 0.05f) 1f else SpeedLimits.point(SpeedLimits.round(raw))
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
                            else -> between(list, index, shareAt(touch.position.x))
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
        for ((speed, name) in GraphLines) {
            val y = place(0f, speed, w, h, edge).y
            drawLine(Color.White.copy(alpha = if (speed == 1f) 0.28f else 0.12f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
            val text = measurer.measure(name, label)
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
            else times(point.speed),
            style = if (point == null) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleLarge,
            color = if (point == null) TextSecondary else TextPrimary, modifier = Modifier.weight(1f)
        )
        if (point != null && chosen in 1 until points.lastIndex) {
            ToolActionChip(Icons.Rounded.DeleteOutline, stringResource(R.string.curve_delete_point), {
                onChange(points.filterIndexed { i, _ -> i != chosen })
                chosen = -1
                onEnd()
            }, Modifier.testTag("curve_delete"))
        } else if (canReset) ToolActionChip(Icons.Rounded.Refresh, stringResource(R.string.reset), onReset, Modifier.testTag("curve_reset"))
    }
}

/** High is fast, low is slow, over the user's own clip. */
@Composable
private fun SpeedCurvePicture(points: List<Pair<Float, Float>>, frame: Bitmap?) {
    if (frame != null) Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxSize().background(Color(0xFF07403F).copy(alpha = 0.55f))) {
        // Room for one or two lines of words below.
        val middle = size.height * 0.28f
        val steep = size.height * 0.2f / maxOf(0.45f, points.maxOf { abs(log10(it.second)) })
        drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, middle), Offset(size.width, middle), 1.dp.toPx())
        val line = Path()
        points.zipWithNext().forEachIndexed { i, (a, b) ->
            for (step in 0..10) {
                val u = step / 10f
                // Soft at every point, so that the shape is easy to see.
                val soft = u * u * (3 - 2 * u)
                val at = a.first + (b.first - a.first) * u
                val x = size.width * (0.1f + 0.8f * if (isRtl) 1 - at else at)
                val y = middle - steep * (log10(a.second) + (log10(b.second) - log10(a.second)) * soft)
                if (i == 0 && step == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
        }
        drawPath(line, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}
