package com.trinity.sample.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.engine.Waveform
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.VoicePhase
import com.trinity.sample.ui.viewmodel.VoiceSession
import com.trinity.sample.ui.viewmodel.VoiceState

/** Closing the panel ends the recording and keeps it. [onDone] is called when a recording has ended. */
@Composable
fun VoicePanel(session: VoiceSession, atMs: Long, canBeHeard: Boolean, onDone: () -> Unit) {
    val state by session.state.collectAsState()
    var hasRecorded by remember { mutableStateOf(false) }
    LaunchedEffect(state.phase) {
        if (state.isRecording) hasRecorded = true else if (state.phase == VoicePhase.READY && hasRecorded) onDone()
    }
    DisposableEffect(session) { onDispose { session.stop() } }
    VoiceLayout(state, atMs, if (canBeHeard) session.hasHeadphones() else null) { if (state.phase == VoicePhase.READY) session.record() else session.stop() }
}

/** [hasHeadphones] is null when there is nothing to hear in the video. */
@Composable
fun VoiceLayout(state: VoiceState, atMs: Long, hasHeadphones: Boolean?, onTap: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(20.dp)).background(Glass), contentAlignment = Alignment.Center) {
            if (state.levels.isEmpty()) Text(
                if (state.phase == VoicePhase.READY) stringResource(R.string.voice_starts_at, MediaUtils.formatCompactDuration(atMs)) else stringResource(R.string.voice_get_ready),
                style = MaterialTheme.typography.titleMedium, color = TextSecondary
            ) else SpokenBars(state.levels, Modifier.fillMaxSize())
        }
        RecordButton(state, onTap)
        when {
            state.isRecording -> Text(
                MediaUtils.formatTimeMs(state.levels.size * 1000L / Waveform.PER_SECOND), style = MaterialTheme.typography.titleLarge, color = TextPrimary
            )
            state.phase == VoicePhase.READY -> Text(
                stringResource(R.string.voice_ready), style = MaterialTheme.typography.titleMedium, color = TextPrimary, textAlign = TextAlign.Center
            )
        }
        if (state.phase == VoicePhase.OVERTIME) Text(
            stringResource(R.string.voice_overtime), style = MaterialTheme.typography.bodyLarge, color = SoundAmber, textAlign = TextAlign.Center
        ) else if (hasHeadphones != null) Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(Icons.Rounded.Headphones, null, tint = if (hasHeadphones) SoundAmber else TextSecondary, modifier = Modifier.size(24.dp))
            Text(
                stringResource(if (hasHeadphones) R.string.voice_headphones_on else R.string.voice_headphones_hint),
                style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

/** Record, the countdown, and stop, all in one place, so that the thumb can stay where it is. */
@Composable
private fun RecordButton(state: VoiceState, onTap: () -> Unit) {
    val label = stringResource(
        when (state.phase) {
            VoicePhase.READY -> R.string.voice_record
            VoicePhase.COUNTING -> R.string.voice_no_countdown
            else -> R.string.voice_stop
        }
    )
    val ring by animateFloatAsState(if (state.isRecording) 1f + (state.levels.lastOrNull() ?: 0f) * 0.22f else 1f, tween(60, easing = LinearEasing), label = "voice")
    Box(Modifier.size(104.dp).press(onClick = onTap).semantics { contentDescription = label }.testTag("voice_record"), contentAlignment = Alignment.Center) {
        // Grows with the voice, which shows that the microphone hears it.
        Canvas(Modifier.size(84.dp)) { drawCircle(TextPlum.copy(alpha = 0.4f), size.minDimension / 2 * ring) }
        Box(Modifier.size(84.dp).background(if (state.phase == VoicePhase.COUNTING) Fill.Slate else Fill.Coral, CircleShape), contentAlignment = Alignment.Center) {
            when (state.phase) {
                VoicePhase.READY -> Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(40.dp))
                VoicePhase.COUNTING -> Text("%d".format(state.count), style = MaterialTheme.typography.displaySmall, color = Color.White)
                else -> Box(Modifier.size(30.dp).background(Color.White, RoundedCornerShape(8.dp)))
            }
        }
    }
}

/** What was said last, newest at the end, moving on as one speaks. */
@Composable
private fun SpokenBars(levels: List<Float>, modifier: Modifier) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        val step = 6.dp.toPx()
        val wide = 3.5.dp.toPx()
        val count = (size.width / step).toInt()
        val shown = levels.takeLast(count)
        for (i in 0 until count) {
            val level = shown.getOrNull(i)
            val tall = if (level == null) wide else (level * size.height).coerceIn(wide, size.height)
            val x = if (isRtl) size.width - i * step - wide else i * step
            drawRoundRect(
                if (level == null) Color.White.copy(alpha = 0.2f) else TextPlum, Offset(x, (size.height - tall) / 2), Size(wide, tall), CornerRadius(wide / 2)
            )
        }
    }
}
