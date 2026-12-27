package com.trinity.sample.ui.screens

import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay

private enum class MusicCategory(val titleRes: Int) {
    ALL(R.string.category_all),
    BUNDLED(R.string.category_bundled),
    IMPORTED(R.string.category_imported)
}

@Composable
fun MusicScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MusicCategory.ALL) }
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

    val filteredTracks = remember(state.musicLibrary, searchQuery, category) {
        state.musicLibrary.filter { track ->
            val matchCat = when (category) {
                MusicCategory.ALL -> true
                MusicCategory.BUNDLED -> track.isBundled
                MusicCategory.IMPORTED -> !track.isBundled
            }
            val matchQuery = searchQuery.isBlank() ||
                track.title.contains(searchQuery, ignoreCase = true) ||
                track.artist.contains(searchQuery, ignoreCase = true)
            matchCat && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("music_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back)
                )
            }
            Text(
                text = stringResource(R.string.title_music),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("import_audio_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_import_audio), maxLines = 1)
            }
        }

        // Search
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.hint_search_music)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("music_search_input")
        )

        Spacer(Modifier.height(10.dp))

        // Category Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(stringResource(cat.titleRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.tertiary
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Track List
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredTracks, key = { it.id }) { track ->
                val isPreviewing = previewingTrackId == track.id
                val isSelected = state.selectedMusic?.id == track.id
                Surface(
                    color = if (isPreviewing || isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable { togglePreview(track) }
                        .testTag("music_track_${track.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isPreviewing) MaterialTheme.colorScheme.tertiary
                                            else MaterialTheme.colorScheme.tertiaryContainer
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isPreviewing && isPreviewPlaying -> Icons.Rounded.Pause
                                            isPreviewing -> Icons.Rounded.PlayArrow
                                            track.isBundled -> Icons.Rounded.GraphicEq
                                            else -> Icons.Rounded.AudioFile
                                        },
                                        contentDescription = null,
                                        tint = if (isPreviewing) MaterialTheme.colorScheme.onTertiary
                                        else MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = MediaUtils.formatCompactDuration(track.durationMs),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val start = if (isPreviewing) trimStartMs else track.startMs
                                    val end = if (isPreviewing) trimEndMs else track.endMs
                                    viewModel.addMusic(track, start, end)
                                    onBack()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp).testTag("use_track_${track.id}")
                            ) {
                                Text(stringResource(R.string.add), maxLines = 1)
                            }
                        }

                        if (isPreviewing) {
                            Spacer(Modifier.height(14.dp))
                            WaveformVisualizer(
                                levels = levels,
                                durationMs = track.durationMs,
                                positionMs = previewPositionMs,
                                trimStartMs = trimStartMs,
                                trimEndMs = trimEndMs
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${stringResource(R.string.label_trim_music)}: ${MediaUtils.formatTimeMs(trimStartMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = MediaUtils.formatTimeMs(trimEndMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            RangeSlider(
                                value = trimStartMs.toFloat()..trimEndMs.toFloat().coerceAtLeast(trimStartMs + 500f),
                                onValueChange = { range ->
                                    trimStartMs = range.start.toLong()
                                    trimEndMs = range.endInclusive.toLong()
                                },
                                valueRange = 0f..track.durationMs.toFloat().coerceAtLeast(1000f),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.tertiary,
                                    activeTrackColor = MaterialTheme.colorScheme.tertiary
                                )
                            )
                        }
                    }
                }
            }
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
    val activeColor = MaterialTheme.colorScheme.tertiary
    val inWindowColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
    val dimColor = MaterialTheme.colorScheme.outline
    val safeDur = durationMs.coerceAtLeast(1000L).toFloat()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 6.dp, vertical = 6.dp)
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
