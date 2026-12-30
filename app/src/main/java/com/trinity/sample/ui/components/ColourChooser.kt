package com.trinity.sample.ui.components

import android.graphics.Color as Rgb
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.TextPrimary
import java.util.Locale
import kotlinx.coroutines.delay

private val Palette = listOf(
    "#FFFFFF" to R.string.colour_white, "#000000" to R.string.colour_black, "#FFE600" to R.string.colour_yellow,
    "#FFB84D" to R.string.colour_amber, "#FF7A00" to R.string.colour_orange, "#FF3B5C" to R.string.colour_red,
    "#FF5FC4" to R.string.colour_pink, "#A78BFA" to R.string.colour_violet, "#3D6BFF" to R.string.colour_blue,
    "#19C8FF" to R.string.colour_sky, "#23BDB1" to R.string.colour_teal, "#35D461" to R.string.colour_green,
    "#C9FF4D" to R.string.colour_lime, "#FFF1C9" to R.string.colour_cream, "#6B3F22" to R.string.colour_brown, "#8A8496" to R.string.colour_grey
)

/**
 * A row of colours, and a field for any other one behind the first dot. [onPick] says if the
 * finger is still moving; [onPickEnd] comes after that. Without [onNone] there has to be a colour.
 */
@Composable
fun ColourChooser(hex: String?, onPick: (hex: String, isDragging: Boolean) -> Unit, onPickEnd: () -> Unit, modifier: Modifier = Modifier, onNone: (() -> Unit)? = null) {
    var isOpen by remember { mutableStateOf(false) }
    // A half see-through colour is shown and changed as the full one.
    val shown = hex?.let { "#" + it.takeLast(6).uppercase() }
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onNone != null) {
                Dot(R.string.colour_none, hex == null, { isOpen = false; onNone() }) {
                    Box(Modifier.fillMaxSize().background(Glass, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Block, null, tint = TextPrimary, modifier = Modifier.size(24.dp)) }
                }
            }
            Dot(R.string.colour_own, isOpen || shown != null && Palette.none { it.first == shown }, { isOpen = !isOpen }, Modifier.testTag("colour_own")) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.sweepGradient(Hues))
                    drawCircle(if (shown == null) Color.White else Color(Rgb.parseColor(shown)), size.minDimension * 0.28f)
                }
            }
            Palette.forEach { (colour, name) ->
                Dot(name, !isOpen && colour == shown, { isOpen = false; onPick(colour, false) }, Modifier.testTag("colour_$colour")) {
                    Box(Modifier.fillMaxSize().background(Color(Rgb.parseColor(colour)), CircleShape))
                }
            }
        }
        AnimatedVisibility(isOpen) { ColourField(shown ?: "#FF3B5C", { onPick(it, true) }, onPickEnd, Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
    }
}

@Composable
private fun Dot(@StringRes name: Int, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, fill: @Composable () -> Unit) {
    val label = stringResource(name)
    Box(
        modifier.size(48.dp).clip(CircleShape).selectable(selected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = label }.padding(4.dp)
            .border(if (selected) 3.dp else 1.dp, Color.White.copy(alpha = if (selected) 1f else 0.4f), CircleShape).padding(if (selected) 6.dp else 1.dp)
    ) { fill() }
}

private val Hues = List(13) { Color.hsv(it * 30f % 360f, 1f, 1f) }

/** How strong and how light a colour is in the square, and which colour in the strip. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColourField(hex: String, onPick: (String) -> Unit, onPickEnd: () -> Unit, modifier: Modifier) {
    // Kept here, because black and white do not remember their colour.
    var hsv by remember { mutableStateOf(FloatArray(3).also { Rgb.colorToHSV(Rgb.parseColor(hex), it) }) }
    // The project answers a moment after the finger, so what comes back from here is not news.
    val sent = remember { ArrayDeque<String>() }
    LaunchedEffect(hex) {
        if (hex !in sent) hsv = FloatArray(3).also {
            Rgb.colorToHSV(Rgb.parseColor(hex), it)
            if (it[1] == 0f || it[2] == 0f) it[0] = hsv[0]
        }
    }
    val pick = { hue: Float, strong: Float, light: Float ->
        hsv = floatArrayOf(hue, strong, light)
        val wanted = "#%06X".format(Locale.ROOT, 0xFFFFFF and Rgb.HSVToColor(hsv))
        sent.addLast(wanted)
        if (sent.size > 60) sent.removeFirst()
        onPick(wanted)
    }
    val strength = stringResource(R.string.colour_strength)
    val hueName = stringResource(R.string.colour_hue)
    val full = Color.hsv(hsv[0].coerceIn(0f, 360f), 1f, 1f)
    // It opens below what a small phone shows of the panel.
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) {
        delay(320L)
        view.bringIntoView()
    }
    Column(modifier.fillMaxWidth().bringIntoViewRequester(view), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(18.dp)).semantics { contentDescription = strength }
                .follow(onPickEnd) { at -> pick(hsv[0], at.x, 1f - at.y) }.testTag("colour_square")
        ) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, full)))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            knob(Offset(hsv[1] * size.width, (1f - hsv[2]) * size.height), Color(Rgb.HSVToColor(hsv)))
        }
        Canvas(
            Modifier.fillMaxWidth().height(48.dp).semantics {
                contentDescription = hueName
                progressBarRangeInfo = ProgressBarRangeInfo(hsv[0], 0f..360f)
                setProgress { pick(it.coerceIn(0f, 360f), hsv[1], hsv[2]); onPickEnd(); true }
            }.follow(onPickEnd) { at ->
                // A new hue has to be seen, also when the colour was white or black.
                pick(at.x * 360f, if (hsv[1] < 0.05f) 1f else hsv[1], if (hsv[2] < 0.05f) 1f else hsv[2])
            }.testTag("colour_hue")
        ) {
            val high = 28.dp.toPx()
            drawRoundRect(Brush.horizontalGradient(Hues), Offset(0f, (size.height - high) / 2), Size(size.width, high), CornerRadius(high / 2))
            knob(Offset(hsv[0] / 360f * size.width, size.height / 2), full)
        }
    }
}

private fun DrawScope.knob(at: Offset, fill: Color) {
    val r = 13.dp.toPx()
    val spot = Offset(at.x.coerceIn(r, maxOf(r, size.width - r)), at.y.coerceIn(r, maxOf(r, size.height - r)))
    drawCircle(fill, r, spot)
    drawCircle(Color.White, r, spot, style = Stroke(3.dp.toPx()))
    drawCircle(Ink.copy(alpha = 0.4f), r + 2.dp.toPx(), spot, style = Stroke(1.dp.toPx()))
}

/** Gives the place of the finger, from 0 to 1 both ways, from the first touch. The list around does not scroll. */
@Composable
private fun Modifier.follow(onEnd: () -> Unit, onPlace: (Offset) -> Unit): Modifier {
    val place by rememberUpdatedState(onPlace)
    val end by rememberUpdatedState(onEnd)
    return pointerInput(Unit) {
        awaitEachGesture {
            fun tell(at: Offset) = place(Offset((at.x / size.width).coerceIn(0f, 1f), (at.y / size.height).coerceIn(0f, 1f)))
            val down = awaitFirstDown()
            down.consume()
            tell(down.position)
            drag(down.id) {
                it.consume()
                tell(it.position)
            }
            end()
        }
    }
}
