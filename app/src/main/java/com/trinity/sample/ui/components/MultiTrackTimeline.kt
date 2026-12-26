package com.trinity.sample.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.model.VoiceoverTrack
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.ui.theme.AmberAudio
import com.trinity.sample.ui.theme.AmberAudioContainer
import com.trinity.sample.ui.theme.CoralRecord
import com.trinity.sample.ui.theme.CyanAccent
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.theme.StudioHairline
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.VioletFx
import com.trinity.sample.ui.theme.VioletFxContainer

/**
 * CapCut-style stacked multi-track timeline using density-independent [dpPerSecond] scaling
 * and [IntrinsicSize.Min] playhead bounding (verified via native Robolectric visual snapshots).
 */
@Composable
fun MultiTrackTimeline(
    clips: List<MediaClip>,
    selectedClipIndex: Int,
    effects: List<EffectSegment>,
    textOverlays: List<TextOverlayItem>,
    captions: List<CaptionItem>,
    stickers: List<StickerOverlayItem>,
    pipOverlays: List<PipOverlayItem>,
    selectedMusic: MusicTrack?,
    bgmPeaks: List<Float>,
    voiceovers: List<VoiceoverTrack>,
    beatMarkersMs: List<Long>,
    playheadMs: Long,
    totalDurationMs: Long,
    onSelectClip: (Int) -> Unit,
    onSeekMs: (Long) -> Unit,
    onBeatMarkerClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeTotalMs = totalDurationMs.coerceAtLeast(3000L)
    var dpPerSecond by remember { mutableFloatStateOf(46f) }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val pxPerSecond = dpPerSecond * density.density

    val timelineWidthDp: Dp = ((safeTotalMs / 1000f) * dpPerSecond).coerceAtLeast(320f).dp
    val playheadXDp: Dp = ((playheadMs.coerceIn(0L, safeTotalMs) / 1000f) * dpPerSecond).dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioDock)
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) {
                        dpPerSecond = (dpPerSecond * zoom).coerceIn(28f, 110f)
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Box(modifier = Modifier.width(timelineWidthDp).height(IntrinsicSize.Min)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 1. Time Ruler + Beat Marker diamonds separated cleanly
                    TimeRulerRow(
                        totalMs = safeTotalMs,
                        dpPerSecond = dpPerSecond,
                        pxPerSecond = pxPerSecond,
                        beatMarkersMs = beatMarkersMs,
                        onSeekMs = onSeekMs,
                        onBeatMarkerClick = onBeatMarkerClick,
                        modifier = Modifier.fillMaxWidth().height(26.dp)
                    )

                    Spacer(Modifier.height(4.dp))

                    // 2. Primary Video Filmstrip Lane
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) {
                        clips.forEachIndexed { idx, clip ->
                            val clipWidthDp = ((clip.effectiveDurationMs / 1000f) * dpPerSecond).coerceAtLeast(64f).dp
                            FilmstripClipBlock(
                                clip = clip,
                                isSelected = idx == selectedClipIndex,
                                widthDp = clipWidthDp,
                                onClick = { onSelectClip(idx) }
                            )
                            if (idx < clips.lastIndex) {
                                TransitionBadge(
                                    transition = clip.transitionAfter,
                                    modifier = Modifier.offset(x = (-9).dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(5.dp))

                    // 3. FX & Shader Span Lane
                    if (effects.isNotEmpty()) {
                        TimelineOverlayLane(
                            totalMs = safeTotalMs,
                            dpPerSecond = dpPerSecond,
                            height = 22.dp,
                            items = effects.map { seg ->
                                LanePill(
                                    label = seg.preset.name,
                                    startMs = seg.startMs,
                                    endMs = seg.endMs,
                                    color = seg.preset.accentColor.copy(alpha = 0.95f),
                                    bgColor = VioletFxContainer
                                )
                            },
                            onSeekMs = onSeekMs
                        )
                        Spacer(Modifier.height(4.dp))
                    }

                    // 4. Text / Captions / Stickers / PIP Lane
                    val overlayPills = remember(textOverlays, captions, stickers, pipOverlays) {
                        buildList {
                            textOverlays.forEach {
                                add(LanePill("T ${it.text.take(10)}", it.startMs, it.endMs, AmberAudio, AmberAudioContainer))
                            }
                            captions.forEach {
                                add(LanePill("CC ${it.text.take(10)}", it.startMs, it.endMs, CyanAccent, Color(0xFF103432)))
                            }
                            stickers.forEach {
                                add(LanePill("${it.glyph} ${it.label}", it.startMs, it.endMs, CoralRecord, Color(0xFF3E1520)))
                            }
                            pipOverlays.forEach {
                                add(LanePill("PIP ${it.displayName.take(8)}", it.startMs, it.endMs, VioletFx, VioletFxContainer))
                            }
                        }
                    }
                    if (overlayPills.isNotEmpty()) {
                        TimelineOverlayLane(
                            totalMs = safeTotalMs,
                            dpPerSecond = dpPerSecond,
                            height = 22.dp,
                            items = overlayPills,
                            onSeekMs = onSeekMs
                        )
                        Spacer(Modifier.height(4.dp))
                    }

                    // 5. Audio Waveform & Voiceover Lane
                    AudioWaveformLane(
                        selectedMusic = selectedMusic,
                        bgmPeaks = bgmPeaks,
                        voiceovers = voiceovers,
                        beatMarkersMs = beatMarkersMs,
                        totalMs = safeTotalMs,
                        dpPerSecond = dpPerSecond,
                        onSeekMs = onSeekMs
                    )
                }

                // Bounded playhead needle matching exact height of timeline tracks
                Box(
                    modifier = Modifier
                        .offset(x = playheadXDp - 1.dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(Color.White)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .offset(x = (-3.5).dp, y = (-2).dp)
                            .background(Color.White, CircleShape)
                    )
                }
            }
        }
    }
}

private data class LanePill(
    val label: String,
    val startMs: Long,
    val endMs: Long,
    val color: Color,
    val bgColor: Color
)

@Composable
private fun TimeRulerRow(
    totalMs: Long,
    dpPerSecond: Float,
    pxPerSecond: Float,
    beatMarkersMs: List<Long>,
    onSeekMs: (Long) -> Unit,
    onBeatMarkerClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .pointerInput(totalMs, pxPerSecond) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.pressed) {
                            val sec = (change.position.x / pxPerSecond).coerceAtLeast(0f)
                            onSeekMs((sec * 1000f).toLong().coerceIn(0L, totalMs))
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val totalSec = (totalMs / 1000f).toInt() + 1
            for (s in 0..totalSec) {
                val x = s * pxPerSecond
                if (x > size.width) break
                drawLine(
                    color = if (s % 2 == 0) StudioOutline else StudioHairline,
                    start = Offset(x, size.height - 9f),
                    end = Offset(x, size.height),
                    strokeWidth = if (s % 2 == 0) 2.5f else 1.5f
                )
            }
            // Place beat diamonds along bottom tick track so they never overlap text labels
            beatMarkersMs.forEach { ms ->
                val bx = (ms / 1000f) * pxPerSecond
                if (bx in 0f..size.width) {
                    val cy = size.height - 5f
                    val diamond = Path().apply {
                        moveTo(bx, cy - 5f)
                        lineTo(bx + 5f, cy)
                        lineTo(bx, cy + 5f)
                        lineTo(bx - 5f, cy)
                        close()
                    }
                    drawPath(diamond, color = AmberAudio)
                }
            }
        }
        val stepSec = if (dpPerSecond < 36f) 4 else 2
        val totalSec = (totalMs / 1000f).toInt()
        for (s in 0..totalSec step stepSec) {
            val xDp = (s * dpPerSecond).dp
            Text(
                text = "${s}s",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextMuted,
                modifier = Modifier.offset(x = xDp + 2.dp, y = 0.dp)
            )
        }
        beatMarkersMs.forEach { ms ->
            val bxDp = ((ms / 1000f) * dpPerSecond).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = bxDp - 8.dp)
                    .size(16.dp)
                    .clickable { onBeatMarkerClick(ms) }
            )
        }
    }
}

@Composable
private fun FilmstripClipBlock(
    clip: MediaClip,
    isSelected: Boolean,
    widthDp: Dp,
    onClick: () -> Unit
) {
    var frames by remember(clip.id, clip.safeTrimStartMs, clip.safeTrimEndMs) {
        mutableStateOf<List<Bitmap>>(emptyList())
    }
    val frameCount = ((widthDp.value / 42f).toInt()).coerceIn(2, 10)
    LaunchedEffect(clip.id, clip.safeTrimStartMs, clip.safeTrimEndMs, frameCount) {
        frames = FilmstripCache.getClipFilmstrip(clip, frameCount)
    }

    val borderColor = if (isSelected) Color.White else StudioOutline
    val borderWidth = if (isSelected) 2.dp else 0.75.dp

    Box(
        modifier = Modifier
            .width(widthDp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(StudioSurfaceBright)
            .border(borderWidth, borderColor, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .testTag("timeline_clip_${clip.displayName.lowercase().replace(' ', '_')}")
    ) {
        if (frames.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxSize()) {
                frames.forEach { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.24f)))
        if (isSelected) {
            Box(modifier = Modifier.align(Alignment.CenterStart).width(6.dp).fillMaxHeight().background(Color.White))
            Box(modifier = Modifier.align(Alignment.CenterEnd).width(6.dp).fillMaxHeight().background(Color.White))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 9.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.70f))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            if (clip.isFreezeFrame) {
                Icon(Icons.Rounded.AcUnit, "Freeze", tint = CyanAccent, modifier = Modifier.size(10.dp))
            }
            Text(
                text = clip.displayName,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (clip.speed != 1.0f || clip.speedCurve != SpeedCurvePreset.NONE) {
                Text(
                    text = if (clip.speedCurve != SpeedCurvePreset.NONE) clip.speedCurve.label else "${clip.speed}x",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    color = AmberAudio
                )
            }
        }
        if (clip.keyframes.isNotEmpty()) {
            val effDur = clip.effectiveDurationMs.coerceAtLeast(100L)
            clip.keyframes.forEach { kf ->
                val frac = (kf.timeOffsetMs.toFloat() / effDur).coerceIn(0.05f, 0.95f)
                Icon(
                    imageVector = Icons.Rounded.Diamond,
                    contentDescription = "Keyframe",
                    tint = AmberAudio,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (widthDp * frac) - 6.dp, y = (-2).dp)
                        .size(11.dp)
                )
            }
        }
    }
}

@Composable
private fun TransitionBadge(transition: TransitionPreset, modifier: Modifier = Modifier) {
    val active = transition != TransitionPreset.NONE
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(18.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) CyanAccent else StudioSurfaceHigh)
            .border(1.dp, if (active) Color.White else StudioOutline, RoundedCornerShape(4.dp))
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = transition.label,
            tint = if (active) Color.Black else TextMuted,
            modifier = Modifier.size(10.dp)
        )
    }
}

@Composable
private fun TimelineOverlayLane(
    totalMs: Long,
    dpPerSecond: Float,
    height: Dp,
    items: List<LanePill>,
    onSeekMs: (Long) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(StudioSurfaceHigh.copy(alpha = 0.55f))
    ) {
        items.forEach { item ->
            val leftDp = ((item.startMs.coerceIn(0L, totalMs) / 1000f) * dpPerSecond).dp
            val spanMs = (item.endMs - item.startMs).coerceAtLeast(450L)
            val widthDp = ((spanMs / 1000f) * dpPerSecond).coerceAtLeast(52f).dp
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .offset(x = leftDp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(item.bgColor)
                    .border(0.8.dp, item.color, RoundedCornerShape(4.dp))
                    .clickable { onSeekMs(item.startMs) }
                    .padding(horizontal = 5.dp)
            ) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                    color = item.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AudioWaveformLane(
    selectedMusic: MusicTrack?,
    bgmPeaks: List<Float>,
    voiceovers: List<VoiceoverTrack>,
    beatMarkersMs: List<Long>,
    totalMs: Long,
    dpPerSecond: Float,
    onSeekMs: (Long) -> Unit
) {
    if (selectedMusic == null && voiceovers.isEmpty()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(StudioSurfaceHigh.copy(alpha = 0.55f))
                .padding(horizontal = 8.dp)
        ) {
            Icon(Icons.Outlined.MusicNote, null, tint = TextMuted, modifier = Modifier.size(12.dp))
            Text("Add audio or voiceover for waveform & beats", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted)
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
        if (selectedMusic != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(CyanAccent.copy(alpha = 0.14f))
                    .border(0.8.dp, CyanAccent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp)) {
                    val bars = if (bgmPeaks.isNotEmpty()) bgmPeaks else List(48) { 0.25f }
                    val step = size.width / bars.size.coerceAtLeast(1)
                    bars.forEachIndexed { idx, amp ->
                        val barH = size.height * amp.coerceIn(0.12f, 1f)
                        val x = idx * step + step * 0.25f
                        drawRoundRect(
                            color = CyanAccent.copy(alpha = 0.65f),
                            topLeft = Offset(x, size.height - barH),
                            size = Size((step * 0.52f).coerceAtLeast(2f), barH),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                    beatMarkersMs.forEach { ms ->
                        val bx = (ms.toFloat() / totalMs.coerceAtLeast(1L)) * size.width
                        if (bx in 0f..size.width) {
                            drawLine(AmberAudio, Offset(bx, 0f), Offset(bx, size.height), strokeWidth = 2.5f)
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Outlined.GraphicEq, null, tint = CyanAccent, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = selectedMusic.title,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (voiceovers.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(StudioSurfaceHigh.copy(alpha = 0.5f))
            ) {
                voiceovers.forEach { vo ->
                    val leftDp = ((vo.startOffsetMs / 1000f) * dpPerSecond).dp
                    val widthDp = ((vo.durationMs / 1000f) * dpPerSecond).coerceAtLeast(52f).dp
                    Box(
                        modifier = Modifier
                            .offset(x = leftDp)
                            .width(widthDp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(CoralRecord.copy(alpha = 0.25f))
                            .border(0.8.dp, CoralRecord, RoundedCornerShape(4.dp))
                            .clickable { onSeekMs(vo.startOffsetMs) }
                            .padding(horizontal = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
                            Icon(Icons.Rounded.Mic, null, tint = CoralRecord, modifier = Modifier.size(10.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(vo.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextPrimary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
