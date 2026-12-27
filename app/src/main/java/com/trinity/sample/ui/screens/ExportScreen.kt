package com.trinity.sample.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.ExportUiState
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.Gallery
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.MiniTimeline
import com.trinity.sample.ui.components.ScreenTitle
import com.trinity.sample.ui.components.shareVideo
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.SuccessGreen
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.launch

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

    val poster = rememberPoster(state.clips.firstOrNull())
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
        onShare = { path -> shareVideo(context, path) },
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
    val isDone = state.exportState is ExportUiState.Success
    GlowBackdrop(poster, fadeFrom = 0.5f)
    if (isDone) Confetti()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenTitle(stringResource(if (isDone) R.string.label_export_complete else R.string.title_export), onBack, "export_back_button")
        when (val saving = state.exportState) {
            is ExportUiState.Idle -> {
                Page {
                    Summary(state, poster)
                    QualityChoices(state.exportProfile, state.totalDurationMs, onProfile)
                    GalleryChoice(state.exportProfile.saveCopyToGallery) { on -> onProfile { it.copy(saveCopyToGallery = on) } }
                    MoreOptions(state.exportProfile, onProfile)
                }
                Bottom { BigButton(stringResource(R.string.save_video), onSave, Modifier.fillMaxWidth().testTag("start_export_button"), Icons.Rounded.Download, height = 64.dp) }
            }

            is ExportUiState.Exporting -> {
                Page {
                    SavingPoster(poster, state, saving.progress)
                    Text(stringResource(R.string.saving_keep_open), style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center)
                }
                Bottom { QuietButton(stringResource(R.string.stop_saving), onStop, "cancel_export_button") }
            }

            is ExportUiState.Success -> {
                Page {
                    val shape = RoundedCornerShape(28.dp)
                    Box(
                        Modifier.height(if (state.shownRatio > 1f) 200.dp else 320.dp).aspectRatio(state.shownRatio, matchHeightConstraintsFirst = true)
                            .shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black).clip(shape).background(Color.Black).border(1.dp, GlassEdge, shape),
                        contentAlignment = Alignment.Center
                    ) { video(saving.outputPath) }
                    Text(state.projectTitle, style = MaterialTheme.typography.headlineMedium, color = TextPrimary, textAlign = TextAlign.Center)
                    Text(
                        stringResource(R.string.video_detail, MediaUtils.formatCompactDuration(saving.durationMs), MediaUtils.formatFileSize(saving.fileSizeBytes)),
                        style = MaterialTheme.typography.bodyLarge, color = TextSecondary
                    )
                    if (saving.savedToGallery) Notice(Icons.Rounded.CheckCircle, stringResource(R.string.saved_to_gallery), SuccessGreen)
                    else if (state.exportProfile.saveCopyToGallery) Notice(Icons.Rounded.ErrorOutline, stringResource(R.string.not_in_gallery), DangerRed)
                    saving.warnings.forEach { Notice(Icons.Rounded.ErrorOutline, it, SoundAmber) }
                }
                Bottom {
                    BigButton(
                        stringResource(R.string.action_share_video), { onShare(saving.outputPath) },
                        Modifier.fillMaxWidth().testTag("share_video_button"), Icons.Rounded.Share, height = 64.dp
                    )
                    QuietButton(stringResource(R.string.home_new_video), onNewProject, "new_project_button")
                }
            }

            is ExportUiState.Error -> {
                Page {
                    Poster(poster, state, Modifier.height(240.dp))
                    Text(stringResource(R.string.label_export_failed), style = MaterialTheme.typography.displayMedium, color = TextPrimary, textAlign = TextAlign.Center)
                    Notice(Icons.Rounded.ErrorOutline, saving.message, DangerRed)
                }
                Bottom { BigButton(stringResource(R.string.try_again), onRetry, Modifier.fillMaxWidth().testTag("retry_export_button"), height = 64.dp) }
            }
        }
    }
}

private val StudioUiState.shownRatio: Float
    get() = project.canvasConfig.aspectRatio.ratio
        ?: clips.firstOrNull()?.let { if (it.width > 0 && it.height > 0) it.width / it.height.toFloat() else null } ?: (9f / 16)

/** What goes above the button. It scrolls when the text is large or the phone is small. */
@Composable
private fun ColumnScope.Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally, content = content
    )
}

@Composable
private fun Bottom(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun QuietButton(label: String, onClick: () -> Unit, tag: String) =
    BigButton(label, onClick, Modifier.fillMaxWidth().testTag(tag), fill = Fill.Clear)

@Composable
private fun Poster(picture: Bitmap?, state: StudioUiState, modifier: Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.aspectRatio(state.shownRatio, matchHeightConstraintsFirst = true)
            .shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black).clip(shape).background(Fill.Violet).border(1.dp, GlassEdge, shape),
        contentAlignment = Alignment.Center
    ) {
        if (picture != null) Image(picture.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else BrandMark(Modifier.size(40.dp))
    }
}

@Composable
private fun Summary(state: StudioUiState, poster: Bitmap?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        // A wide video would push the words out, so its picture is lower.
        Poster(poster, state, Modifier.height(if (state.shownRatio > 1f) 84.dp else 176.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(state.projectTitle, style = MaterialTheme.typography.headlineMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.length_of, MediaUtils.formatCompactDuration(state.totalDurationMs)), style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
            MiniTimeline(state.project, Modifier.padding(top = 10.dp))
        }
    }
}

/** The picture fills from the bottom while the light runs around it. */
@Composable
private fun SavingPoster(picture: Bitmap?, state: StudioUiState, value: Float) {
    val progress by animateFloatAsState(value, tween(400), label = "progress")
    Box(contentAlignment = Alignment.Center) {
        Poster(
            picture, state,
            Modifier.padding(12.dp).height(if (state.shownRatio > 1f) 190.dp else 340.dp)
        )
        Canvas(Modifier.matchParentSize()) {
            val line = 7.dp.toPx()
            val outline = Path().apply {
                // Starts in the middle of the top edge, like a clock.
                val round = 30.dp.toPx()
                val box = Rect(line / 2, line / 2, size.width - line / 2, size.height - line / 2)
                moveTo(box.center.x, box.top)
                lineTo(box.right - round, box.top)
                arcTo(Rect(box.right - round * 2, box.top, box.right, box.top + round * 2), -90f, 90f, false)
                lineTo(box.right, box.bottom - round)
                arcTo(Rect(box.right - round * 2, box.bottom - round * 2, box.right, box.bottom), 0f, 90f, false)
                lineTo(box.left + round, box.bottom)
                arcTo(Rect(box.left, box.bottom - round * 2, box.left + round * 2, box.bottom), 90f, 90f, false)
                lineTo(box.left, box.top + round)
                arcTo(Rect(box.left, box.top, box.left + round * 2, box.top + round * 2), 180f, 90f, false)
                close()
            }
            drawPath(outline, Glass, style = Stroke(line))
            val measure = PathMeasure().apply { setPath(outline, false) }
            val done = Path().also { measure.getSegment(0f, measure.length * progress, it, true) }
            drawPath(done, Fill.Sun, style = Stroke(line, cap = StrokeCap.Round))
        }
        Text(
            stringResource(R.string.percent, (value * 100).toInt()), color = Color.White,
            style = MaterialTheme.typography.displayLarge.copy(shadow = Shadow(Color.Black, Offset(0f, 2f), 28f))
        )
    }
}

/** One short shower in the colours of the lanes when the video is ready. */
@Composable
private fun Confetti() {
    val fall = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fall.animateTo(1f, tween(2200, easing = LinearOutSlowInEasing)) }
    val pieces = remember { Random(7).let { dice -> List(64) { FloatArray(5) { dice.nextFloat() } } } }
    Canvas(Modifier.fillMaxSize()) {
        if (fall.value >= 1f) return@Canvas
        pieces.forEachIndexed { i, (x, speed, drift, turn, wide) ->
            val y = (fall.value * (0.7f + speed) * 1.1f - 0.15f * speed - 0.05f) * size.height
            val left = (x + (drift - 0.5f) * 0.3f * fall.value) * size.width
            rotate(turn * 360f + fall.value * 540f * (drift - 0.5f), Offset(left, y)) {
                drawRoundRect(
                    listOf(VideoBlue, TextPlum, SoundAmber)[i % 3], Offset(left, y), Size((6 + 8 * wide).dp.toPx(), 5.dp.toPx()),
                    CornerRadius(2.dp.toPx()), alpha = (1f - fall.value) * 1.6f.coerceAtMost(1f)
                )
            }
        }
    }
}

@Composable
private fun QualityChoices(profile: ExportProfile, durationMs: Long, onProfile: ((ExportProfile) -> ExportProfile) -> Unit) {
    @Composable
    fun Choice(quality: SaveQuality, modifier: Modifier) = QualityChoice(
        quality, profile.resolution == quality.resolution,
        MediaUtils.formatFileSize(profile.copy(videoBitRateKbps = quality.kbps).estimateFileSizeBytes(durationMs)), modifier
    ) { onProfile { it.copy(resolution = quality.resolution, videoBitRateKbps = quality.kbps) } }
    // Side by side the words would break when the text is large.
    if (LocalDensity.current.fontScale < 1.3f) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SaveQuality.entries.forEach { Choice(it, Modifier.weight(1f).fillMaxHeight()) }
        }
    } else {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SaveQuality.entries.forEach { Choice(it, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun QualityChoice(quality: SaveQuality, selected: Boolean, size: String, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (selected) Ink else TextPrimary
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(if (selected) Color.White else Glass)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp).testTag("export_res_${quality.resolution.label}"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(stringResource(quality.label), style = MaterialTheme.typography.titleMedium, color = ink, textAlign = TextAlign.Center)
        Text(stringResource(quality.use), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.75f), textAlign = TextAlign.Center)
        Text(stringResource(R.string.size_about, size), style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center)
    }
}

@Composable
private fun GalleryChoice(isOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Glass).toggleable(isOn, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 60.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Rounded.PhotoLibrary, null, tint = TextPrimary)
        Text(stringResource(R.string.label_save_gallery), style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(isOn, null)
    }
}

@Composable
private fun MoreOptions(profile: ExportProfile, onProfile: ((ExportProfile) -> ExportProfile) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { open = !open }.heightIn(min = 48.dp).padding(horizontal = 18.dp).testTag("export_more"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.more_options), style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = TextPrimary)
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.label_framerate), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(25, 30, 60).forEach { fps ->
                        SelectablePill(stringResource(R.string.frames_per_second, fps), profile.frameRate == fps) { onProfile { it.copy(frameRate = fps) } }
                    }
                }
                Text(stringResource(R.string.label_bitrate), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2_500, 4_500, 6_500, 10_000).forEach { kbps ->
                        SelectablePill(stringResource(R.string.megabits, kbps / 1000f), profile.videoBitRateKbps == kbps) { onProfile { it.copy(videoBitRateKbps = kbps) } }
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
