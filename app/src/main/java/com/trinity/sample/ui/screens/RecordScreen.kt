package com.trinity.sample.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.CountdownOption
import com.trinity.sample.data.model.FlashOption
import com.trinity.sample.data.model.RecordSpeed
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.engine.LookPreview
import com.trinity.sample.ui.components.FilterTintOverlay
import com.trinity.sample.ui.components.RuleOfThirdsGrid
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.StudioStage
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
    var filterFrame by remember { mutableStateOf<Bitmap?>(null) }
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

    val importVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
    val canRecord = hasCameraPermission && !cameraUnavailable
    val actions = object : RecordActions {
        override fun back() = onBackToHub()
        override fun music() = onOpenMusic()
        override fun flip() = viewModel.toggleCameraFacing()
        override fun flash() = viewModel.cycleFlash()
        override fun timer() = viewModel.cycleCountdown()
        override fun filters() {
            // The filters are shown on what the camera sees now.
            filterFrame = previewView.bitmap
            showFiltersSheet = true
        }
        override fun mic() = viewModel.toggleMute()
        override fun settings() {
            showConfigSheet = true
        }
        override fun speed(speed: RecordSpeed) = viewModel.setRecordSpeed(speed)
        override fun import() = importVideo()
        override fun deleteLast() = viewModel.deleteLastRecordedClip()
        override fun edit() = onOpenEditor()
        override fun shutter() = toggleRecording()
    }

    LightStatusBarIcons()
    Box(Modifier.fillMaxSize().background(StudioStage)) {
        if (canRecord) {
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
            if (state.showGridGuide) RuleOfThirdsGrid()
            focusPoint?.let { point ->
                val half = with(LocalDensity.current) { 36.dp.toPx() }
                Box(
                    Modifier.absoluteOffset { IntOffset((point.x - half).roundToInt(), (point.y - half).roundToInt()) }
                        .size(72.dp).border(2.dp, Color.White, RoundedCornerShape(16.dp))
                )
            }
        } else {
            CameraNeeded(
                isMissing = cameraUnavailable,
                onAllow = { permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) },
                onImport = importVideo
            )
        }
        RecordControls(state, isRecording, countdownRemaining > 0, activeRecordingMs, canRecord, actions)
        if (countdownRemaining > 0) Countdown(countdownRemaining)
    }

    if (showFiltersSheet) {
        ModalBottomSheet({ showFiltersSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = StudioBackground) {
            Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
                SheetTitle(stringResource(R.string.label_filters))
                FiltersPanel(
                    state.filters, state.selectedFilterId, state.filterIntensity, filterFrame,
                    { picture, filter -> LookPreview.render(context.assets, picture, filter) }, viewModel::selectFilter, viewModel::setFilterIntensity
                )
            }
        }
    }
    if (showConfigSheet) {
        ModalBottomSheet({ showConfigSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = StudioBackground) {
            Box(Modifier.navigationBarsPadding()) {
                RecordSettings(state, viewModel::toggleGridGuide, viewModel::setZoomFraction, viewModel::setExposureFraction, viewModel::updateExportProfile)
            }
        }
    }
}

/** White clock and battery over the camera, and dark ones again on the next screen. */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    val window = (LocalContext.current as? Activity)?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = true
            bars.isAppearanceLightNavigationBars = true
        }
    }
}
