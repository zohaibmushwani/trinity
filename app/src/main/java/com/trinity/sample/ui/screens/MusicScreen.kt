package com.trinity.sample.ui.screens

import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.ScreenTitle
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.InkOnSun
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioViewModel
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
            viewModel.importAudioUri(uri, onAdded = onBack)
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
    GlowBackdrop(null, fadeFrom = 0.4f)
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenTitle(stringResource(R.string.title_music), onBack, "music_back_button")
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "import") {
                Box(
                    Modifier.fillMaxWidth().press(onClick = onImport).clip(RoundedCornerShape(26.dp)).background(Fill.Amber)
                        .heightIn(min = 96.dp).testTag("import_audio_button"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    SoundPattern(InkOnSun.copy(alpha = 0.16f), Modifier.matchParentSize(), 3)
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Rounded.LibraryMusic, null, tint = InkOnSun, modifier = Modifier.size(36.dp))
                        Text(stringResource(R.string.action_import_audio), style = MaterialTheme.typography.titleLarge, color = InkOnSun)
                    }
                }
            }
            // A short list is quicker to read than to search.
            if (tracks.size > 6) item(key = "search") {
                OutlinedTextField(
                    searchQuery, { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.hint_search_music)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true, shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().testTag("music_search_input")
                )
            }
            if (shown.isEmpty()) item(key = "empty") {
                Text(
                    stringResource(if (tracks.isEmpty()) R.string.music_empty else R.string.music_not_found),
                    style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp)
                )
            }
            items(shown, key = { it.id }) { track ->
                TrackRow(track, track.id == openTrackId, isPlaying, positionMs, levels, part, onPlay, onPart, onAdd)
            }
        }
    }
}

/** Tap a song to hear it. The open song shows its sound, and its ends can be dragged. */
@Composable
private fun TrackRow(
    track: MusicTrack, isOpen: Boolean, isPlaying: Boolean, positionMs: Long, levels: List<Float>, part: LongRange,
    onPlay: (MusicTrack) -> Unit, onPart: (LongRange) -> Unit, onAdd: (MusicTrack, LongRange) -> Unit
) {
    // Every song keeps its own colour, worked out from its name.
    val seed = abs(track.title.hashCode())
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(if (isOpen) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.06f))
            .animateContentSize().testTag("music_track_${track.id}")
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { onPlay(track) }.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(Fill.Covers[seed % Fill.Covers.size]), contentAlignment = Alignment.Center) {
                SoundPattern(Color.White.copy(alpha = 0.25f), Modifier.matchParentSize(), seed % 9 + 1)
                val playing = isOpen && isPlaying
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (playing) R.string.pause else R.string.play),
                    tint = Color.White, modifier = Modifier.size(34.dp)
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(track.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(MediaUtils.formatCompactDuration(track.durationMs), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            BigButton(
                stringResource(R.string.add), { onAdd(track, if (isOpen) part else track.startMs..track.endMs) },
                Modifier.testTag("use_track_${track.id}"), fill = if (isOpen) Fill.Sun else Fill.Clear, height = 48.dp
            )
        }
        if (isOpen) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
            PartChooser(levels, track.durationMs, positionMs, part, onPart)
            Text(
                stringResource(R.string.music_part, MediaUtils.formatCompactDuration(part.first), MediaUtils.formatCompactDuration(part.last)),
                style = MaterialTheme.typography.labelLarge, color = SoundAmber
            )
        }
    }
}

/** The sound of the whole song. The bright part between the two handles is what goes into the video. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PartChooser(levels: List<Float>, durationMs: Long, positionMs: Long, part: LongRange, onPart: (LongRange) -> Unit) {
    val length = durationMs.coerceAtLeast(1000L).toFloat()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val start = remember { MutableInteractionSource() }
    val end = remember { MutableInteractionSource() }
    val handle: @Composable () -> Unit = {
        Box(Modifier.size(width = 14.dp, height = 64.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 3.dp, height = 20.dp).background(Ink.copy(alpha = 0.4f), CircleShape))
        }
    }
    RangeSlider(
        value = part.first.toFloat()..part.last.toFloat().coerceIn(part.first + 500f, maxOf(length, part.first + 500f)),
        onValueChange = { onPart(it.start.toLong()..maxOf(it.endInclusive.toLong(), it.start.toLong() + 500L)) },
        valueRange = 0f..length,
        startInteractionSource = start, endInteractionSource = end,
        startThumb = { handle() }, endThumb = { handle() },
        track = {
            Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                val step = 6.dp.toPx()
                val count = (size.width / step).toInt()
                for (i in 0 until count) {
                    val share = i / count.toFloat()
                    val at = share * length
                    val level = (levels.getOrNull((share * levels.size).toInt()) ?: 0f).coerceIn(0.08f, 1f)
                    val tall = size.height * 0.8f * level
                    val color = when {
                        at < part.first || at > part.last -> Color.White.copy(alpha = 0.25f)
                        at <= positionMs -> Color.White
                        else -> SoundAmber
                    }
                    drawRoundRect(
                        color, Offset((if (isRtl) count - 1 - i else i) * step, (size.height - tall) / 2), Size(step * 0.6f, tall), CornerRadius(step / 3)
                    )
                }
            }
        }
    )
}
