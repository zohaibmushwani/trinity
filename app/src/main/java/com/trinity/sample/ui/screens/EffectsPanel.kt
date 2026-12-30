package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.engine.TileMaker
import com.trinity.sample.ui.components.ChoiceGroup
import com.trinity.sample.ui.components.GroupedChoices
import com.trinity.sample.ui.components.MovingPicture
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.choiceWidth
import com.trinity.sample.ui.components.rememberTileMaker
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.chooseEffect
import com.trinity.sample.ui.viewmodel.effectAt
import com.trinity.sample.ui.viewmodel.removeEffectHere
import com.trinity.sample.ui.viewmodel.setEffectStrength

private val VioletLight = Color(0xFFB98CFF)

@Composable
internal fun EffectsTool(state: StudioUiState, viewModel: StudioViewModel, position: State<Long>, frame: Bitmap?) {
    val here by remember(state) { derivedStateOf { state.effectAt(position.value) } }
    EffectsPanel(
        state.effects, here, state.appliedEffects.isNotEmpty(), frame, viewModel::chooseEffect, viewModel::removeEffectHere,
        { strength -> here?.let { viewModel.setEffectStrength(it.id, strength) } }, viewModel::clearEffects
    )
}

internal enum class EffectGroup(@StringRes val title: Int, vararg val types: GlEffectType) {
    BEAT(
        R.string.effects_beat, GlEffectType.HEARTBEAT, GlEffectType.ZOOM_IN_OUT, GlEffectType.SHAKE, GlEffectType.SOUL_SCALE, GlEffectType.FLASH_WHITE,
        GlEffectType.STROBE
    ),
    SCREEN(R.string.effects_screen, GlEffectType.GLITCH, GlEffectType.RED_BLUE_VERTIGO, GlEffectType.X_SIGNAL, GlEffectType.RAINBOW_EDGES, GlEffectType.PIXELS),
    FILM(
        R.string.effects_film, GlEffectType.OLD_FILM, GlEffectType.VINTAGE_70S, GlEffectType.LIGHT_LEAK, GlEffectType.GRAIN, GlEffectType.COMIC,
        GlEffectType.NIGHT_VISION
    ),
    AIR(R.string.effects_air, GlEffectType.SNOW, GlEffectType.RAIN, GlEffectType.SPARKLE),
    SHAPES(R.string.effects_shapes, GlEffectType.MIRROR, GlEffectType.KALEIDOSCOPE, GlEffectType.FISH_EYE, GlEffectType.BLUR_SPLIT, GlEffectType.MONO_SPLIT),
    COPIES(R.string.effects_copies, GlEffectType.SPLIT_2, GlEffectType.SPLIT_3, GlEffectType.SPLIT_4, GlEffectType.SPLIT_6, GlEffectType.SPLIT_9)
}

/** Stands for no effect, before the others. */
private val NoEffect = EffectPreset(0, "", "", "", "")

/** Every choice shows the effect on [frame], a picture of the user's own video. [here] is the effect at the playhead. */
@Composable
internal fun EffectsPanel(
    effects: List<EffectPreset>,
    here: EffectSegment?,
    hasAny: Boolean,
    frame: Bitmap?,
    onChoose: (EffectPreset) -> Unit,
    onRemove: () -> Unit,
    onStrength: (Float) -> Unit,
    onRemoveAll: () -> Unit
) {
    val names = EffectGroup.entries.map { stringResource(it.title) }
    val groups = remember(effects, names) {
        EffectGroup.entries.mapIndexed { i, group ->
            val items = group.types.mapNotNull { type -> effects.find { it.effectType == type } }
            ChoiceGroup(names[i], if (i == 0) listOf(NoEffect) + items else items)
        }.filter { it.items.isNotEmpty() }
    }
    val phase = rememberInfiniteTransition(label = "effects").animateFloat(
        0f, 1f, infiniteRepeatable(tween(TileMaker.EFFECT_MS, easing = LinearEasing)), label = "phase"
    )
    val tiles = rememberTileMaker()
    val chosen = here?.preset?.effectType ?: GlEffectType.NONE
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        GroupedChoices(groups, groups.flatMap { it.items }.find { it.effectType == chosen }, { it.id }) { effect ->
            val isNone = effect === NoEffect
            PictureChoice(
                if (isNone) stringResource(R.string.effect_none) else effect.name, effect.effectType == chosen, { if (isNone) onRemove() else onChoose(effect) },
                Modifier.testTag("effect_card_${effect.id}"), choiceWidth(), 100.dp
            ) {
                MovingPicture(frame, effect.id to frame, Modifier.fillMaxSize(), { phase.value }) {
                    if (frame == null || isNone) null else tiles.effect(effect.effectType, frame)
                }
            }
        }
        when {
            here != null && chosen.hasStrength -> StudioLabeledSlider(
                stringResource(R.string.effect_strength), here.strength, 0f..1f, percent(here.strength), VioletLight, onValueChange = onStrength
            )
            hasAny -> ToolActionChip(
                Icons.Rounded.DeleteOutline, stringResource(R.string.effects_clear), onRemoveAll,
                Modifier.align(Alignment.CenterHorizontally).testTag("effects_clear")
            )
            else -> PanelLabel(stringResource(R.string.effects_hint), Modifier.padding(vertical = 12.dp))
        }
    }
}
