package com.trinity.sample.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.trinity.sample.ui.theme.SoundAmber
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Knows where the parts of the screen are that a guide can point at. */
@Stable
class SpotlightTargets {
    private val places = mutableStateMapOf<String, Rect>()

    /** The part that should be scrolled into view now. */
    var wanted by mutableStateOf<String?>(null)

    fun put(key: String, place: Rect) {
        if (place.isEmpty) places.remove(key) else places[key] = place
    }

    fun remove(key: String) {
        places.remove(key)
    }

    /** The first of [keys] that is on the screen. */
    fun find(keys: List<String>): String? = keys.firstOrNull { it in places }
    fun placeOf(key: String): Rect? = places[key]
}

/** Null while nothing is being explained, and then [spotlight] costs nothing. */
val LocalSpotlight = compositionLocalOf<SpotlightTargets?> { null }

/** Lets a guide point at this part of the screen by its name. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.spotlight(key: String): Modifier {
    val targets = LocalSpotlight.current ?: return this
    val scroll = remember { BringIntoViewRequester() }
    DisposableEffect(targets, key) { onDispose { targets.remove(key) } }
    LaunchedEffect(targets.wanted == key) { if (targets.wanted == key) scroll.bringIntoView() }
    return bringIntoViewRequester(scroll).onGloballyPositioned { targets.put(key, it.boundsInRoot()) }
}

/** Darkens everything but [target] and draws a ring around it. Touches go through to the app. */
@Composable
fun SpotlightShade(target: Rect?, modifier: Modifier = Modifier) {
    val dark = remember { Animatable(0f) }
    LaunchedEffect(target != null) { dark.animateTo(if (target != null) 1f else 0f, tween(250)) }
    val corner = remember { Animatable(target?.topLeft ?: Offset.Zero, Offset.VectorConverter) }
    val far = remember { Animatable(target?.bottomRight ?: Offset.Zero, Offset.VectorConverter) }
    // Glides to a new part, but stays on one that moves, such as an edge being dragged.
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        val isClose = dark.value < 0.05f || (corner.value - target.topLeft).getDistance() < 24f
        if (isClose) {
            corner.snapTo(target.topLeft)
            far.snapTo(target.bottomRight)
        } else coroutineScope {
            launch { corner.animateTo(target.topLeft, spring(stiffness = 300f)) }
            launch { far.animateTo(target.bottomRight, spring(stiffness = 300f)) }
        }
    }
    val pulse by rememberInfiniteTransition(label = "ring").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "ring"
    )
    val shade = remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        if (dark.value <= 0f) return@Canvas
        val room = 4.dp.toPx()
        val round = CornerRadius(20.dp.toPx())
        val at = corner.value - Offset(room, room)
        val size = Size((far.value.x - corner.value.x + room * 2).coerceAtLeast(1f), (far.value.y - corner.value.y + room * 2).coerceAtLeast(1f))
        shade.rewind()
        shade.fillType = PathFillType.EvenOdd
        shade.addRect(Rect(Offset.Zero, this.size))
        shade.addRoundRect(RoundRect(Rect(at, size), round))
        drawPath(shade, Color.Black.copy(alpha = 0.66f * dark.value))
        drawRoundRect(Color.White.copy(alpha = dark.value), at, size, round, style = Stroke(3.dp.toPx()))
        val grow = 14.dp.toPx() * pulse
        drawRoundRect(
            SoundAmber.copy(alpha = (1f - pulse) * dark.value), at - Offset(grow, grow), Size(size.width + grow * 2, size.height + grow * 2),
            CornerRadius(round.x + grow), style = Stroke(3.dp.toPx())
        )
    }
}
