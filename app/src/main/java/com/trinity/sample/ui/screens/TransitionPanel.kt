package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.domain.engine.Join
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.ui.components.ChoiceGroup
import com.trinity.sample.ui.components.GroupedChoices
import com.trinity.sample.ui.components.MovingPicture
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.choiceWidth
import com.trinity.sample.ui.components.rememberTileMaker

private val VioletLight = Color(0xFFB98CFF)

/** The gentlest first. */
internal enum class TransitionGroup(@StringRes val title: Int, vararg val kinds: TransitionPreset) {
    BASIC(
        R.string.transitions_basic, TransitionPreset.NONE, TransitionPreset.DISSOLVE, TransitionPreset.FADE, TransitionPreset.BLUR, TransitionPreset.WIPE
    ),
    MOVE(
        R.string.transitions_move, TransitionPreset.SLIDE, TransitionPreset.SLIDE_UP, TransitionPreset.SLIDE_DOWN, TransitionPreset.WHIP_LEFT,
        TransitionPreset.WHIP_RIGHT, TransitionPreset.ZOOM, TransitionPreset.SPIN, TransitionPreset.TWIRL
    ),
    SHAPE(
        R.string.transitions_shape, TransitionPreset.CIRCLE, TransitionPreset.HEART, TransitionPreset.CLOCK, TransitionPreset.DOORS, TransitionPreset.PIXELS
    ),
    LIGHT(R.string.transitions_light, TransitionPreset.FLASH, TransitionPreset.GLOW, TransitionPreset.BURN, TransitionPreset.GLITCH)
}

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
    // Rests on both clips for a moment, so that it is clear what turns into what.
    val clock = rememberInfiniteTransition(label = "transitions").animateFloat(
        0f, 1f,
        infiniteRepeatable(keyframes {
            durationMillis = 2200
            0f at 600 using LinearEasing
            1f at 1600
        }),
        label = "progress"
    )
    val names = TransitionGroup.entries.map { stringResource(it.title) }
    val groups = remember(names) { TransitionGroup.entries.map { ChoiceGroup(names[it.ordinal], it.kinds.toList()) } }
    val tiles = rememberTileMaker()
    val isPlain = join.transition == TransitionPreset.NONE
    val everywhere = stringResource(R.string.transition_everywhere)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        GroupedChoices(
            groups, join.transition, { it.name },
            before = if (isPlain || onEverywhere == null) null else ({
                ToolActionChip(
                    Icons.Rounded.DoneAll, stringResource(R.string.transition_all), onEverywhere,
                    Modifier.semantics { contentDescription = everywhere }.testTag("transition_everywhere")
                )
            })
        ) { choice ->
            PictureChoice(
                stringResource(choice.title), choice == join.transition, { onChoose(choice) }, Modifier.testTag("transition_${choice.name.lowercase()}"),
                choiceWidth(), 100.dp
            ) {
                MovingPicture(from, Triple(choice, from, to), Modifier.fillMaxSize(), { clock.value }) {
                    when {
                        from == null || to == null -> null
                        choice == TransitionPreset.NONE -> listOf(from, to)
                        else -> tiles.transition(choice, from, to)
                    }
                }
            }
        }
        if (isPlain) PanelLabel(stringResource(R.string.transition_hint), Modifier.padding(vertical = 12.dp))
        else if (join.longestMs > Joins.SHORTEST_MS) {
            val seconds = join.halfMs * 2 / 1000f
            StudioLabeledSlider(
                stringResource(R.string.transition_length), seconds, Joins.SHORTEST_MS / 1000f..join.longestMs / 1000f,
                stringResource(R.string.seconds, "%.1f".format(seconds)), VioletLight, neutral = Joins.SHORTEST_MS / 1000f
            ) { onLength((it * 1000).toLong()) }
        }
    }
}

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
        TransitionPreset.BLUR -> R.string.transition_blur
        TransitionPreset.GLITCH -> R.string.transition_glitch
        TransitionPreset.WHIP_LEFT -> R.string.transition_whip_left
        TransitionPreset.WHIP_RIGHT -> R.string.transition_whip_right
        TransitionPreset.SLIDE_DOWN -> R.string.transition_slide_down
        TransitionPreset.TWIRL -> R.string.transition_twirl
        TransitionPreset.PIXELS -> R.string.transition_pixels
        TransitionPreset.CLOCK -> R.string.transition_clock
        TransitionPreset.DOORS -> R.string.transition_doors
        TransitionPreset.BURN -> R.string.transition_burn
        TransitionPreset.HEART -> R.string.transition_heart
        TransitionPreset.GLOW -> R.string.transition_glow
    }
