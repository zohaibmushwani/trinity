package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.domain.engine.Join
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.ui.components.PictureChoice
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val VioletLight = Color(0xFFB98CFF)

/** Every choice moves, and shows the user's own two clips: [from] and [to]. */
@Composable
fun TransitionPanel(
    join: Join,
    from: Bitmap?,
    to: Bitmap?,
    onChoose: (TransitionPreset) -> Unit,
    onLength: (Long) -> Unit,
    onEverywhere: (() -> Unit)?
) {
    val clock = rememberInfiniteTransition(label = "transitions").animateFloat(
        0f, 1f,
        infiniteRepeatable(keyframes {
            durationMillis = 2200
            0f at 600 using LinearEasing
            1f at 1600
        }),
        label = "progress"
    )
    val first = remember(from) { from?.asImageBitmap() }
    val second = remember(to) { to?.asImageBitmap() }
    val list = rememberLazyListState((TransitionChoices.indexOf(join.transition) - 1).coerceAtLeast(0))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(TransitionChoices, key = { it.name }) { choice ->
                PictureChoice(
                    stringResource(choice.title), choice == join.transition, { onChoose(choice) },
                    Modifier.testTag("transition_${choice.name.lowercase()}")
                ) {
                    Canvas(Modifier.fillMaxSize()) { drawTransition(choice, clock.value, first, second) }
                }
            }
        }
        if (join.transition == TransitionPreset.NONE) {
            PanelLabel(stringResource(R.string.transition_hint), Modifier.padding(vertical = 12.dp))
        } else {
            val lengthMs = join.halfMs * 2
            if (join.longestMs > Joins.SHORTEST_MS) {
                StudioLabeledSlider(
                    stringResource(R.string.transition_length), lengthMs / 1000f, Joins.SHORTEST_MS / 1000f..join.longestMs / 1000f,
                    stringResource(R.string.seconds, "%.1f".format(lengthMs / 1000f)), VioletLight, neutral = Joins.SHORTEST_MS / 1000f
                ) { onLength((it * 1000).toLong()) }
            }
            if (onEverywhere != null) {
                ToolActionChip(
                    Icons.Rounded.DoneAll, stringResource(R.string.transition_everywhere), onEverywhere,
                    Modifier.align(Alignment.CenterHorizontally).testTag("transition_everywhere")
                )
            }
        }
    }
}

/** The gentlest first. */
internal val TransitionChoices = listOf(
    TransitionPreset.NONE, TransitionPreset.DISSOLVE, TransitionPreset.SLIDE, TransitionPreset.ZOOM, TransitionPreset.FADE,
    TransitionPreset.FLASH, TransitionPreset.CIRCLE, TransitionPreset.WIPE, TransitionPreset.SPIN, TransitionPreset.SLIDE_UP
)

@get:StringRes
private val TransitionPreset.title: Int
    get() = when (this) {
        TransitionPreset.NONE -> R.string.transition_none
        TransitionPreset.FADE -> R.string.transition_black
        TransitionPreset.DISSOLVE -> R.string.transition_blend
        TransitionPreset.SLIDE -> R.string.transition_slide
        TransitionPreset.ZOOM -> R.string.transition_zoom
        TransitionPreset.FLASH -> R.string.transition_flash
        TransitionPreset.SLIDE_UP -> R.string.transition_slide_up
        TransitionPreset.WIPE -> R.string.transition_wipe
        TransitionPreset.CIRCLE -> R.string.transition_circle
        TransitionPreset.SPIN -> R.string.transition_spin
    }

/** The same movements as kTransitionShader in shaders.h, drawn small. */
private fun DrawScope.drawTransition(kind: TransitionPreset, p: Float, from: ImageBitmap?, to: ImageBitmap?) {
    val e = p * p * (3 - 2 * p)
    val w = size.width
    val h = size.height
    fun first(alpha: Float = 1f) = drawCover(from, Color(0xFF5C8DFF), alpha)
    fun second(alpha: Float = 1f) = drawCover(to, Color(0xFFFF9D4D), alpha)
    when (kind) {
        TransitionPreset.NONE -> if (p < 0.5f) first() else second()
        TransitionPreset.FADE, TransitionPreset.FLASH -> {
            if (p < 0.5f) first() else second()
            drawRect(if (kind == TransitionPreset.FADE) Color.Black else Color.White, alpha = 1 - kotlin.math.abs(2 * p - 1))
        }
        TransitionPreset.DISSOLVE -> {
            first()
            second(p)
        }
        TransitionPreset.SLIDE -> {
            translate(left = -e * w) { first() }
            translate(left = (1 - e) * w) { second() }
        }
        TransitionPreset.SLIDE_UP -> {
            translate(top = -e * h) { first() }
            translate(top = (1 - e) * h) { second() }
        }
        TransitionPreset.ZOOM -> {
            scale(1 + e * 1.4f) { first() }
            second(((p - 0.35f) / 0.5f).coerceIn(0f, 1f))
        }
        TransitionPreset.WIPE -> {
            first()
            clipRect(right = e * w) { second() }
        }
        TransitionPreset.CIRCLE -> {
            first()
            val circle = Path().apply { addOval(Rect(center, e * hypot(w, h) / 2)) }
            clipPath(circle) { second() }
        }
        TransitionPreset.SPIN -> scale(1 + 1.6f * sin(p * PI).toFloat()) {
            if (p < 0.5f) rotate(p * 90) { first() } else rotate((p - 1) * 90) { second() }
        }
    }
}

private fun DrawScope.drawCover(picture: ImageBitmap?, instead: Color, alpha: Float) {
    if (picture == null) return drawRect(instead, alpha = alpha)
    val scale = maxOf(size.width / picture.width, size.height / picture.height)
    val w = picture.width * scale
    val h = picture.height * scale
    clipRect {
        drawImage(
            picture, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha
        )
    }
}
