package com.trinity.sample.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.domain.engine.MixLimits
import com.trinity.sample.engine.Waveform
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val LongestFadeMs = 5000L

/**
 * Everything about one sound in one place: its own wave, which grows with the volume, the fades as
 * two dots dragged on that wave, and the volume up to three times as loud.
 */
@Composable
fun SoundShaper(
    path: String, sourceMs: Long, fromMs: Long, toMs: Long, lengthMs: Long, volume: Float, muted: Boolean,
    fadeInMs: Long, fadeOutMs: Long, load: suspend (String) -> List<Float>,
    onVolume: (Float) -> Unit, onFades: (Long, Long) -> Unit, onToggleMute: () -> Unit, onReset: () -> Unit
) {
    var levels by remember(path) { mutableStateOf(emptyList<Float>()) }
    LaunchedEffect(path) { levels = load(path) }
    val end = LocalEndGesture.current
    val longest = (lengthMs / 2).coerceIn(1L, LongestFadeMs)
    val heard = if (muted) 0f else volume
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Wave(levels, sourceMs, fromMs, toMs, lengthMs, heard, fadeInMs, fadeOutMs, longest, onFades, end)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(fadeText(R.string.fade_in, fadeInMs), style = MaterialTheme.typography.labelLarge, color = TextSecondary, modifier = Modifier.weight(1f))
            Text(fadeText(R.string.fade_out, fadeOutMs), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        }
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StudioSlider(heard, 0f..MixLimits.ITEM, SoundAmber, stringResource(R.string.volume), onVolume, end, Modifier.weight(1f), 1f)
            Text(percent(heard), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            ToolActionChip(
                if (muted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                stringResource(if (muted) R.string.tool_unmute else R.string.tool_mute), onToggleMute, Modifier.testTag("clip_mute")
            )
            ToolActionChip(Icons.Rounded.GraphicEq, stringResource(R.string.sound_soft_ends), {
                onFades(minOf(1000L, longest), minOf(1000L, longest))
                end()
            }, Modifier.testTag("sound_soft_ends"))
            ToolActionChip(Icons.Rounded.Refresh, stringResource(R.string.sound_reset), {
                onReset()
                end()
            })
        }
    }
}

@Composable
private fun fadeText(name: Int, ms: Long) = stringResource(name) + "  " + stringResource(R.string.seconds, "%.1f".format(ms / 1000f))

@Composable
private fun Wave(
    levels: List<Float>, sourceMs: Long, fromMs: Long, toMs: Long, lengthMs: Long, volume: Float,
    fadeInMs: Long, fadeOutMs: Long, longest: Long, onFades: (Long, Long) -> Unit, onEnd: () -> Unit
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fades by rememberUpdatedState(fadeInMs to fadeOutMs)
    val change by rememberUpdatedState(onFades)
    val done by rememberUpdatedState(onEnd)
    val inName = stringResource(R.string.fade_in)
    val outName = stringResource(R.string.fade_out)
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(92.dp).clip(RoundedCornerShape(20.dp)).background(Glass)) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(lengthMs, longest, isRtl) {
                val edge = 24.dp.toPx()
                var start = true
                var x = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        x = if (isRtl) size.width - it.x else it.x
                        // The nearer dot is the one that moves.
                        val wide = size.width - edge * 2
                        val inAt = edge + wide * fades.first / lengthMs
                        val outAt = edge + wide * (1f - fades.second.toFloat() / lengthMs)
                        start = abs(x - inAt) <= abs(x - outAt)
                    },
                    onDragEnd = { done() }, onDragCancel = { done() }
                ) { pointer, amount ->
                    pointer.consume()
                    x += if (isRtl) -amount else amount
                    val share = ((x - edge) / (size.width - edge * 2)).coerceIn(0f, 1f)
                    val ms = ((if (start) share else 1 - share) * lengthMs).roundToInt().toLong().coerceIn(0L, longest)
                    if (start) change(ms, fades.second) else change(fades.first, ms)
                }
            }.testTag("sound_wave")
        ) {
            val edge = 24.dp.toPx()
            val wide = size.width - edge * 2
            val fadeIn = fadeInMs.toFloat() / lengthMs.coerceAtLeast(1L)
            val fadeOut = fadeOutMs.toFloat() / lengthMs.coerceAtLeast(1L)
            fun place(share: Float) = (edge + wide * share).let { if (isRtl) size.width - it else it }
            fun loud(share: Float): Float {
                var gain = 1f
                if (share < fadeIn) gain *= sin(share / fadeIn * 1.5708f)
                if (1 - share < fadeOut) gain *= sin((1 - share) / fadeOut * 1.5708f)
                return gain
            }
            val gap = 5.dp.toPx()
            val count = (wide / gap).toInt()
            val source = sourceMs.coerceAtLeast(1L).toFloat()
            val bars = Waveform.slice(levels, fromMs / source, toMs / source, count)
            for (i in 0 until count) {
                val share = (i + 0.5f) / count
                val level = bars.getOrElse(i) { 0f }
                val tall = (level * loud(share) * volume * size.height * 0.45f).coerceIn(3.dp.toPx(), size.height * 0.86f)
                drawRoundRect(
                    SoundAmber.copy(alpha = if (volume == 0f) 0.25f else 0.85f), Offset(place(share) - 1.5.dp.toPx(), (size.height - tall) / 2),
                    Size(3.dp.toPx(), tall), CornerRadius(1.5.dp.toPx())
                )
            }
            // The fades, drawn as the path the loudness follows.
            val top = 18.dp.toPx()
            val bottom = size.height - 8.dp.toPx()
            val line = Path().apply {
                moveTo(place(0f), if (fadeIn > 0f) bottom else top)
                for (i in 1..12) if (fadeIn > 0f) lineTo(place(fadeIn * i / 12), bottom - (bottom - top) * loud(fadeIn * i / 12))
                lineTo(place(1 - fadeOut), top)
                for (i in 1..12) if (fadeOut > 0f) {
                    val share = 1 - fadeOut + fadeOut * i / 12
                    lineTo(place(share), bottom - (bottom - top) * loud(share))
                }
            }
            drawPath(line, Color.White, style = Stroke(2.dp.toPx()))
            for (share in listOf(fadeIn, 1 - fadeOut)) {
                drawCircle(Color.White, 11.dp.toPx(), Offset(place(share), top))
                drawCircle(SoundAmber, 5.dp.toPx(), Offset(place(share), top))
            }
        }
        // The same two settings for a screen reader.
        Row(Modifier.fillMaxSize()) {
            for ((name, value, set) in listOf(
                Triple(inName, fadeInMs, { ms: Long -> change(ms, fades.second) }),
                Triple(outName, fadeOutMs, { ms: Long -> change(fades.first, ms) })
            )) Box(
                Modifier.weight(1f).fillMaxSize().semantics {
                    contentDescription = name
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..longest.toFloat())
                    setProgress { set(it.toLong().coerceIn(0L, longest)); done(); true }
                }
            )
        }
    }
}
