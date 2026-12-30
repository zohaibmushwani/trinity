package com.trinity.sample.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.BundledSound
import com.trinity.sample.data.repository.BundledSounds
import com.trinity.sample.data.repository.SoundSource
import com.trinity.sample.domain.engine.SoundPlace
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.bundledName
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.components.rememberSoundListener
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addSound
import kotlinx.coroutines.launch

private val EffectGroups = listOf(
    Triple("move", R.string.effects_move, Fill.Violet), Triple("tap", R.string.effects_tap, Fill.Sea),
    Triple("sign", R.string.effects_sign, Fill.Amber), Triple("fun", R.string.effects_fun, Fill.Rose)
)

@Composable
fun SoundEffectsPanel(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sounds by remember { mutableStateOf(emptyList<BundledSound>()) }
    LaunchedEffect(Unit) { sounds = BundledSounds.list(context).filterNot { it.isMusic } }
    val listener = rememberSoundListener { viewModel.say(R.string.music_cannot_play) }
    var adding by remember { mutableStateOf(false) }
    SoundEffectsLayout(
        sounds, playingId = (listener.source as? SoundSource.Bundled)?.id?.takeIf { listener.isPlaying }, positionMs = { listener.positionMs },
        onHear = {
            viewModel.player.pause()
            listener.toggle(SoundSource.Bundled(it.id))
        },
        onAdd = { sound ->
            if (!adding) {
                adding = true
                scope.launch {
                    val name = bundledName(sound.id)?.let(context::getString).orEmpty()
                    viewModel.addSound(SoundSource.Bundled(sound.id), name, sound.ms, 0L..sound.ms, SoundPlace.AT_LINE, SoundKind.EFFECT)
                    adding = false
                }
            }
        }
    )
}

/** Tap a tile to hear it, tap its plus to put it at the line. */
@Composable
fun SoundEffectsLayout(
    sounds: List<BundledSound>, playingId: String?, positionMs: () -> Long, onHear: (BundledSound) -> Unit, onAdd: (BundledSound) -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val (group, _, fill) = EffectGroups[tab]
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        // Large text gets wider tabs, which scroll, and fewer tiles beside each other.
        val text = maxOf(1f, LocalDensity.current.fontScale)
        val across = (maxWidth / (150.dp * text)).toInt().coerceAtLeast(1)
        val tabs = maxOf(maxWidth, 78.dp * text * EffectGroups.size)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Tabs(EffectGroups.map { stringResource(it.second) }, tab, { tab = it }, Modifier.horizontalScroll(rememberScrollState()).width(tabs))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sounds.filter { it.group == group }.chunked(across).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { EffectTile(it, fill, it.id == playingId, positionMs, { onHear(it) }, { onAdd(it) }, Modifier.weight(1f)) }
                        repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectTile(
    sound: BundledSound, fill: Brush, isPlaying: Boolean, positionMs: () -> Long, onHear: () -> Unit, onAdd: () -> Unit, modifier: Modifier
) {
    val name = bundledName(sound.id)?.let { stringResource(it) }.orEmpty()
    val hear = stringResource(R.string.effect_hear, name)
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.press(onClick = onHear).clip(shape).background(fill).border(3.dp, if (isPlaying) Color.White else Color.Transparent, shape)
            .heightIn(min = 72.dp).semantics { contentDescription = hear }.testTag("hear_${sound.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            WaveBars(sound.wave, { if (isPlaying) positionMs() / sound.ms.toFloat() else 0f }, Modifier.fillMaxWidth().height(24.dp))
        }
        Box(Modifier.size(56.dp).press(onClick = onAdd).testTag("add_${sound.id}"), contentAlignment = Alignment.Center) {
            Box(Modifier.size(36.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, stringResource(R.string.effect_add, name), tint = Ink, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** The shape of a sound. The part that was played, up to [share], is brighter. */
@Composable
internal fun WaveBars(wave: List<Float>, share: () -> Float, modifier: Modifier) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        if (wave.isEmpty()) return@Canvas
        val step = size.width / wave.size
        val wide = (step * 0.55f).coerceAtMost(3.dp.toPx())
        val played = share()
        wave.forEachIndexed { i, level ->
            val tall = (level * size.height).coerceAtLeast(wide)
            val x = (i + 0.5f) * step - wide / 2
            drawRoundRect(
                Color.White.copy(alpha = if (played > 0f && i <= played * wave.size) 1f else 0.6f),
                Offset(if (isRtl) size.width - x - wide else x, (size.height - tall) / 2), Size(wide, tall), CornerRadius(wide / 2)
            )
        }
    }
}
