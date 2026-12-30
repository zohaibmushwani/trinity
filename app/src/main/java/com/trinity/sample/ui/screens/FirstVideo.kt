package com.trinity.sample.ui.screens

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.domain.engine.GuideStep
import com.trinity.sample.domain.engine.GuideStore
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.components.SpotlightShade
import com.trinity.sample.ui.components.SpotlightTargets
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Ink

/** Remembers the guide on the phone. The screens follow when it changes. */
class SavedGuide(context: Context) : GuideStore {
    private val saved = context.getSharedPreferences("first_video", Context.MODE_PRIVATE)
    private var wasOver by mutableStateOf(saved.getBoolean("over", false))
    private var project by mutableStateOf(saved.getString("project", null))

    override var isOver: Boolean
        get() = wasOver
        set(value) {
            wasOver = value
            saved.edit().putBoolean("over", value).apply()
        }

    override var projectId: String?
        get() = project
        set(value) {
            project = value
            saved.edit().putString("project", value).apply()
        }
}

/** The screen that is open while the guide speaks. */
internal enum class GuidePlace { EDITOR, MUSIC, SAVE }

/** One sentence, and the part of the screen it is about. */
internal data class GuideHint(@StringRes val text: Int, val target: String? = null)

/** What to say now. [find] gives the first of some parts that is on the screen. */
internal fun guideHint(step: GuideStep, place: GuidePlace, find: (List<String>) -> String?): GuideHint {
    fun toolOr(tool: String, @StringRes text: Int): GuideHint =
        find(listOf(tool))?.let { GuideHint(text, it) } ?: find(listOf("tool_back"))?.let { GuideHint(R.string.guide_back, it) } ?: GuideHint(text)
    return when (step) {
        GuideStep.PICK -> GuideHint(R.string.guide_pick, find(listOf("empty_add")))
        GuideStep.TRIM -> find(listOf("trim_start"))?.let { GuideHint(R.string.guide_trim, it) } ?: GuideHint(R.string.guide_trim_select, find(listOf("timeline")))
        GuideStep.WORDS -> when {
            find(listOf("panel_text", "panel_caption")) != null -> GuideHint(R.string.guide_words_type)
            find(listOf("tool_add_text")) != null -> GuideHint(R.string.guide_words_add, "tool_add_text")
            else -> toolOr("tool_text", R.string.guide_words)
        }
        GuideStep.MUSIC -> when {
            place == GuidePlace.MUSIC -> GuideHint(R.string.guide_music_use)
            find(listOf("panel_sound")) != null -> GuideHint(R.string.guide_music_add)
            else -> toolOr("tool_sound", R.string.guide_music)
        }
        GuideStep.SAVE -> if (place == GuidePlace.SAVE) GuideHint(R.string.guide_save_start) else GuideHint(R.string.guide_save, find(listOf("save")))
        GuideStep.DONE -> GuideHint(R.string.guide_done)
    }
}

/**
 * Lies over the real app and lets every touch through, so nobody can get stuck in it. It only goes
 * on when the user really did the thing.
 */
@Composable
internal fun GuideOverlay(step: GuideStep, place: GuidePlace, targets: SpotlightTargets, onSamples: () -> Unit, onEnd: () -> Unit) {
    val hint = guideHint(step, place, targets::find)
    // The row of tools scrolls to the one that is meant.
    LaunchedEffect(hint.target) { targets.wanted = hint.target }
    val target = hint.target?.let(targets::placeOf)
    SpotlightShade(target)
    if (step == GuideStep.DONE) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) { DoneCard(onEnd) }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val gap = 18.dp
        val top = target?.let { with(density) { it.top.toDp() } }
        val bottom = target?.let { with(density) { it.bottom.toDp() } }
        val isBelow = top != null && bottom != null && maxHeight - bottom > top
        // Beside its target, where there is more room, and never on top of it.
        val space = when {
            top == null || bottom == null -> Modifier.fillMaxSize().safeDrawingPadding().padding(top = 64.dp)
            isBelow -> Modifier.fillMaxSize().padding(top = bottom + gap)
            else -> Modifier.fillMaxWidth().heightIn(max = (top - gap).coerceAtLeast(120.dp)).fillMaxSize()
        }
        Box(space, contentAlignment = if (top == null || isBelow) Alignment.TopCenter else Alignment.BottomCenter) {
            HintBubble(step, stringResource(hint.text), onSamples.takeIf { step == GuideStep.PICK }, onEnd)
        }
    }
}

@Composable
private fun HintBubble(step: GuideStep, text: String, onSamples: (() -> Unit)?, onSkip: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.padding(horizontal = 16.dp).widthIn(max = 440.dp).fillMaxWidth().shadow(18.dp, shape).background(Color.White, shape)
            .verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp).testTag("guide_hint")
    ) {
        Text(
            text, style = MaterialTheme.typography.titleLarge, color = Ink,
            modifier = Modifier.padding(end = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (onSamples != null) BigButton(
            stringResource(R.string.guide_pick_samples), onSamples, Modifier.padding(top = 12.dp, end = 8.dp).testTag("guide_samples"), fill = Fill.Violet, height = 48.dp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            val count = GuideStep.entries.size - 1
            val where = stringResource(R.string.guide_step, step.ordinal + 1, count)
            Row(Modifier.weight(1f).clearAndSetSemantics { contentDescription = where }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(count) { i ->
                    val wide by animateDpAsState(if (i == step.ordinal) 22.dp else 8.dp, label = "step")
                    Box(Modifier.size(wide, 8.dp).background(if (i <= step.ordinal) Fill.Violet else Fill.Clear, CircleShape).border(1.dp, Ink.copy(alpha = 0.12f), CircleShape))
                }
            }
            Box(Modifier.heightIn(min = 48.dp).press(onClick = onSkip).padding(horizontal = 12.dp).testTag("guide_skip"), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.guide_skip), style = MaterialTheme.typography.labelLarge, color = Ink.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun DoneCard(onEnd: () -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    Column(
        Modifier.widthIn(max = 380.dp).shadow(24.dp, shape).background(Color.White, shape).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BrandMark(Modifier.size(64.dp))
        Text(stringResource(R.string.guide_done), style = MaterialTheme.typography.headlineMedium, color = Ink, textAlign = TextAlign.Center)
        Text(stringResource(R.string.guide_done_detail), style = MaterialTheme.typography.bodyLarge, color = Ink.copy(alpha = 0.8f), textAlign = TextAlign.Center)
        BigButton(stringResource(R.string.action_done), onEnd, Modifier.fillMaxWidth().testTag("guide_done"))
    }
}
