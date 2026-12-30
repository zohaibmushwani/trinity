package com.trinity.sample.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.domain.engine.Balance
import com.trinity.sample.domain.engine.MixLimits
import com.trinity.sample.domain.engine.SoundBalance
import com.trinity.sample.domain.engine.mixGroups
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.engine.groupVolume
import com.trinity.sample.engine.isGroupMuted
import com.trinity.sample.ui.components.color
import com.trinity.sample.ui.components.fill
import com.trinity.sample.ui.components.icon
import com.trinity.sample.ui.components.label
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.InkOnSun
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addSoundOfVideo
import com.trinity.sample.ui.viewmodel.clearBeatMarkers
import com.trinity.sample.ui.viewmodel.cutOnBeats
import com.trinity.sample.ui.viewmodel.findBeats
import com.trinity.sample.ui.viewmodel.setBalance
import com.trinity.sample.ui.viewmodel.setDuckLevel
import com.trinity.sample.ui.viewmodel.setDuckMusic
import com.trinity.sample.ui.viewmodel.setGroupVolume
import com.trinity.sample.ui.viewmodel.toggleBeatMarker
import com.trinity.sample.ui.viewmodel.toggleGroup
import kotlin.math.abs
import kotlin.math.log10

/** What the sound panel can do. */
interface SoundActions {
    fun addMusic()
    fun recordVoice()
    fun addEffect()
    fun addFromVideo()
    fun volume(group: MixGroup, volume: Float)
    fun toggle(group: MixGroup)
    fun balance(balance: Balance)
    fun duck(on: Boolean)
    fun duckLevel(level: Float)
    fun findBeats()
    fun markBeat()
    fun cutOnBeats()
    fun clearBeats()
}

@Composable
fun SoundPanel(project: EditorSnapshot, isPlaying: Boolean, viewModel: StudioViewModel, onOpenMusic: () -> Unit, onOpenPanel: (EditorPanel) -> Unit) {
    val context = LocalContext.current
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onOpenPanel(EditorPanel.VOICE) else viewModel.say(R.string.message_microphone_unavailable)
    }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(viewModel::addSoundOfVideo) }
    var measured by remember { mutableStateOf(emptyMap<MixGroup, Float>()) }
    // The volumes of the rows change under the finger; how loud their sounds are does not.
    val content = project.copy(originalVolume = 1f, musicVolume = 1f, voiceVolume = 1f, effectVolume = 1f, duckLevel = 1f)
    LaunchedEffect(content) { measured = SoundBalance.measure(content, viewModel::soundLevels) }
    val actions = object : SoundActions {
        override fun addMusic() = onOpenMusic()
        override fun recordVoice() {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted) onOpenPanel(EditorPanel.VOICE) else microphone.launch(Manifest.permission.RECORD_AUDIO)
        }
        override fun addEffect() = onOpenPanel(EditorPanel.SOUND_EFFECTS)
        override fun addFromVideo() = video.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
        override fun volume(group: MixGroup, volume: Float) = viewModel.setGroupVolume(group, volume)
        override fun toggle(group: MixGroup) = viewModel.toggleGroup(group)
        override fun balance(balance: Balance) = viewModel.setBalance(balance, measured)
        override fun duck(on: Boolean) = viewModel.setDuckMusic(on)
        override fun duckLevel(level: Float) = viewModel.setDuckLevel(level)
        override fun findBeats() = viewModel.findBeats()
        override fun markBeat() = viewModel.toggleBeatMarker()
        override fun cutOnBeats() = viewModel.cutOnBeats()
        override fun clearBeats() = viewModel.clearBeatMarkers()
    }
    SoundPanelLayout(project, measured, rememberLevels(isPlaying) { viewModel.player.soundLevels() }, actions)
}

/** The levels while playing, falling back slowly so that the eye can follow. Read them only while drawing. */
@Composable
private fun rememberLevels(isPlaying: Boolean, read: () -> FloatArray): () -> FloatArray {
    var levels by remember { mutableStateOf(FloatArray(MixGroup.entries.size)) }
    LaunchedEffect(isPlaying) {
        while (isPlaying || levels.any { it > 0.001f }) {
            withFrameNanos { }
            val now = read()
            levels = FloatArray(levels.size) { maxOf(now[it], levels[it] * 0.88f) }
        }
        levels = FloatArray(levels.size)
    }
    return { levels }
}

/** Adding sound on top, and below it one row for every kind of sound with how loud it is. */
@Composable
fun SoundPanelLayout(project: EditorSnapshot, measured: Map<MixGroup, Float>, levels: () -> FloatArray, actions: SoundActions) {
    val groups = remember(project) { project.mixGroups() }
    val hasMusic = MixGroup.MUSIC in groups
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoundCard(Icons.Rounded.MusicNote, stringResource(R.string.sound_card_music), Fill.Amber, InkOnSun, actions::addMusic, Modifier.weight(1f).testTag("audio_open_music"))
            SoundCard(Icons.Rounded.Mic, stringResource(R.string.sound_card_voice), Fill.Rose, Color.White, actions::recordVoice, Modifier.weight(1f).testTag("audio_start_voiceover"))
            SoundCard(Icons.Rounded.AutoAwesome, stringResource(R.string.sound_card_effects), Fill.Violet, Color.White, actions::addEffect, Modifier.weight(1f).testTag("audio_open_effects"))
            SoundCard(Icons.Rounded.VideoFile, stringResource(R.string.sound_card_from_video), Fill.Sky, Color.White, actions::addFromVideo, Modifier.weight(1f).testTag("audio_from_video"))
        }
        if (groups.isNotEmpty()) {
            val loudest = remember(project, measured) { SoundBalance.loudest(project, measured) }
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                groups.forEach { group ->
                    MixRow(
                        group, project.groupVolume(group), project.isGroupMuted(group), group == loudest, { levels()[group.ordinal] },
                        { actions.volume(group, it) }, { actions.toggle(group) }
                    )
                }
            }
        }
        if (measured.keys.count { it != MixGroup.EFFECTS } > 1) ChipRow {
            ToolActionChip(Icons.Rounded.Mic, stringResource(R.string.balance_voice), { actions.balance(Balance.VOICE) }, Modifier.testTag("balance_voice"))
            ToolActionChip(Icons.Rounded.MusicNote, stringResource(R.string.balance_music), { actions.balance(Balance.MUSIC) })
            ToolActionChip(Icons.Rounded.Balance, stringResource(R.string.balance_even), { actions.balance(Balance.EVEN) })
        }
        if (hasMusic && MixGroup.VOICE in groups) Column(
            Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.06f)).padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().toggleable(project.duckMusic, role = Role.Switch, onValueChange = actions::duck).heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.sound_duck), style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                Switch(project.duckMusic, null)
            }
            if (project.duckMusic) {
                val name = stringResource(R.string.duck_amount)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
                    Text(percent(project.duckLevel), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                LevelBar(project.duckLevel, 1f, SoundAmber, name, false, { 0f }, actions::duckLevel, Modifier.testTag("duck_level"))
            }
        }
        if (hasMusic || project.beatMarkersMs.isNotEmpty()) ChipRow {
            if (hasMusic) ToolActionChip(Icons.Rounded.GraphicEq, stringResource(R.string.beats_find), actions::findBeats)
            ToolActionChip(Icons.Rounded.Diamond, stringResource(R.string.beats_mark), actions::markBeat, Modifier.testTag("audio_pin_beat"))
            if (project.beatMarkersMs.isNotEmpty()) {
                if (project.clips.size > 1) ToolActionChip(Icons.Rounded.ContentCut, stringResource(R.string.beats_cut), actions::cutOnBeats)
                ToolActionChip(Icons.Rounded.DeleteOutline, stringResource(R.string.beats_clear), actions::clearBeats)
            }
        }
    }
}

@Composable
private fun ChipRow(chips: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
) { chips() }

@Composable
private fun SoundCard(icon: ImageVector, label: String, fill: Brush, ink: Color, onClick: () -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxHeight().press(onClick = onClick).clip(RoundedCornerShape(20.dp)).background(fill).heightIn(min = 72.dp)) {
        SoundPattern(ink.copy(alpha = 0.13f), Modifier.matchParentSize())
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center)
        }
    }
}

/** One kind of sound: what it is, how loud it is set, and how loud it is right now. */
@Composable
private fun MixRow(
    group: MixGroup, volume: Float, isMuted: Boolean, isLoudest: Boolean, level: () -> Float, onVolume: (Float) -> Unit, onToggle: () -> Unit
) {
    val name = stringResource(group.label)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(40.dp).background(if (isMuted) Fill.Slate else group.fill, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
            Icon(group.icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        // The bar is thinner than the space to touch it, so the name can come close.
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((-6).dp)) {
            Row(Modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        name, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLoudest) Text(
                        stringResource(R.string.mix_loudest), style = MaterialTheme.typography.labelSmall, color = Ink, maxLines = 1,
                        modifier = Modifier.background(group.color, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    if (isMuted) stringResource(R.string.mix_off) else percent(volume), style = MaterialTheme.typography.titleSmall,
                    color = if (isMuted) TextMuted else TextPrimary, maxLines = 1
                )
            }
            LevelBar(volume, MixLimits.TRACK, group.color, stringResource(R.string.mix_volume_of, name), isMuted, level, onVolume, Modifier.testTag("mix_${group.name.lowercase()}"))
        }
        Box(Modifier.size(48.dp).press(onClick = onToggle).testTag("mute_${group.name.lowercase()}"), contentAlignment = Alignment.Center) {
            Box(Modifier.size(40.dp).background(if (isMuted) Color.White else Glass, CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    stringResource(if (isMuted) R.string.mix_unmute else R.string.mix_mute, name), tint = if (isMuted) Ink else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * A bar as long as something is loud, dragged to change it. [level] is the sound right now, 0..1; it moves
 * inside the bar. The small mark is the loudness of the recording itself.
 */
@Composable
internal fun LevelBar(
    value: Float, most: Float, color: Color, label: String, isMuted: Boolean, level: () -> Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val now by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val end by rememberUpdatedState(LocalEndGesture.current)
    fun set(wanted: Float) {
        // It holds for a moment at 100 %.
        val next = wanted.coerceIn(0f, most).let { if (most > 1f && abs(it - 1f) < most * 0.025f) 1f else it }
        if (next != now && (next == 1f || next == 0f)) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        change(next)
    }
    Canvas(
        modifier.fillMaxWidth().height(48.dp)
            .pointerInput(isRtl, most) { detectTapGestures { set((if (isRtl) size.width - it.x else it.x) / size.width * most); end() } }
            .pointerInput(isRtl, most) {
                var at = 0f
                detectHorizontalDragGestures(onDragStart = { at = now }, onDragEnd = { end() }, onDragCancel = { end() }) { pointer, amount ->
                    pointer.consume()
                    at += (if (isRtl) -amount else amount) / size.width * most
                    set(at)
                }
            }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..most)
                setProgress { set(it); end(); true }
            }
    ) {
        val tall = 26.dp.toPx()
        val top = (size.height - tall) / 2
        val round = CornerRadius(tall / 2)
        fun bar(ink: Color, width: Float, inset: Float = 0f) {
            val wide = width.coerceAtLeast(tall) - inset * 2
            drawRoundRect(ink, Offset(if (isRtl) size.width - wide - inset else inset, top + inset), Size(wide, tall - inset * 2), round)
        }
        bar(Color.White.copy(alpha = 0.12f), size.width)
        val filled = value.coerceIn(0f, most) / most * size.width
        if (value > 0f) bar(if (isMuted) Color.White.copy(alpha = 0.18f) else color.copy(alpha = 0.6f), filled)
        // Ears hear steps of loudness, so the bar moves in decibels.
        val loud = level().let { if (it <= 0f) 0f else ((20 * log10(it) + 48) / 48).coerceIn(0f, 1f) }
        if (!isMuted && loud > 0.02f) bar(color, filled * loud, 3.dp.toPx())
        if (most > 1f) {
            val x = size.width / most
            drawRoundRect(
                Color.White.copy(alpha = 0.55f), Offset((if (isRtl) size.width - x else x) - 1.dp.toPx(), top + 7.dp.toPx()),
                Size(2.dp.toPx(), tall - 14.dp.toPx()), CornerRadius(1.dp.toPx())
            )
        }
        val knob = filled.coerceIn(tall / 2, size.width - tall / 2)
        drawRoundRect(
            Color.White.copy(alpha = if (isMuted) 0.5f else 1f), Offset((if (isRtl) size.width - knob else knob) - 4.dp.toPx(), top - 5.dp.toPx()),
            Size(8.dp.toPx(), tall + 10.dp.toPx()), CornerRadius(4.dp.toPx())
        )
    }
}

/** Whether the project has a kind of sound that a voice should stay clear of. */
internal val EditorSnapshot.hasOtherSound: Boolean get() = clips.any { !it.isFreezeFrame && !it.isMuted } || sounds.any { it.kind != SoundKind.VOICE }
