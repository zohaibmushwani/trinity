package com.trinity.sample.ui.screens

import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.SoundAmberContainer
import com.trinity.sample.ui.theme.SoundAmberText
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay


@Composable
fun MusicScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var previewingTrackId by remember { mutableStateOf<String?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewPositionMs by remember { mutableLongStateOf(0L) }
    var levels by remember { mutableStateOf(emptyList<Float>()) }
    var trimStartMs by remember { mutableLongStateOf(0L) }
    var trimEndMs by remember { mutableLongStateOf(15_000L) }

    val mediaPlayer = remember { MediaPlayer() }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAudioUri(uri)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    fun togglePreview(track: MusicTrack) {
        if (previewingTrackId == track.id && isPreviewPlaying) {
            runCatching { mediaPlayer.pause() }
            isPreviewPlaying = false
            return
        }
        runCatching {
            if (previewingTrackId != track.id) {
                mediaPlayer.reset()
                mediaPlayer.setDataSource(track.path)
                mediaPlayer.isLooping = true
                mediaPlayer.prepare()
                previewingTrackId = track.id
                trimStartMs = track.startMs
                trimEndMs = track.endMs
            }
            mediaPlayer.seekTo(trimStartMs.toInt())
            mediaPlayer.start()
            isPreviewPlaying = true
        }
    }

    LaunchedEffect(previewingTrackId) {
        levels = emptyList()
        state.musicLibrary.find { it.id == previewingTrackId }?.let { levels = viewModel.soundLevels(it.path) }
    }

    LaunchedEffect(isPreviewPlaying, previewingTrackId) {
        while (isPreviewPlaying) {
            previewPositionMs = runCatching { mediaPlayer.currentPosition.toLong() }.getOrDefault(0L)
            if (previewPositionMs >= trimEndMs && trimEndMs > trimStartMs) {
                runCatching { mediaPlayer.seekTo(trimStartMs.toInt()) }
            }
            delay(100L)
        }
    }

    MusicLayout(
        tracks = state.musicLibrary,
        openTrackId = previewingTrackId,
        isPlaying = isPreviewPlaying,
        positionMs = previewPositionMs,
        levels = levels,
        part = trimStartMs..trimEndMs,
        onBack = onBack,
        onImport = { audioPicker.launch(arrayOf("audio/*")) },
        onPlay = ::togglePreview,
        onPart = {
            trimStartMs = it.first
            trimEndMs = it.last
        },
        onAdd = { track, part ->
            viewModel.addMusic(track, part.first, part.last)
            onBack()
        }
    )
}

@Composable
fun MusicLayout(
    tracks: List<MusicTrack>,
    openTrackId: String?,
    isPlaying: Boolean,
    positionMs: Long,
    levels: List<Float>,
    part: LongRange,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onPlay: (MusicTrack) -> Unit,
    onPart: (LongRange) -> Unit,
    onAdd: (MusicTrack, LongRange) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val shown = remember(tracks, searchQuery) {
        tracks.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) || it.artist.contains(searchQuery.trim(), ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize().background(StudioBackground).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("music_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = TextPrimary)
            }
            Text(stringResource(R.string.title_music), style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.padding(start = 4.dp))
        }
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "import") {
                BigButton(
                    stringResource(R.string.action_import_audio), onImport, Modifier.fillMaxWidth().testTag("import_audio_button"),
                    Icons.Rounded.LibraryMusic, SoundAmber, TextPrimary
                )
            }
            // A short list is quicker to read than to search.
            if (tracks.size > 6) item(key = "search") {
                OutlinedTextField(
                    searchQuery, { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.hint_search_music)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true, shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("music_search_input")
                )
            }
            if (shown.isEmpty()) item(key = "empty") {
                Text(
                    stringResource(if (tracks.isEmpty()) R.string.music_empty else R.string.music_not_found),
                    style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                )
            }
            items(shown, key = { it.id }) { track ->
                TrackRow(track, track.id == openTrackId, isPlaying, positionMs, levels, part, onPlay, onPart, onAdd)
            }
        }
    }
}

/** Tap a song to hear it. The open song shows its sound and which part to use. */
@Composable
private fun TrackRow(
    track: MusicTrack, isOpen: Boolean, isPlaying: Boolean, positionMs: Long, levels: List<Float>, part: LongRange,
    onPlay: (MusicTrack) -> Unit, onPart: (LongRange) -> Unit, onAdd: (MusicTrack, LongRange) -> Unit
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (isOpen) SoundAmberContainer else Color.Transparent)
            .animateContentSize().testTag("music_track_${track.id}")
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { onPlay(track) }.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(52.dp).background(if (isOpen) SoundAmber else SoundAmberContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                val playing = isOpen && isPlaying
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    stringResource(if (playing) R.string.pause else R.string.play),
                    tint = if (isOpen) TextPrimary else SoundAmberText, modifier = Modifier.size(28.dp)
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(track.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(MediaUtils.formatCompactDuration(track.durationMs), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            BigButton(
                stringResource(R.string.add), { onAdd(track, if (isOpen) part else track.startMs..track.endMs) },
                Modifier.testTag("use_track_${track.id}"), color = if (isOpen) TextPrimary else StudioSurfaceHigh,
                contentColor = if (isOpen) Color.White else TextPrimary
            )
        }
        if (isOpen) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            WaveformVisualizer(levels, track.durationMs, positionMs, part.first, part.last)
            val length = track.durationMs.coerceAtLeast(1000L).toFloat()
            RangeSlider(
                value = part.first.toFloat()..part.last.toFloat().coerceIn(part.first + 500f, maxOf(length, part.first + 500f)),
                onValueChange = { onPart(it.start.toLong()..maxOf(it.endInclusive.toLong(), it.start.toLong() + 500L)) },
                valueRange = 0f..length,
                colors = SliderDefaults.colors(thumbColor = TextPrimary, activeTrackColor = TextPrimary, inactiveTrackColor = Color.White)
            )
            Text(
                stringResource(R.string.music_part, MediaUtils.formatCompactDuration(part.first), MediaUtils.formatCompactDuration(part.last)),
                style = MaterialTheme.typography.labelMedium, color = SoundAmberText
            )
        }
    }
}

@Composable
private fun WaveformVisualizer(
    levels: List<Float>,
    durationMs: Long,
    positionMs: Long,
    trimStartMs: Long,
    trimEndMs: Long
) {
    val activeColor = TextPrimary
    val inWindowColor = SoundAmberText
    val dimColor = SoundAmberText.copy(alpha = 0.3f)
    val safeDur = durationMs.coerceAtLeast(1000L).toFloat()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        val barCount = 48
        val step = size.width / barCount
        val barWidth = (step * 0.58f).coerceAtLeast(2f)

        for (i in 0 until barCount) {
            val frac = i.toFloat() / barCount
            val barTimeMs = frac * safeDur
            val amplitude = (levels.getOrNull((frac * levels.size).toInt()) ?: 0f).coerceIn(0.06f, 1f)
            val barHeight = size.height * amplitude
            val color = when {
                barTimeMs in trimStartMs.toFloat()..positionMs.toFloat() -> activeColor
                barTimeMs in trimStartMs.toFloat()..trimEndMs.toFloat() -> inWindowColor
                else -> dimColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * step, (size.height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}
