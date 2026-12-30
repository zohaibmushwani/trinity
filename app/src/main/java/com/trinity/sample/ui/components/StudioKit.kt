package com.trinity.sample.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.InkOnSun
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/** The three lanes of the timeline in the shape of a play button. The app icon is the same. */
@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val triangle = Path().apply {
            moveTo(w * 0.1f, 0f)
            lineTo(w, h / 2)
            lineTo(w * 0.1f, h)
            close()
        }
        clipPath(triangle) {
            val gap = h * 0.05f
            val bar = (h - gap * 2) / 3
            listOf(VideoBlue, TextPlum, SoundAmber).forEachIndexed { i, color ->
                drawRect(color, Offset(0f, i * (bar + gap)), Size(w, bar))
            }
        }
    }
}

/** Icons that the Material set does not have in this meaning. */
object StudioIcons {
    /** Two pieces of a clip and the cut between them. */
    val Split: ImageVector by lazy {
        icon("Split") {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 7f); lineTo(8f, 7f); lineTo(8f, 17f); lineTo(3f, 17f); close()
                moveTo(16f, 7f); lineTo(21f, 7f); lineTo(21f, 17f); lineTo(16f, 17f); close()
            }
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 3f); lineTo(12f, 21f)
            }
        }
    }

    /** A path from one place to another. */
    val Animate: ImageVector by lazy {
        icon("Animate") {
            path(
                stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 19f); curveTo(13f, 19f, 9f, 7f, 19f, 7f)
                moveTo(15f, 3f); lineTo(19.5f, 7f); lineTo(15f, 11f)
            }
        }
    }

    /** Two clips that meet in the middle. */
    val Transition: ImageVector by lazy {
        icon("Transition") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(3f, 5f); lineTo(11.5f, 12f); lineTo(3f, 19f); close()
                moveTo(21f, 5f); lineTo(12.5f, 12f); lineTo(21f, 19f); close()
            }
        }
    }

    /** A line that rises and falls, with a point on it. */
    val Curve: ImageVector by lazy {
        icon("Curve") {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(3f, 17f); curveTo(8f, 17f, 8f, 7f, 12f, 7f); curveTo(16f, 7f, 16f, 17f, 21f, 17f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(9.5f, 7f); arcToRelative(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, dx1 = 5f, dy1 = 0f)
                arcToRelative(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, dx1 = -5f, dy1 = 0f); close()
            }
        }
    }

    /** A strip of film. */
    val Clip: ImageVector by lazy {
        icon("Clip") {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
                moveTo(8.5f, 5f); lineTo(8.5f, 19f)
                moveTo(15.5f, 5f); lineTo(15.5f, 19f)
            }
        }
    }

    /** Two overlapping lenses: filters, colours and effects. */
    val Look: ImageVector by lazy {
        icon("Look") {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f) {
                moveTo(9f, 9f); arcToRelative(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = false, dx1 = 12f, dy1 = 0f)
                arcToRelative(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = false, dx1 = -12f, dy1 = 0f)
                moveTo(3f, 15f); arcToRelative(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = false, dx1 = 12f, dy1 = 0f)
                arcToRelative(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = false, dx1 = -12f, dy1 = 0f)
            }
        }
    }

    private fun icon(name: String, draw: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(draw).build()
}

/** Gets a little smaller under the finger, so that every touch is answered at once. */
@Composable
fun Modifier.press(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val size by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "press")
    return this.graphicsLayer {
        scaleX = size
        scaleY = size
    }.clickable(touches, null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** A large action. [Fill.Sun] is kept for the one main action of a screen. */
@Composable
fun BigButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null,
    fill: Brush = Fill.Sun, ink: Color = if (fill == Fill.Sun) InkOnSun else if (fill == Fill.White) Ink else Color.White,
    enabled: Boolean = true, height: Dp = 56.dp
) {
    val glow = if (enabled && fill == Fill.Sun) SoundAmber else Color.Transparent
    val shape = RoundedCornerShape(minOf(height / 2.6f, 28.dp))
    Row(
        modifier.press(enabled, onClick).shadow(if (glow == Color.Transparent) 0.dp else 14.dp, shape, ambientColor = glow, spotColor = glow)
            .background(if (enabled) fill else Fill.Clear, shape).heightIn(min = height).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        val tint = if (enabled) ink else TextMuted
        if (icon != null) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, style = MaterialTheme.typography.titleMedium, color = tint, textAlign = TextAlign.Center)
    }
}

/** A round control on the glow or on a picture. */
@Composable
fun GlassButton(
    icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    active: Boolean = false, fill: Color = Glass, side: Dp = 48.dp
) {
    Box(
        modifier.size(side).press(enabled, onClick).background(if (active) Color.White else fill, CircleShape),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = if (active) Ink else Color.White.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(24.dp)) }
}

/** Lets a row that scrolls sideways fade into the dark where it goes on. */
fun Modifier.fadingEdges(scroll: ScrollState, wide: Dp = 44.dp): Modifier = drawWithContent {
    drawContent()
    val edge = wide.toPx()
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val more = ((scroll.maxValue - scroll.value) / edge).coerceIn(0f, 1f)
    val before = (scroll.value / edge).coerceIn(0f, 1f)
    fun shade(alpha: Float, from: Float, to: Float) {
        if (alpha > 0f) drawRect(
            Brush.horizontalGradient(listOf(StudioBackground.copy(alpha = alpha), StudioBackground.copy(alpha = 0f)), from, to),
            Offset(minOf(from, to), 0f), Size(edge, size.height)
        )
    }
    shade(if (isRtl) more else before, 0f, edge)
    shade(if (isRtl) before else more, size.width, size.width - edge)
}

/** A tool: its own colour, a clear icon and its name. */
@Composable
fun ToolTile(
    icon: ImageVector, label: String, fill: Brush, onClick: () -> Unit, modifier: Modifier = Modifier, side: Dp = 50.dp, isReady: Boolean = true
) {
    val light by animateFloatAsState(if (isReady) 1f else 0.38f, label = "ready")
    val notReady = stringResource(R.string.tool_not_ready)
    Column(
        // It can still be tapped, and then says what it is waiting for.
        modifier.press(onClick = onClick).semantics { if (!isReady) stateDescription = notReady }.graphicsLayer { alpha = light }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(side).background(fill, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/**
 * The slider of every tool: a ruler that rises under the finger. The part between [neutral], the
 * value that changes nothing, and the value now is coloured. It holds for a moment at [neutral].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioSlider(
    value: Float, range: ClosedFloatingPointRange<Float>, color: Color, label: String,
    onValueChange: (Float) -> Unit, onValueChangeFinished: () -> Unit, modifier: Modifier = Modifier,
    neutral: Float = 0f
) {
    val haptics = LocalHapticFeedback.current
    val shown = value.coerceIn(range.start, range.endInclusive)
    val span = range.endInclusive - range.start
    val share = (shown - range.start) / span
    val zero = ((neutral - range.start) / span).coerceIn(0f, 1f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Slider(
        value = shown,
        onValueChange = { wanted ->
            val next = if (abs(wanted - neutral) < span * 0.015f) neutral.coerceIn(range.start, range.endInclusive) else wanted
            val step = { v: Float -> ((v - range.start) / span * 10).toInt() }
            if (next != shown && (next == neutral || step(next) != step(shown))) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onValueChange(next)
        },
        onValueChangeFinished = onValueChangeFinished,
        valueRange = range,
        thumb = {
            Box(Modifier.size(width = 14.dp, height = 44.dp).shadow(6.dp, CircleShape).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 3.dp, height = 18.dp).background(Ink.copy(alpha = 0.35f), CircleShape))
            }
        },
        track = {
            Canvas(Modifier.fillMaxWidth().height(44.dp)) {
                val count = (size.width / 9.dp.toPx()).toInt().coerceAtLeast(10)
                val wide = 3.dp.toPx()
                for (i in 0..count) {
                    val at = i / count.toFloat()
                    val near = exp(-((at - share) / 0.09f).pow(2))
                    val tall = (12 + 22 * near).dp.toPx()
                    val lit = at in minOf(zero, share)..maxOf(zero, share) && share != zero
                    val x = (if (isRtl) 1 - at else at) * (size.width - wide)
                    drawRoundRect(
                        if (lit) color else Color.White.copy(alpha = 0.24f + 0.2f * near),
                        Offset(x, (size.height - tall) / 2), Size(wide, tall), CornerRadius(wide / 2)
                    )
                }
                val x = (if (isRtl) 1 - zero else zero) * (size.width - wide) + wide / 2
                if (zero > 0f && zero < 1f) drawCircle(Color.White, 2.5.dp.toPx(), Offset(x, size.height - 2.5.dp.toPx()))
            }
        },
        modifier = modifier.semantics { contentDescription = label }
    )
}

/** One thing that can be set in a [DialPanel]. */
class Dial(
    val label: String, val icon: ImageVector, val value: Float, val range: ClosedFloatingPointRange<Float>, val shown: String,
    val neutral: Float = 0f, val onChange: (Float) -> Unit
)

/** One big slider at a time, and round buttons that show how far each thing is set. [ends] name both ends of the slider. */
@Composable
fun DialPanel(
    dials: List<Dial>, color: Color, onFinished: () -> Unit, modifier: Modifier = Modifier, ends: Pair<String, String>? = null
) {
    var open by rememberSaveable { mutableIntStateOf(0) }
    val dial = dials[open.coerceIn(dials.indices)]
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            if (ends != null) Text(ends.first, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
            else Text(dial.label, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
            Text(dial.shown, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            if (ends != null) Text(ends.second, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
        StudioSlider(dial.value, dial.range, color, dial.label, dial.onChange, onFinished, Modifier.padding(horizontal = 24.dp), dial.neutral)
        if (dials.size > 1) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            dials.forEachIndexed { i, item -> DialButton(item, i == open, color) { open = i } }
        }
    }
}

@Composable
private fun DialButton(dial: Dial, selected: Boolean, color: Color, onClick: () -> Unit) {
    val span = dial.range.endInclusive - dial.range.start
    val turn = (dial.value - dial.neutral) / maxOf(dial.range.endInclusive - dial.neutral, dial.neutral - dial.range.start, span / 100)
    Column(
        Modifier.widthIn(min = 72.dp).clip(RoundedCornerShape(16.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier.size(50.dp).drawBehind {
                val line = 3.dp.toPx()
                drawCircle(if (selected) Color.White else Glass)
                drawArc(
                    color, -90f, 360f * turn.coerceIn(-1f, 1f), false, Offset(line / 2, line / 2),
                    Size(size.width - line, size.height - line), style = Stroke(line, cap = StrokeCap.Round)
                )
            },
            contentAlignment = Alignment.Center
        ) { Icon(dial.icon, null, tint = if (selected) Ink else Color.White, modifier = Modifier.size(24.dp)) }
        Text(dial.label, style = MaterialTheme.typography.labelMedium, color = if (selected) TextPrimary else TextSecondary, maxLines = 1)
    }
}

/** A choice that shows what it does. The name lies on the picture. */
@Composable
fun PictureChoice(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, width: Dp = 80.dp, height: Dp = 112.dp,
    picture: @Composable () -> Unit
) {
    val ring by animateColorAsState(if (selected) Color.White else Color.Transparent, label = "ring")
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.size(width, height).border(3.dp, ring, shape).padding(5.dp).clip(RoundedCornerShape(15.dp)).background(StudioSurfaceHigh)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
    ) {
        picture()
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))))
        val name = Modifier.align(Alignment.BottomCenter).padding(horizontal = 4.dp, vertical = 6.dp)
        val style = MaterialTheme.typography.labelMedium
        // A single long word must not break in the middle.
        if (' ' in label) Text(label, name, Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, style = style)
        else LineOfText(label, style, name)
    }
}

/** Words on one line. The letters get smaller where there is little room, before anything is cut off. */
@Composable
internal fun LineOfText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.White) {
    var share by remember(text, style) { mutableFloatStateOf(1f) }
    Text(
        text, modifier, color, style = style.copy(fontSize = style.fontSize * share), maxLines = 1, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && share > 0.65f) share -= 0.07f }
    )
}

/** Two or three views of one tool, side by side. With more, [isTight] gives long names more room and makes letters smaller before a name is cut off. */
@Composable
fun Tabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, isTight: Boolean = false) {
    Row(modifier.clip(CircleShape).background(Glass).selectableGroup().padding(4.dp)) {
        labels.forEachIndexed { i, label ->
            val isOn = i == selected
            Box(
                Modifier.weight(if (isTight) label.length + 3f else 1f).heightIn(min = 44.dp).clip(CircleShape).background(if (isOn) Color.White else Color.Transparent)
                    .selectable(isOn, role = Role.Tab) { onSelect(i) }.padding(horizontal = if (isTight) 4.dp else 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val style = MaterialTheme.typography.labelLarge
                val color = if (isOn) Ink else TextPrimary
                if (isTight) LineOfText(label, style, color = color) else Text(label, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The lanes of a project, drawn small. Every project has its own pattern, so it is easy to recognise. */
@Composable
fun MiniTimeline(project: EditorSnapshot, modifier: Modifier = Modifier) {
    val lanes = remember(project) { lanesOf(project).map { lane -> lane.rows.flatten() } }
    val total = project.totalDurationMs.coerceAtLeast(1L).toFloat()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.fillMaxWidth().height(22.dp)) {
        val bar = 5.dp.toPx()
        val gap = 3.dp.toPx()
        lanes.zip(listOf(VideoBlue, TextPlum, SoundAmber)).forEachIndexed { row, (items, color) ->
            items.forEach { item ->
                val from = (item.startMs / total).coerceIn(0f, 1f) * size.width
                val wide = (item.endMs / total).coerceIn(0f, 1f) * size.width - from - gap
                if (wide > 0) drawRoundRect(
                    color, Offset(if (isRtl) size.width - from - wide else from, row * (bar + gap)), Size(wide, bar), CornerRadius(bar / 2)
                )
            }
        }
    }
}

/** The top of a screen: the way back and where you are. */
@Composable
fun ScreenTitle(title: String, onBack: () -> Unit, backTag: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), onBack, Modifier.testTag(backTag))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
    }
}
