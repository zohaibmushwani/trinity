package com.trinity.sample.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.ui.theme.LaneBlueOnDark
import com.trinity.sample.ui.theme.LanePlumOnDark
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs

/** The three lanes of the timeline in the shape of a play button. The app icon is the same. */
@Composable
fun BrandMark(modifier: Modifier = Modifier, onDark: Boolean = false) {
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
            listOf(if (onDark) LaneBlueOnDark else VideoBlue, if (onDark) LanePlumOnDark else TextPlum, SoundAmber).forEachIndexed { i, color ->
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

    private fun icon(name: String, draw: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(draw).build()
}

/** The slider of every tool. [neutral] is the value that changes nothing: the bar fills from there. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioSlider(
    value: Float, range: ClosedFloatingPointRange<Float>, color: Color, label: String,
    onValueChange: (Float) -> Unit, onValueChangeFinished: () -> Unit, modifier: Modifier = Modifier,
    neutral: Float = 0f
) {
    val shown = value.coerceIn(range.start, range.endInclusive)
    val span = range.endInclusive - range.start
    val share = (shown - range.start) / span
    val zero = ((neutral - range.start) / span).coerceIn(0f, 1f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Slider(
        value = shown,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = range,
        thumb = {
            Box(Modifier.size(24.dp).shadow(3.dp, CircleShape).background(TextPrimary, CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(8.dp).background(Color.White, CircleShape))
            }
        },
        track = {
            Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                val round = CornerRadius(size.height / 2)
                drawRoundRect(StudioSurfaceBright, cornerRadius = round)
                val from = minOf(zero, share) * size.width
                val width = abs(share - zero) * size.width
                drawRoundRect(color, Offset(if (isRtl) size.width - from - width else from, 0f), Size(width, size.height), round)
            }
        },
        modifier = modifier.semantics { contentDescription = label }
    )
}

/** A large action. [color] says what it is about: blue for video, plum for text and voice, amber for music. */
@Composable
fun BigButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null,
    color: Color = VideoBlue, contentColor: Color = Color.White, enabled: Boolean = true
) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    Row(
        modifier.scale(scale).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
            .background(if (enabled) color else StudioSurfaceBright)
            .clickable(touches, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        val ink = if (enabled) contentColor else TextSecondary
        if (icon != null) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.titleSmall, color = ink, textAlign = TextAlign.Center)
    }
}

/** A choice that shows what it does, above its name. */
@Composable
fun PictureChoice(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, side: Dp = 72.dp,
    picture: @Composable () -> Unit
) {
    val ring by animateColorAsState(if (selected) VideoBlue else Color.Transparent, label = "ring")
    Column(
        modifier.width(side + 8.dp).clip(RoundedCornerShape(16.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(side + 8.dp).drawBehind {
                val half = 1.5.dp.toPx()
                drawRoundRect(
                    ring, Offset(half, half), Size(size.width - half * 2, size.height - half * 2),
                    CornerRadius(16.dp.toPx()), Stroke(half * 2)
                )
            }.padding(5.dp).clip(RoundedCornerShape(11.dp)).background(StudioSurfaceHigh),
            contentAlignment = Alignment.Center
        ) { picture() }
        Text(
            label, style = MaterialTheme.typography.labelMedium, color = if (selected) VideoBlue else TextSecondary,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
        )
    }
}
