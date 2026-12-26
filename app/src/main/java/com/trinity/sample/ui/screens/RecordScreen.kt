package com.trinity.sample.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.trinity.sample.R
import com.trinity.sample.data.model.CountdownOption
import com.trinity.sample.data.model.FlashOption
import com.trinity.sample.data.model.RecordSpeed
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.FilterPresetStrip
import com.trinity.sample.ui.components.FilterTintOverlay
import com.trinity.sample.ui.components.RuleOfThirdsGrid
import com.trinity.sample.ui.components.SegmentedRecordProgressBar
import com.trinity.sample.ui.components.TimecodeBadge
import com.trinity.sample.ui.viewmodel.StudioViewModel
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordScreen(
    viewModel: StudioViewModel,
    onBackToHub: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenMusic: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler { onBackToHub() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraUnavailable by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importVideoUri(uri) { ok -> if (ok) onOpenEditor() }
        }
    }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingStartMs by remember { mutableLongStateOf(0L) }
    var activeRecordingMs by remember { mutableLongStateOf(0L) }
    var countdownRemaining by remember { mutableIntStateOf(0) }

    var showFiltersSheet by remember { mutableStateOf(false) }
    var showBeautySheet by remember { mutableStateOf(false) }
    var showConfigSheet by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(900L)
            focusPoint = null
        }
    }

    fun startCaptureInternal() {
        val capture = videoCapture ?: return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val dir = MediaUtils.mediaDir(context)
        val file = File(dir, "trinity_rec_${System.currentTimeMillis()}.mp4")
        val outputOptions = FileOutputOptions.Builder(file).build()
        var pending = capture.output.prepareRecording(context, outputOptions)
        if (hasAudioPermission && !state.isMuted) {
            pending = pending.withAudioEnabled()
        }
        recordingStartMs = SystemClock.elapsedRealtime()
        isRecording = true
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            if (event is VideoRecordEvent.Finalize) {
                isRecording = false
                activeRecording = null
                if (!event.hasError() && file.exists() && file.length() > 0L) {
                    viewModel.addRecordedClip(file.absolutePath)
                } else {
                    viewModel.showToast(context.getString(R.string.message_recording_failed))
                }
            }
        }
    }

    LaunchedEffect(countdownRemaining) {
        if (countdownRemaining > 0) {
            delay(1000L)
            val next = countdownRemaining - 1
            countdownRemaining = next
            if (next == 0) startCaptureInternal()
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            activeRecordingMs = SystemClock.elapsedRealtime() - recordingStartMs
            if (state.totalDurationMs + activeRecordingMs >= state.exportProfile.maxRecordDurationMs) {
                activeRecording?.stop()
                activeRecording = null
                isRecording = false
            }
            delay(60L)
        }
        activeRecordingMs = 0L
    }

    LaunchedEffect(camera, state.zoomFraction, state.exposureFraction, state.flashOption) {
        val cam = camera ?: return@LaunchedEffect
        runCatching { cam.cameraControl.setLinearZoom(state.zoomFraction) }
        runCatching {
            val expRange = cam.cameraInfo.exposureState.exposureCompensationRange
            if (expRange.lower < expRange.upper) {
                val idx = (expRange.lower + (expRange.upper - expRange.lower) * state.exposureFraction).roundToInt()
                cam.cameraControl.setExposureCompensationIndex(idx)
            }
        }
        if (cam.cameraInfo.hasFlashUnit()) {
            runCatching { cam.cameraControl.enableTorch(state.flashOption == FlashOption.ON) }
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(hasCameraPermission, state.useFrontCamera, state.exportProfile.resolution) {
        if (!hasCameraPermission) return@DisposableEffect onDispose {}
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val quality = when (state.exportProfile.resolution) {
                    VideoResolutionPreset.SD_540P -> Quality.SD
                    VideoResolutionPreset.HD_720P -> Quality.HD
                    VideoResolutionPreset.FHD_1080P -> Quality.FHD
                }
                val capture = VideoCapture.withOutput(
                    Recorder.Builder().setQualitySelector(QualitySelector.from(quality)).build()
                )
                val selector = if (state.useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                val finalSelector = when {
                    provider.hasCamera(selector) -> selector
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> null
                }
                if (finalSelector == null) {
                    cameraUnavailable = true
                } else {
                    provider.unbindAll()
                    camera = provider.bindToLifecycle(lifecycleOwner, finalSelector, preview, capture)
                    videoCapture = capture
                    cameraUnavailable = false
                }
            }.onFailure {
                cameraUnavailable = true
            }
        }, executor)

        onDispose { runCatching { activeRecording?.stop() } }
    }

    fun toggleRecording() {
        if (countdownRemaining > 0) {
            countdownRemaining = 0
            return
        }
        if (isRecording) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            activeRecording?.stop()
            activeRecording = null
            isRecording = false
            return
        }
        if (videoCapture == null || !hasCameraPermission || cameraUnavailable) {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
            return
        }
        if (state.countdownOption != CountdownOption.OFF) {
            countdownRemaining = state.countdownOption.seconds
        } else {
            startCaptureInternal()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (hasCameraPermission && !cameraUnavailable) {
            AndroidView(
                factory = {
                    previewView.setOnTouchListener { _, event ->
                        if (event.action == MotionEvent.ACTION_UP) {
                            val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                            val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            runCatching { camera?.cameraControl?.startFocusAndMetering(action) }
                            focusPoint = Offset(event.x, event.y)
                        }
                        true
                    }
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
            FilterTintOverlay(filter = state.selectedFilter, intensity = state.filterIntensity)
            if (state.beautyLevel > 0.05f) {
                Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = state.beautyLevel * 0.07f)))
            }
            if (state.showGridGuide) {
                RuleOfThirdsGrid()
            }
        } else {
            val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_camera_backdrop) else null
            AsyncImage(
                model = R.drawable.img_camera_backdrop,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 8.dp,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Videocam, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(if (cameraUnavailable) R.string.label_camera_unavailable else R.string.label_camera_permission_title),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(if (cameraUnavailable) R.string.label_camera_unavailable_body else R.string.label_camera_permission_body),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                    if (!cameraUnavailable) {
                        Button(
                            onClick = { permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) },
                            modifier = Modifier.fillMaxWidth().testTag("grant_camera_button")
                        ) {
                            Text(stringResource(R.string.action_grant_camera))
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    OutlinedButton(
                        onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        modifier = Modifier.fillMaxWidth().testTag("import_video_card_button")
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_import_library))
                    }
                }
            }
        }

        // Countdown Overlay
        if (countdownRemaining > 0) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = countdownRemaining.toString(),
                    fontSize = 112.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        // Top scrim
        Box(
            modifier = Modifier.fillMaxWidth().height(140.dp).background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent))
            )
        )

        focusPoint?.let { offset ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((offset.x - 36f).roundToInt(), (offset.y - 36f).roundToInt()) }
                    .size(72.dp)
                    .border(2.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(10.dp))
            )
        }

        // Top controls
        Column(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SegmentedRecordProgressBar(
                clips = state.clips,
                activeRecordingMs = activeRecordingMs,
                maxDurationMs = state.exportProfile.maxRecordDurationMs,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBackToHub, modifier = Modifier.testTag("record_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                }

                Surface(
                    onClick = onOpenMusic,
                    color = if (state.selectedMusic != null) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f)
                    else Color.Black.copy(alpha = 0.56f),
                    shape = CircleShape,
                    modifier = Modifier.testTag("music_pill_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = stringResource(R.string.cd_pick_music),
                            tint = if (state.selectedMusic != null) MaterialTheme.colorScheme.tertiary else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.selectedMusic?.title ?: stringResource(R.string.label_add_sound),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TimecodeBadge(
                    currentMs = state.totalDurationMs + activeRecordingMs,
                    totalMs = state.exportProfile.maxRecordDurationMs
                )
            }
        }

        // Right vertical tool rail
        Column(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RailToolButton(Icons.Rounded.Cameraswitch, stringResource(R.string.label_flip), stringResource(R.string.cd_flip_camera), { viewModel.toggleCameraFacing() }, "flip_camera_button")
            RailToolButton(
                when (state.flashOption) {
                    FlashOption.OFF -> Icons.Rounded.FlashOff
                    FlashOption.ON -> Icons.Rounded.FlashOn
                    FlashOption.AUTO -> Icons.Rounded.FlashAuto
                },
                state.flashOption.label,
                stringResource(R.string.cd_toggle_flash),
                { viewModel.cycleFlash() },
                "flash_button",
                active = state.flashOption != FlashOption.OFF
            )
            RailToolButton(Icons.Rounded.Timer, state.countdownOption.label, stringResource(R.string.cd_timer), { viewModel.cycleCountdown() }, "timer_button", active = state.countdownOption != CountdownOption.OFF)
            RailToolButton(Icons.Rounded.GridOn, stringResource(R.string.label_grid), stringResource(R.string.cd_grid), { viewModel.toggleGridGuide() }, "grid_button", active = state.showGridGuide)
            RailToolButton(Icons.Rounded.AutoAwesome, stringResource(R.string.label_filters), stringResource(R.string.cd_filters), { showFiltersSheet = true }, "filters_button", active = state.selectedFilterId != "original")
            RailToolButton(Icons.Rounded.FaceRetouchingNatural, stringResource(R.string.label_smooth), stringResource(R.string.cd_beauty), { showBeautySheet = true }, "beauty_button", active = state.beautyLevel > 0.05f)
            RailToolButton(if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic, stringResource(if (state.isMuted) R.string.label_muted else R.string.label_mic), stringResource(R.string.cd_mute_audio), { viewModel.toggleMute() }, "mute_button", active = state.isMuted)
            RailToolButton(Icons.Rounded.Tune, stringResource(R.string.label_config), stringResource(R.string.cd_camera_config), { showConfigSheet = true }, "config_button")
        }

        // Bottom scrim
        Box(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(230.dp).background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
            )
        )

        // Bottom controls
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(color = Color.Black.copy(alpha = 0.52f), shape = RoundedCornerShape(16.dp)) {
                Row(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    RecordSpeed.entries.forEach { speed ->
                        val selected = speed == state.recordSpeed
                        Surface(
                            onClick = { viewModel.setRecordSpeed(speed) },
                            color = if (selected) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("speed_${speed.label}")
                        ) {
                            Text(
                                text = speed.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.Black else Color.White.copy(alpha = 0.82f),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("import_video_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, stringResource(R.string.cd_import_video), tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.label_import), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }

                val innerSize by animateDpAsState(if (isRecording) 30.dp else 62.dp, label = "shutter_size")
                val innerCorner by animateDpAsState(if (isRecording) 8.dp else 31.dp, label = "shutter_corner")
                val ringScale by animateFloatAsState(if (isRecording) 1.12f else 1.0f, label = "ring_scale")

                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .scale(ringScale)
                        .clip(CircleShape)
                        .border(4.dp, if (countdownRemaining > 0) MaterialTheme.colorScheme.secondary else Color.White, CircleShape)
                        .clickable { toggleRecording() }
                        .testTag("record_shutter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(innerSize)
                            .clip(RoundedCornerShape(innerCorner))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    AnimatedVisibility(visible = state.clips.isNotEmpty() && !isRecording, enter = fadeIn(), exit = fadeOut()) {
                        IconButton(onClick = { viewModel.deleteLastRecordedClip() }, modifier = Modifier.testTag("delete_last_clip_button")) {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.cd_delete_segment), tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }

                    Surface(
                        onClick = onOpenEditor,
                        color = if (state.clips.isNotEmpty()) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f),
                        shape = CircleShape,
                        modifier = Modifier.testTag("open_editor_button")
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (state.clips.isNotEmpty()) "${stringResource(R.string.label_edit)} (${state.clips.size})" else stringResource(R.string.label_edit),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.cd_next_editor), tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showFiltersSheet) {
        ModalBottomSheet(onDismissRequest = { showFiltersSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 20.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.label_filters), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { showFiltersSheet = false }) { Icon(Icons.Rounded.Close, stringResource(R.string.action_done)) }
                }
                FilterPresetStrip(state.filters, state.selectedFilterId, state.filterIntensity, { viewModel.selectFilter(it) }, { viewModel.setFilterIntensity(it) })
            }
        }
    }

    if (showBeautySheet) {
        ModalBottomSheet(onDismissRequest = { showBeautySheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.label_beauty_level), style = MaterialTheme.typography.titleMedium)
                Slider(value = state.beautyLevel, onValueChange = { viewModel.setBeautyLevel(it) })
                Spacer(Modifier.height(10.dp))
                Text("${stringResource(R.string.label_zoom)} (${(state.zoomFraction * 100).toInt()}%)", style = MaterialTheme.typography.titleMedium)
                Slider(value = state.zoomFraction, onValueChange = { viewModel.setZoomFraction(it) }, colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.secondary, activeTrackColor = MaterialTheme.colorScheme.secondary))
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.label_exposure), style = MaterialTheme.typography.titleMedium)
                Slider(value = state.exposureFraction, onValueChange = { viewModel.setExposureFraction(it) })
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showConfigSheet) {
        ModalBottomSheet(onDismissRequest = { showConfigSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
            val profile = state.exportProfile
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(stringResource(R.string.label_config), style = MaterialTheme.typography.titleLarge)
                Column {
                    Text(stringResource(R.string.label_duration), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15_000L to "15s", 30_000L to "30s", 60_000L to "60s").forEach { (ms, label) ->
                            FilterChip(selected = profile.maxRecordDurationMs == ms, onClick = { viewModel.updateExportProfile { it.copy(maxRecordDurationMs = ms) } }, label = { Text(label) })
                        }
                    }
                }
                Column {
                    Text(stringResource(R.string.label_resolution), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoResolutionPreset.entries.forEach { preset ->
                            FilterChip(selected = profile.resolution == preset, onClick = { viewModel.updateExportProfile { it.copy(resolution = preset) } }, label = { Text(preset.label) })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.label_hardware_encode), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = profile.hardwareEncode, onCheckedChange = { c -> viewModel.updateExportProfile { it.copy(hardwareEncode = c) } })
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun RailToolButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    active: Boolean = false
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp).testTag(testTag)
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(CircleShape).background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.42f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
    }
}
