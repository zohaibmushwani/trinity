package com.trinity.sample.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.PlaceHint
import com.trinity.sample.data.model.Platform
import com.trinity.sample.data.model.VideoCodec
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.Gallery
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.engine.EncoderChoice
import com.trinity.sample.engine.EncoderInfo
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.SavePart
import com.trinity.sample.engine.SaveService
import com.trinity.sample.engine.SaveState
import com.trinity.sample.engine.SizeEstimate
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.MiniTimeline
import com.trinity.sample.ui.components.PlayerSurface
import com.trinity.sample.ui.components.ScreenTitle
import com.trinity.sample.ui.components.appFor
import com.trinity.sample.ui.components.fill
import com.trinity.sample.ui.components.icon
import com.trinity.sample.ui.components.labelRes
import com.trinity.sample.ui.components.limitText
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.components.sendTo
import com.trinity.sample.ui.components.shareVideo
import com.trinity.sample.ui.components.timeLeftText
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.InkOnSun
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.SuccessGreen
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.choosePlace
import com.trinity.sample.ui.viewmodel.coverPicture
import com.trinity.sample.ui.viewmodel.dismissSaving
import com.trinity.sample.ui.viewmodel.mayAskForNotifications
import com.trinity.sample.ui.viewmodel.planOutputs
import com.trinity.sample.ui.viewmodel.setCover
import com.trinity.sample.ui.viewmodel.setPremium
import com.trinity.sample.ui.viewmodel.setSavePart
import com.trinity.sample.ui.viewmodel.setSeveralPlaces
import com.trinity.sample.ui.viewmodel.startSaving
import com.trinity.sample.ui.viewmodel.stopSaving
import com.trinity.sample.ui.viewmodel.useShapeOf
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SavePageKind { MAIN, PART, COVER, PREMIUM }

/** [isWatching] shows the one running or last save, which can be of another project than the one in the editor. */
@Composable
fun ExportScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onNewProject: () -> Unit,
    isWatching: Boolean = false
) {
    val context = LocalContext.current
    val studio by viewModel.uiState.collectAsStateWithLifecycle()
    val other = studio.save?.takeIf { isWatching && it.projectId != studio.activeDraftId }
    val state = if (other == null) studio else studio.copy(
        activeDraftId = other.projectId, projectTitle = other.title,
        project = studio.drafts.find { it.id == other.projectId }?.snapshot ?: StudioUiState.newProject()
    )
    // Once that save is stopped or put away, there is nothing left to show here.
    var wasOther by remember { mutableStateOf(false) }
    var isLeaving by remember { mutableStateOf(false) }
    LaunchedEffect(other != null) {
        if (other != null) wasOther = true else if (wasOther && !isLeaving) onBack()
    }
    var page by rememberSaveable { mutableStateOf(SavePageKind.MAIN) }
    val player = viewModel.player
    val position = player.positionMs.collectAsState()
    val isPlaying by player.isPlaying.collectAsState()

    // Without these permissions the video is still saved; the gallery or the notification is missing, not the video.
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { viewModel.startSaving() }
    val scope = rememberCoroutineScope()
    val save: () -> Unit = {
        scope.launch {
            val wanted = buildList {
                if (state.exportProfile.saveCopyToGallery && Gallery.needsPermission(context)) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED && viewModel.mayAskForNotifications()
                ) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (wanted.isEmpty()) viewModel.startSaving() else permissions.launch(wanted.toTypedArray())
        }
    }
    val leave = {
        isLeaving = true
        viewModel.dismissSaving()
        onBack()
    }
    val toMain = {
        player.pause()
        page = SavePageKind.MAIN
    }
    BackHandler { if (page == SavePageKind.MAIN) leave() else toMain() }
    LaunchedEffect(state.save) { if (state.save is SaveState.Done || state.save is SaveState.Failed) SaveService.clearResult(context) }

    val first = rememberPoster(state.clips.firstOrNull())
    var cover by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(state.project.cover, state.project.canvasConfig) { cover = viewModel.coverPicture(state.project) }
    val poster = cover ?: first
    // The player's picture. It is only there on the pages that need it, because saving needs the video decoders.
    val surface: @Composable () -> Unit = { PlayerSurface(player, Modifier.fillMaxSize()) }
    when (page) {
        SavePageKind.PART -> PartPage(
            state.project, first, state.saveChoice.part, { position.value }, isPlaying, viewModel::setSavePart, player::seekTo,
            { player.playPart(it.startMs, it.endMs, it.startMs) }, player::pause, toMain, surface
        )
        SavePageKind.COVER -> {
            LaunchedEffect(Unit) {
                player.pause()
                player.seekTo(state.project.cover?.atMs ?: 0L)
            }
            CoverPage(state.project, first, state.project.cover, player::seekTo, {
                viewModel.setCover(it)
                toMain()
            }, toMain, surface)
        }
        SavePageKind.PREMIUM -> PremiumPage(first, state.isPremium, viewModel::setPremium, toMain)
        SavePageKind.MAIN -> {
            val encoders by produceState(emptyList<EncoderInfo>()) { value = withContext(Dispatchers.Default) { EncoderChoice.onThisPhone() } }
            ExportLayout(
                state = state,
                poster = poster,
                onBack = leave,
                onProfile = viewModel::updateExportProfile,
                onSave = save,
                onStop = viewModel::stopSaving,
                onRetry = viewModel::dismissSaving,
                onShare = { path -> shareVideo(context, path) },
                onNewProject = {
                    isLeaving = true
                    viewModel.dismissSaving()
                    onNewProject()
                },
                choices = SaveActions(
                    onPlace = viewModel::choosePlace,
                    onSeveral = viewModel::setSeveralPlaces,
                    onPart = { limitMs ->
                        if (limitMs != null) viewModel.setSavePart((state.saveChoice.part?.startMs ?: 0L).let { SavePart(it, it + limitMs) })
                        player.pause()
                        player.seekTo(state.saveChoice.part?.startMs ?: 0L)
                        page = SavePageKind.PART
                    },
                    onShape = viewModel::useShapeOf,
                    onCover = { page = SavePageKind.COVER },
                    onPremium = { page = SavePageKind.PREMIUM },
                    onOpenIn = { path, place -> if (!sendTo(context, path, place)) shareVideo(context, path) }
                ),
                can4k = remember(encoders, state.project.canvasConfig) {
                    EncoderChoice.canSave(encoders, VideoCodec.H264, ExportPlan.of(state.project, 2160, 30)) ||
                        EncoderChoice.canSave(encoders, VideoCodec.HEVC, ExportPlan.of(state.project, 2160, 30))
                },
                canHevc = encoders.any { it.codec == VideoCodec.HEVC },
                isHere = { place -> appFor(context, place) != null },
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
    }
}

/** What can be chosen before saving, besides the quality. */
class SaveActions(
    val onPlace: (Platform) -> Unit = {},
    val onSeveral: (Boolean) -> Unit = {},
    /** Opens the page for choosing a part, which starts out no longer than the given milliseconds. */
    val onPart: (Long?) -> Unit = {},
    val onShape: (Platform) -> Unit = {},
    val onCover: () -> Unit = {},
    val onPremium: () -> Unit = {},
    val onOpenIn: (String, Platform) -> Unit = { _, _ -> }
)

private enum class SaveQuality(val resolution: VideoResolutionPreset, val label: Int, val use: Int) {
    SMALL(VideoResolutionPreset.SD_540P, R.string.quality_small, R.string.quality_small_use),
    STANDARD(VideoResolutionPreset.HD_720P, R.string.quality_standard, R.string.quality_standard_use),
    BEST(VideoResolutionPreset.FHD_1080P, R.string.quality_best, R.string.quality_best_use),
    FINEST(VideoResolutionPreset.UHD_2160P, R.string.quality_4k, R.string.quality_4k_use)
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
    choices: SaveActions = SaveActions(),
    can4k: Boolean = true,
    canHevc: Boolean = true,
    isHere: (Platform) -> Boolean = { true },
    video: @Composable (String) -> Unit
) {
    // Another project's save is only mentioned here.
    val save = state.save?.takeIf { it.projectId == state.activeDraftId }
    GlowBackdrop(poster, fadeFrom = 0.5f)
    if (save is SaveState.Done) Confetti()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        val title = when (save) {
            is SaveState.Done -> R.string.label_export_complete
            is SaveState.Working -> R.string.saving_title
            else -> R.string.title_export
        }
        ScreenTitle(stringResource(title), onBack, "export_back_button")
        when (save) {
            null -> {
                Page {
                    Summary(state, poster, choices.onCover)
                    (state.save as? SaveState.Working)?.let { HintCard(stringResource(R.string.save_other_running, it.title)) }
                    Places(state, choices)
                    SaveSettings(state, onProfile, choices, can4k, canHevc)
                }
                Bottom {
                    BigButton(
                        stringResource(R.string.save_video), onSave, Modifier.fillMaxWidth().testTag("start_export_button"), Icons.Rounded.Download,
                        enabled = state.save !is SaveState.Working, height = 64.dp
                    )
                }
            }

            is SaveState.Working -> {
                Page {
                    SavingPoster(poster, state, save.progress)
                    if (save.videos > 1) Text(stringResource(R.string.saving_which, save.video, save.videos), style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                    Text(
                        timeLeftText(LocalContext.current.resources, save.secondsLeft), style = MaterialTheme.typography.titleLarge, color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(stringResource(R.string.saving_can_leave), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
                }
                Bottom {
                    BigButton(stringResource(R.string.saving_keep_editing), onBack, Modifier.fillMaxWidth().testTag("keep_editing_button"), fill = Fill.White)
                    QuietButton(stringResource(R.string.stop_saving), onStop, "cancel_export_button")
                }
            }

            is SaveState.Done -> Saved(save, state, choices, isHere, onShare, onNewProject, video)

            is SaveState.Failed -> {
                Page {
                    Poster(poster, state, Modifier.height(240.dp))
                    Text(stringResource(R.string.label_export_failed), style = MaterialTheme.typography.displayMedium, color = TextPrimary, textAlign = TextAlign.Center)
                    Notice(Icons.Rounded.ErrorOutline, save.message, DangerRed)
                }
                Bottom { BigButton(stringResource(R.string.try_again), onRetry, Modifier.fillMaxWidth().testTag("retry_export_button"), height = 64.dp) }
            }
        }
    }
}

/** The finished video, and the app it was made for as the first way on. */
@Composable
private fun ColumnScope.Saved(
    save: SaveState.Done, state: StudioUiState, choices: SaveActions, isHere: (Platform) -> Boolean,
    onShare: (String) -> Unit, onNewProject: () -> Unit, video: @Composable (String) -> Unit
) {
    var shown by rememberSaveable { mutableIntStateOf(0) }
    val saved = save.videos[shown.coerceIn(save.videos.indices)]
    val file = saved.file
    val apps = saved.places.filter { it.packages.isNotEmpty() }
    val missing = apps.filterNot(isHere)
    Page {
        if (save.videos.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            save.videos.forEachIndexed { i, one ->
                SelectablePill(one.places.map { stringResource(it.labelRes) }.joinToString(), i == shown) { shown = i }
            }
        }
        val shape = RoundedCornerShape(28.dp)
        val ratio = if (save.videos.size > 1) saved.places.first().shape?.ratio ?: state.shownRatio else state.shownRatio
        Box(
            Modifier.height(if (ratio > 1f) 200.dp else 300.dp).aspectRatio(ratio, matchHeightConstraintsFirst = true)
                .shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black).clip(shape).background(Color.Black).border(1.dp, GlassEdge, shape),
            contentAlignment = Alignment.Center
        ) { key(file.outputPath) { video(file.outputPath) } }
        Text(save.title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.video_detail, MediaUtils.formatCompactDuration(file.durationMs), MediaUtils.formatFileSize(file.fileSizeBytes)),
            style = MaterialTheme.typography.bodyLarge, color = TextSecondary
        )
        if (file.savedToGallery) Notice(Icons.Rounded.CheckCircle, stringResource(R.string.saved_to_gallery), SuccessGreen)
        else if (state.exportProfile.saveCopyToGallery) Notice(Icons.Rounded.ErrorOutline, stringResource(R.string.not_in_gallery), DangerRed)
        if (save.hasCover) Notice(Icons.Rounded.CheckCircle, stringResource(R.string.saved_cover), SuccessGreen)
        (file.warnings + save.problems).forEach { Notice(Icons.Rounded.ErrorOutline, it, SoundAmber) }
        missing.forEach { Notice(Icons.Rounded.ErrorOutline, stringResource(R.string.app_not_here, stringResource(it.labelRes)), SoundAmber) }
    }
    Bottom {
        val here = apps - missing.toSet()
        here.forEachIndexed { i, place ->
            BigButton(
                stringResource(R.string.open_in, stringResource(place.labelRes)), { choices.onOpenIn(file.outputPath, place) },
                Modifier.fillMaxWidth().testTag("open_in_${place.name.lowercase()}"), place.icon, if (i == 0) Fill.Sun else Fill.Clear, height = if (i == 0) 64.dp else 56.dp
            )
        }
        if (here.isEmpty()) BigButton(
            stringResource(R.string.action_share_video), { onShare(file.outputPath) },
            Modifier.fillMaxWidth().testTag("share_video_button"), Icons.Rounded.Share, height = 64.dp
        )
        val quiet: @Composable (Modifier) -> Unit = { modifier ->
            if (here.isNotEmpty()) BigButton(
                stringResource(R.string.action_share_video), { onShare(file.outputPath) }, modifier.testTag("share_video_button"), Icons.Rounded.Share, Fill.Clear
            )
            BigButton(stringResource(R.string.home_new_video), onNewProject, modifier.testTag("new_project_button"), fill = Fill.Clear)
        }
        if (LocalDensity.current.fontScale < 1.3f) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { quiet(Modifier.weight(1f)) }
        else quiet(Modifier.fillMaxWidth())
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
private fun Summary(state: StudioUiState, poster: Bitmap?, onCover: () -> Unit) {
    val lengthMs = state.saveChoice.part?.lengthMs ?: state.totalDurationMs
    val size = remember(state.project, state.exportProfile, state.saveChoice) {
        planOutputs(state.project, "", state.exportProfile, state.saveChoice, state.isPremium) { "" }
            .sumOf { SizeEstimate.bytes(it.project, it.profile, state.saveChoice.part) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // A wide video would push the words out, so its picture is lower.
        Box(Modifier.press(onClick = onCover).testTag("cover_button")) {
            Poster(poster, state, Modifier.height(if (state.shownRatio > 1f) 88.dp else 148.dp))
            Row(
                Modifier.align(Alignment.BottomCenter).padding(6.dp).background(Smoke, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Edit, null, tint = Color.White, modifier = Modifier.size(14.dp))
                Text(stringResource(R.string.cover_change), style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(state.projectTitle, style = MaterialTheme.typography.headlineMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.save_length_size, MediaUtils.formatCompactDuration(lengthMs), MediaUtils.formatFileSize(size)),
                style = MaterialTheme.typography.bodyLarge, color = TextSecondary, modifier = Modifier.testTag("save_estimate")
            )
            MiniTimeline(state.project, Modifier.padding(top = 8.dp))
        }
    }
}

/** The first question, which everyone can answer. It decides the rest. */
@Composable
private fun Places(state: StudioUiState, choices: SaveActions) {
    val choice = state.saveChoice
    val resources = LocalContext.current.resources
    val lengthMs = choice.part?.lengthMs ?: state.totalDurationMs
    val isLarge = LocalDensity.current.fontScale >= 1.3f
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.save_where), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Platform.entries.chunked(if (isLarge) 2 else 3).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { place ->
                    PlaceTile(place, place in choice.places, choice.isSeveral, Modifier.weight(1f).fillMaxHeight()) { choices.onPlace(place) }
                }
            }
        }
        choice.places.forEach { place ->
            // Several places get their own shape by themselves.
            val shape = if (choice.isSeveral) place.shape?.ratio ?: state.shownRatio else state.shownRatio
            place.hints(shape, lengthMs).forEach { hint ->
                val name = stringResource(place.labelRes)
                val limit = place.goodLengthMs(hint)
                val length = MediaUtils.formatCompactDuration(lengthMs)
                val words = when (hint) {
                    PlaceHint.TOO_LONG -> stringResource(R.string.hint_too_long, name, MediaUtils.formatCompactDuration(limit), length)
                    PlaceHint.LONG_FOR_REACH -> stringResource(R.string.hint_long_for_reach, name, MediaUtils.formatCompactDuration(limit), length)
                    PlaceHint.NEEDS_VERIFIED_ACCOUNT -> stringResource(R.string.hint_needs_verified, name)
                    PlaceHint.LEAVES_BANDS -> stringResource(R.string.hint_bands, name)
                    PlaceHint.NOT_A_SHORT -> stringResource(R.string.hint_not_a_short)
                    PlaceHint.BECOMES_A_SHORT -> stringResource(R.string.hint_becomes_a_short)
                }
                when {
                    hint.isFixedByPart -> HintCard(words, stringResource(R.string.hint_fix_part), "hint_part") { choices.onPart(limit) }
                    hint.isFixedByShape -> HintCard(
                        words, stringResource(if ((place.shape?.ratio ?: 1f) > 1f) R.string.hint_fix_wide else R.string.hint_fix_tall), "hint_shape"
                    ) { choices.onShape(place) }
                    else -> HintCard(words)
                }
            }
        }
    }
}

@Composable
private fun PlaceTile(place: Platform, selected: Boolean, isSeveral: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (selected) Ink else TextPrimary
    val touch = if (isSeveral) Modifier.toggleable(selected, role = Role.Checkbox) { onClick() } else Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(if (selected) Color.White else Glass).then(touch)
            .padding(horizontal = 6.dp, vertical = 10.dp).testTag("place_${place.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(Modifier.size(40.dp).background(place.fill, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(place.icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Text(stringResource(place.labelRes), style = MaterialTheme.typography.titleSmall, color = ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
        Text(place.limitText(LocalContext.current.resources), style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.75f), textAlign = TextAlign.Center)
    }
}

/** Something to know before saving, with the way to put it right. */
@Composable
private fun HintCard(words: String, fix: String? = null, tag: String = "hint", onFix: () -> Unit = {}) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().background(SoundAmber.copy(alpha = 0.16f), shape).border(1.dp, SoundAmber.copy(alpha = 0.5f), shape).padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(words, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f).padding(vertical = 4.dp))
        if (fix != null) Box(
            Modifier.widthIn(max = 132.dp).press(onClick = onFix).background(SoundAmber, CircleShape).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp).testTag(tag),
            contentAlignment = Alignment.Center
        ) { Text(fix, style = MaterialTheme.typography.labelLarge, color = InkOnSun, textAlign = TextAlign.Center) }
    }
}

/** One card with what is already decided. Each line can be changed. */
@Composable
private fun SaveSettings(
    state: StudioUiState, onProfile: ((ExportProfile) -> ExportProfile) -> Unit, choices: SaveActions, can4k: Boolean, canHevc: Boolean
) {
    val profile = state.exportProfile
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Glass)) {
        // Several places bring their own settings.
        if (!state.saveChoice.isSeveral) {
            SettingRow(
                Icons.Rounded.HighQuality, stringResource(R.string.save_quality_row), stringResource(R.string.save_quality_value, profile.resolution.label, profile.frameRate),
                if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, "export_more"
            ) { isOpen = !isOpen }
            AnimatedVisibility(isOpen) {
                Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QualityChoices(state, onProfile, can4k, choices.onPremium)
                    MoreOptions(profile, onProfile, state.isPremium, canHevc, choices.onPremium)
                }
            }
        }
        val part = state.saveChoice.part
        SettingRow(
            Icons.Rounded.ContentCut, stringResource(R.string.save_length_row),
            if (part == null) stringResource(R.string.save_whole, MediaUtils.formatCompactDuration(state.totalDurationMs))
            else stringResource(R.string.save_part_value, MediaUtils.formatCompactDuration(part.startMs), MediaUtils.formatCompactDuration(part.endMs)),
            Icons.AutoMirrored.Rounded.KeyboardArrowRight, "part_button"
        ) { choices.onPart(null) }
        SwitchRow(Icons.Rounded.PhotoLibrary, stringResource(R.string.label_save_gallery), null, profile.saveCopyToGallery, "gallery_switch") { on ->
            onProfile { it.copy(saveCopyToGallery = on) }
        }
        SwitchRow(Icons.Rounded.Apps, stringResource(R.string.save_several), stringResource(R.string.save_several_use), state.saveChoice.isSeveral, "several_switch", isPremium = true) { on ->
            if (state.isPremium) choices.onSeveral(on) else choices.onPremium()
        }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, name: String, value: String, end: ImageVector, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 8.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, tint = TextPrimary)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        }
        Icon(end, null, tint = TextPrimary)
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector, name: String, use: String?, isOn: Boolean, tag: String, isPremium: Boolean = false, onChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().toggleable(isOn, role = Role.Switch, onValueChange = onChange).heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 8.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, tint = TextPrimary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            if (use != null) Text(use, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            if (isPremium) PremiumMark(Modifier.padding(top = 2.dp))
        }
        Switch(isOn, null)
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
private fun QualityChoices(state: StudioUiState, onProfile: ((ExportProfile) -> ExportProfile) -> Unit, can4k: Boolean, onPremium: () -> Unit) {
    val profile = state.exportProfile
    @Composable
    fun Choice(quality: SaveQuality, modifier: Modifier) {
        val isPremium = quality == SaveQuality.FINEST
        val wanted = profile.copy(resolution = quality.resolution, videoBitRateKbps = Platform.suitableKbps(quality.resolution, profile.frameRate))
        val size = MediaUtils.formatFileSize(SizeEstimate.bytes(state.project, wanted, state.saveChoice.part))
        QualityChoice(
            quality, profile.resolution == quality.resolution,
            if (isPremium && !can4k) stringResource(R.string.quality_not_here) else stringResource(R.string.size_about, size), isPremium, !isPremium || can4k, modifier
        ) {
            if (isPremium && !state.isPremium) onPremium()
            else onProfile { it.copy(resolution = wanted.resolution, videoBitRateKbps = wanted.videoBitRateKbps) }
        }
    }
    // Side by side the words would break when the text is large.
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SaveQuality.entries.chunked(if (LocalDensity.current.fontScale < 1.3f) 2 else 1).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { Choice(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun QualityChoice(
    quality: SaveQuality, selected: Boolean, size: String, isPremium: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit
) {
    val ink = (if (selected) Ink else TextPrimary).copy(alpha = if (enabled) 1f else 0.5f)
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(if (selected) Color.White else Glass)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp).testTag("export_res_${quality.resolution.label}"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(stringResource(quality.label), style = MaterialTheme.typography.titleMedium, color = ink, textAlign = TextAlign.Center)
        Text(stringResource(quality.use), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = ink.alpha * 0.75f), textAlign = TextAlign.Center)
        Text(size, style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center)
        if (isPremium) PremiumMark(Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun MoreOptions(
    profile: ExportProfile, onProfile: ((ExportProfile) -> ExportProfile) -> Unit, isPremium: Boolean, canHevc: Boolean, onPremium: () -> Unit
) {
    @Composable
    fun Choices(name: Int, content: @Composable () -> Unit) {
        Text(stringResource(name), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
    val usual = Platform.suitableKbps(profile.resolution, profile.frameRate)
    val detail = profile.videoBitRateKbps.toFloat() / usual
    Choices(R.string.label_framerate) {
        listOf(25, 30, 60).forEach { fps ->
            SelectablePill(stringResource(R.string.frames_per_second, fps), profile.frameRate == fps) {
                // Smoother video needs more bits to stay as sharp.
                onProfile { it.copy(frameRate = fps, videoBitRateKbps = (Platform.suitableKbps(it.resolution, fps) * detail).roundToInt()) }
            }
        }
    }
    Choices(R.string.label_bitrate) {
        listOf(0.6f to R.string.detail_less, 1f to R.string.detail_usual, 1.6f to R.string.detail_more).forEach { (share, name) ->
            SelectablePill(stringResource(name), abs(detail - share) < 0.15f) { onProfile { it.copy(videoBitRateKbps = (usual * share).roundToInt()) } }
        }
    }
    if (canHevc) SwitchRow(Icons.Rounded.Compress, stringResource(R.string.save_hevc), stringResource(R.string.save_hevc_use), profile.videoCodec == VideoCodec.HEVC, "hevc_switch", isPremium = true) { on ->
        if (isPremium) onProfile { it.copy(videoCodec = if (on) VideoCodec.HEVC else VideoCodec.H264) } else onPremium()
    }
}

@Composable
private fun Notice(icon: ImageVector, text: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}
