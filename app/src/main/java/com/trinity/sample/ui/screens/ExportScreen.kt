package com.trinity.sample.ui.screens

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.ExportUiState
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.Gallery
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.SoundAmberText
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.StudioStage
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.SuccessGreen
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import com.trinity.sample.ui.theme.VideoBlueContainer
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import java.io.File

@Composable
fun ExportScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onNewProject: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Without the permission the video is still saved in the app, and the result says so.
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.startExport()
    }
    val leave = {
        if (state.exportState is ExportUiState.Exporting) viewModel.cancelExport()
        viewModel.resetExportState()
        onBack()
    }
    BackHandler(onBack = leave)

    val first = state.clips.firstOrNull()
    var poster by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(first?.id) {
        val isImage = first?.isFreezeFrame == true
        poster = FilmstripCache.getRepresentativeThumbnail(if (isImage) first?.freezeImagePath else first?.path, isImage = isImage)
    }

    ExportLayout(
        state = state,
        poster = poster,
        onBack = leave,
        onProfile = viewModel::updateExportProfile,
        onSave = {
            if (state.exportProfile.saveCopyToGallery && Gallery.needsPermission(context)) {
                storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else viewModel.startExport()
        },
        onStop = viewModel::cancelExport,
        onRetry = viewModel::resetExportState,
        onShare = { path ->
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "video/mp4"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, context.getString(R.string.action_share_video)))
            }
        },
        onNewProject = {
            viewModel.resetExportState()
            onNewProject()
        },
        video = { path ->
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { player ->
                            player.isLooping = true
                            start()
                        }
                        setVideoURI(Uri.fromFile(File(path)))
                    }
                }
            )
        }
    )
}

/** Each size with the bit rate that suits it, so that one tap gives a good result. */
private enum class SaveQuality(val resolution: VideoResolutionPreset, val kbps: Int, val label: Int, val use: Int) {
    SMALL(VideoResolutionPreset.SD_540P, 2_500, R.string.quality_small, R.string.quality_small_use),
    STANDARD(VideoResolutionPreset.HD_720P, 4_500, R.string.quality_standard, R.string.quality_standard_use),
    BEST(VideoResolutionPreset.FHD_1080P, 10_000, R.string.quality_best, R.string.quality_best_use)
}

@Composable
fun ExportLayout(
    state: StudioUiState,
    poster: Bitmap?,
    onBack: () -> Unit,
    onProfile: ((ExportProfile) -> ExportProfile) -> Unit,
    onSave: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onShare: (String) -> Unit,
    onNewProject: () -> Unit,
    video: @Composable (String) -> Unit
) {
    Column(Modifier.fillMaxSize().background(StudioBackground).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("export_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = TextPrimary)
            }
            Text(
                stringResource(if (state.exportState is ExportUiState.Success) R.string.label_export_complete else R.string.title_export),
                style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.padding(start = 4.dp)
            )
        }
        when (val saving = state.exportState) {
            is ExportUiState.Idle -> {
                Page {
                    Summary(state, poster)
                    QualityChoices(state.exportProfile, state.totalDurationMs, onProfile)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(
                            state.exportProfile.saveCopyToGallery, role = Role.Switch,
                            onValueChange = { on -> onProfile { it.copy(saveCopyToGallery = on) } }
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.label_save_gallery), style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                        Switch(state.exportProfile.saveCopyToGallery, null)
                    }
                    MoreOptions(state.exportProfile, onProfile)
                }
                Bottom { BigButton(stringResource(R.string.save_video), onSave, Modifier.fillMaxWidth().testTag("start_export_button")) }
            }

            is ExportUiState.Exporting -> {
                Page(centred = true) {
                    Poster(poster, state, Modifier.height(260.dp))
                    val progress by animateFloatAsState(saving.progress, label = "progress")
                    Text(stringResource(R.string.percent, (saving.progress * 100).toInt()), style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                    LinearProgressIndicator(
                        progress = { progress }, color = VideoBlue, trackColor = StudioSurfaceBright,
                        modifier = Modifier.fillMaxWidth().height(12.dp).clip(CircleShape)
                    )
                    Text(stringResource(R.string.saving_keep_open), style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center)
                }
                Bottom { QuietButton(stringResource(R.string.stop_saving), onStop, "cancel_export_button") }
            }

            is ExportUiState.Success -> {
                Page(centred = true) {
                    Box(
                        Modifier.height(300.dp).aspectRatio(state.shownRatio, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(20.dp)).background(StudioStage),
                        contentAlignment = Alignment.Center
                    ) { video(saving.outputPath) }
                    Text(state.projectTitle, style = MaterialTheme.typography.titleLarge, color = TextPrimary, textAlign = TextAlign.Center)
                    Text(
                        stringResource(R.string.video_detail, MediaUtils.formatCompactDuration(saving.durationMs), MediaUtils.formatFileSize(saving.fileSizeBytes)),
                        style = MaterialTheme.typography.bodyLarge, color = TextSecondary
                    )
                    if (saving.savedToGallery) Notice(Icons.Rounded.CheckCircle, stringResource(R.string.saved_to_gallery), SuccessGreen)
                    else if (state.exportProfile.saveCopyToGallery) Notice(Icons.Rounded.ErrorOutline, stringResource(R.string.not_in_gallery), DangerRed)
                    saving.warnings.forEach { Notice(Icons.Rounded.ErrorOutline, it, SoundAmberText) }
                }
                Bottom {
                    BigButton(
                        stringResource(R.string.action_share_video), { onShare(saving.outputPath) },
                        Modifier.fillMaxWidth().testTag("share_video_button"), Icons.Rounded.Share
                    )
                    QuietButton(stringResource(R.string.home_new_video), onNewProject, "new_project_button")
                }
            }

            is ExportUiState.Error -> {
                Page(centred = true) {
                    Poster(poster, state, Modifier.height(220.dp))
                    Text(stringResource(R.string.label_export_failed), style = MaterialTheme.typography.headlineMedium, color = TextPrimary, textAlign = TextAlign.Center)
                    Notice(Icons.Rounded.ErrorOutline, saving.message, DangerRed)
                }
                Bottom { BigButton(stringResource(R.string.try_again), onRetry, Modifier.fillMaxWidth().testTag("retry_export_button")) }
            }
        }
    }
}

private val StudioUiState.shownRatio: Float
    get() = project.canvasConfig.aspectRatio.ratio
        ?: clips.firstOrNull()?.let { if (it.width > 0 && it.height > 0) it.width / it.height.toFloat() else null } ?: (9f / 16)

/** What goes above the button. It scrolls when the text is large or the phone is small. */
@Composable
private fun ColumnScope.Page(centred: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = if (centred) Arrangement.spacedBy(16.dp, Alignment.CenterVertically) else Arrangement.spacedBy(16.dp),
        horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
        content = content
    )
}

@Composable
private fun Bottom(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun QuietButton(label: String, onClick: () -> Unit, tag: String) =
    BigButton(label, onClick, Modifier.fillMaxWidth().testTag(tag), color = StudioSurfaceHigh, contentColor = TextPrimary)

@Composable
private fun Poster(picture: Bitmap?, state: StudioUiState, modifier: Modifier) {
    Box(
        modifier.aspectRatio(state.shownRatio, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(16.dp)).background(StudioStage),
        contentAlignment = Alignment.Center
    ) {
        if (picture != null) Image(picture.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else BrandMark(Modifier.size(32.dp), onDark = true)
    }
}

@Composable
private fun Summary(state: StudioUiState, poster: Bitmap?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // A wide video would push the words out, so its picture is lower.
        Poster(poster, state, Modifier.height(if (state.shownRatio > 1f) 80.dp else 116.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(state.projectTitle, style = MaterialTheme.typography.titleLarge, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.length_of, MediaUtils.formatCompactDuration(state.totalDurationMs)), style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
            Text(
                stringResource(R.string.size_about, MediaUtils.formatFileSize(state.exportProfile.estimateFileSizeBytes(state.totalDurationMs))),
                style = MaterialTheme.typography.bodyLarge, color = TextSecondary
            )
        }
    }
}

@Composable
private fun QualityChoices(profile: ExportProfile, durationMs: Long, onProfile: ((ExportProfile) -> ExportProfile) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.label_export_settings), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        SaveQuality.entries.forEach { quality ->
            val selected = profile.resolution == quality.resolution
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(if (selected) VideoBlueContainer else StudioSurfaceHigh)
                    .border(2.dp, if (selected) VideoBlue else Color.Transparent, RoundedCornerShape(16.dp))
                    .selectable(selected, role = Role.RadioButton) {
                        onProfile { it.copy(resolution = quality.resolution, videoBitRateKbps = quality.kbps) }
                    }
                    .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp).testTag("export_res_${quality.resolution.label}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(quality.label), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(stringResource(quality.use), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                if (selected) Icon(Icons.Rounded.Check, null, tint = VideoBlue, modifier = Modifier.size(26.dp))
                else Text(
                    MediaUtils.formatFileSize(profile.copy(videoBitRateKbps = quality.kbps).estimateFileSizeBytes(durationMs)),
                    style = MaterialTheme.typography.bodyMedium, color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun MoreOptions(profile: ExportProfile, onProfile: ((ExportProfile) -> ExportProfile) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { open = !open }.heightIn(min = 48.dp).testTag("export_more"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.more_options), style = MaterialTheme.typography.titleSmall, color = VideoBlue, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = VideoBlue)
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.label_framerate), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(25, 30, 60).forEach { fps ->
                        SelectablePill(stringResource(R.string.frames_per_second, fps), profile.frameRate == fps, VideoBlue) { onProfile { it.copy(frameRate = fps) } }
                    }
                }
                Text(stringResource(R.string.label_bitrate), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2_500, 4_500, 6_500, 10_000).forEach { kbps ->
                        SelectablePill(stringResource(R.string.megabits, kbps / 1000f), profile.videoBitRateKbps == kbps, VideoBlue) { onProfile { it.copy(videoBitRateKbps = kbps) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Notice(icon: ImageVector, text: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}
