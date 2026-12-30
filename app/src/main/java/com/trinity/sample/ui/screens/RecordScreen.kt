package com.trinity.sample.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Surface
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.camera.CameraFrame
import com.trinity.sample.camera.CameraSession
import com.trinity.sample.camera.CameraSetup
import com.trinity.sample.camera.CameraStatus
import com.trinity.sample.camera.LiveLooks
import com.trinity.sample.camera.LiveSong
import com.trinity.sample.camera.RecordingRules
import com.trinity.sample.camera.SongPlan
import com.trinity.sample.camera.Zoom
import com.trinity.sample.data.model.CountdownOption
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.FlashOption
import com.trinity.sample.data.model.RecordSpeed
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.LocalTileMaker
import com.trinity.sample.ui.components.RuleOfThirdsGrid
import com.trinity.sample.ui.components.rememberTileMaker
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addRecording
import com.trinity.sample.ui.viewmodel.changeLiveLook
import com.trinity.sample.ui.viewmodel.liveLook
import com.trinity.sample.ui.viewmodel.openDraft
import com.trinity.sample.ui.viewmodel.removeLastClip
import com.trinity.sample.ui.viewmodel.removeSongs
import com.trinity.sample.ui.viewmodel.tapMic
import com.trinity.sample.ui.viewmodel.wantsMic
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [faceTools] draws on faces and [backdropTools] changes what is behind the person. Both bring their own tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordScreen(
    viewModel: StudioViewModel,
    onBackToHub: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenMusic: () -> Unit,
    faceTools: FaceTools? = null,
    backdropTools: BackdropTools? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val activity = LocalActivity.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val look by viewModel.liveLook.collectAsStateWithLifecycle()

    // --- The song ---

    val songPlan = remember(state.project, state.recordSpeed, state.exportProfile.maxRecordDurationMs) {
        SongPlan.of(state.project, state.recordSpeed.multiplier, state.exportProfile.maxRecordDurationMs)
    }
    val wantsMic = state.wantsMic(songPlan != null)
    var isSongOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        viewModel.isSongForCamera = false
        // The editor's own sound would play into the clip.
        viewModel.player.pause()
    }
    // Reading a song takes seconds, which nobody wants to wait for after pressing record.
    LaunchedEffect(songPlan?.clips?.map { it.path }) { songPlan?.clips?.forEach { viewModel.container.pcmCache.pcm(it.path) } }

    // --- What the phone allows ---

    fun isAllowed(permission: String) = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    var mayUseCamera by remember { mutableStateOf(isAllowed(Manifest.permission.CAMERA)) }
    var mayUseMic by remember { mutableStateOf(isAllowed(Manifest.permission.RECORD_AUDIO)) }
    var mustOpenSettings by rememberSaveable { mutableStateOf(false) }
    var hasAskedForMic by rememberSaveable { mutableStateOf(false) }
    var isRecordingWanted by remember { mutableStateOf(false) }

    // --- The camera ---

    var recordingFor by remember { mutableStateOf(viewModel.openDraft()) }
    val session = remember {
        CameraSession(context, faceTools?.newStage, backdropTools?.newStage) { viewModel.addRecording(it, recordingFor) }
    }
    DisposableEffect(session) { onDispose { session.close() } }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var countdown by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    /** Getting the song ready, right before the recording. */
    var starting by remember { mutableStateOf<Job?>(null) }
    fun stopStarting() {
        starting?.cancel()
    }
    val isBusy = session.isRecording || countdown > 0 || starting != null
    var isTrayOpen by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(LooksTab.FILTERS) }
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var isComparing by remember { mutableStateOf(false) }
    var isZooming by remember { mutableStateOf(false) }
    /** The project right after a clip was deleted. While it is still like that, the clip can come back. */
    var afterDelete by remember { mutableStateOf<EditorSnapshot?>(null) }

    val isSideways = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val (wide, high) = CameraFrame.shape(CameraFrame.aspect(state.project, isSideways))
    val aspect = wide.toFloat() / high
    val wantedSetup = CameraSetup(state.useFrontCamera, CameraFrame.shortSide(state.exportProfile.resolution), aspect, rememberScreenRotation())
    // Nothing starts the camera again in the middle of a clip.
    var setup by remember { mutableStateOf(wantedSetup) }
    if (!isBusy && setup != wantedSetup) SideEffect { setup = wantedSetup }

    LaunchedEffect(mayUseCamera, setup, session.attempt) {
        if (mayUseCamera) session.bind(lifecycleOwner, previewView.surfaceProvider, setup)
    }
    LaunchedEffect(look, state.filters) { session.show(look, state.filters.find { it.id == look.filterId && it.id != FilterPreset.NONE }) }
    SideEffect {
        session.speed = state.recordSpeed.multiplier
        session.isPlain = isComparing
    }
    LaunchedEffect(session.status, session.attempt, setup, state.exposureFraction) { session.setBrightness(state.exposureFraction) }
    // CameraX turns the light off whenever the app is left.
    LaunchedEffect(session.status, session.hasLight, state.flashOption) {
        if (session.status == CameraStatus.OPEN) session.setLight(state.flashOption == FlashOption.ON)
    }
    LaunchedEffect(session.status, session.attempt, setup) {
        // Something is wrong if the camera runs and still nothing is seen.
        val before = session.drawn
        delay(WAIT_FOR_PICTURE_MS)
        if (session.status == CameraStatus.OPEN && session.drawn == before && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) session.rescue()
    }
    LaunchedEffect(session.hasLooks) {
        if (!session.hasLooks) {
            isTrayOpen = false
            viewModel.showToast(context.getString(R.string.camera_no_looks))
        }
    }

    if (backdropTools != null) TellAboutBackdrop(backdropTools, viewModel::showToast)

    // The screen neither goes dark nor turns in the middle of a clip.
    val view = LocalView.current
    DisposableEffect(isBusy) {
        view.keepScreenOn = isBusy
        if (isBusy) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose {
            view.keepScreenOn = false
            if (isBusy) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // They can have changed in the phone's settings.
        mayUseCamera = isAllowed(Manifest.permission.CAMERA)
        mayUseMic = isAllowed(Manifest.permission.RECORD_AUDIO)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        countdown = 0
        isComparing = false
        stopStarting()
        session.stop()
    }

    // --- Recording ---

    fun startRecording() {
        val room = RecordingRules.roomMs(state.totalDurationMs, state.exportProfile.maxRecordDurationMs, state.recordSpeed.multiplier)
        val dir = MediaUtils.mediaDir(context)
        when {
            room == 0L -> viewModel.showToast(context.getString(R.string.camera_video_full, MediaUtils.formatCompactDuration(state.totalDurationMs)))
            dir.usableSpace in 1L until RecordingRules.FREE_BYTES -> viewModel.showToast(context.getString(R.string.camera_storage_full))
            else -> {
                recordingFor = viewModel.openDraft()
                isComparing = false
                session.isPlain = false
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val file = File(dir, "trinity_rec_${System.currentTimeMillis()}.mp4")
                val hasSound = mayUseMic && wantsMic
                fun record(song: LiveSong?) {
                    if (!session.record(file, hasSound, room, song)) viewModel.showToast(context.getString(R.string.message_recording_failed))
                }
                if (songPlan == null) return record(null)
                val job = scope.launch(start = CoroutineStart.LAZY) {
                    try {
                        val note = launch {
                            delay(600L)
                            viewModel.say(R.string.camera_song_wait)
                        }
                        // Out loud it would get into the microphone and then be heard twice.
                        val (song, trouble) = LiveSong.open(context, viewModel.container.pcmCache, songPlan, !hasSound || viewModel.voice.hasHeadphones()) {
                            if (session.isRecording) viewModel.say(R.string.camera_song_stopped)
                            session.stop()
                        }
                        note.cancel()
                        when (trouble) {
                            LiveSong.Trouble.BROKEN -> viewModel.say(R.string.camera_song_broken)
                            LiveSong.Trouble.BUSY -> viewModel.say(R.string.camera_song_busy)
                            null -> record(song)
                        }
                    } finally {
                        starting = null
                    }
                }
                starting = job
                job.start()
            }
        }
    }

    fun beginRecording() {
        if (state.countdownOption != CountdownOption.OFF) countdown = state.countdownOption.seconds else startRecording()
    }

    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000L)
            countdown--
            if (countdown == 0) startRecording()
        }
    }

    fun openSettings() {
        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
    }

    fun mayAskAgain(permission: String) = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
        answers[Manifest.permission.CAMERA]?.let { isYes ->
            mayUseCamera = isYes
            mustOpenSettings = !isYes && !mayAskAgain(Manifest.permission.CAMERA)
        }
        answers[Manifest.permission.RECORD_AUDIO]?.let { isYes ->
            mayUseMic = isYes
            hasAskedForMic = true
            if (!isYes && !isRecordingWanted && mayUseCamera && !mayAskAgain(Manifest.permission.RECORD_AUDIO)) {
                viewModel.showToast(context.getString(R.string.camera_allow_mic_settings))
            }
        }
        // A clip without sound is what someone gets who does not want to be heard.
        if (isRecordingWanted && mayUseCamera) beginRecording()
        isRecordingWanted = false
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importVideoUri(uri) { ok -> if (ok) onOpenEditor() }
    }
    val importVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }

    fun openTray() {
        isTrayOpen = !isTrayOpen
        // While recording the pictures from before are good enough, and making new ones would take time from the camera.
        if (isTrayOpen && (picture == null || !session.isRecording)) session.takePicture(TILE_SIDE) { picture = it }
    }
    LaunchedEffect(setup.isFront, session.status) {
        if (isTrayOpen && session.status == CameraStatus.OPEN) session.takePicture(TILE_SIDE) { picture = it }
    }

    BackHandler {
        when {
            session.isRecording -> session.stop()
            countdown > 0 -> countdown = 0
            starting != null -> stopStarting()
            isTrayOpen -> isTrayOpen = false
            else -> onBackToHub()
        }
    }

    fun askForMic() {
        if (hasAskedForMic && !mayAskAgain(Manifest.permission.RECORD_AUDIO)) openSettings() else permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
    }

    fun chooseSong() {
        viewModel.isSongForCamera = true
        onOpenMusic()
    }

    /** The clip that was just recorded is not in the project yet, so nobody knows where the next one begins. */
    fun isAdding() = session.isEnding || state.recordingsOnTheWay > 0

    val actions = object : RecordActions {
        override fun back() {
            if (session.isRecording) session.stop() else if (countdown > 0) countdown = 0 else if (starting != null) stopStarting() else onBackToHub()
        }
        override fun music() {
            if (state.selectedMusic != null) isSongOpen = true else chooseSong()
        }
        override fun flip() = viewModel.toggleCameraFacing()
        override fun flash() = viewModel.cycleFlash()
        override fun timer() = viewModel.cycleCountdown()
        override fun looks() = openTray()
        override fun mic() {
            if (viewModel.tapMic(songPlan != null, mayUseMic)) askForMic()
        }
        override fun settings() {
            isSettingsOpen = true
        }
        override fun speed(speed: RecordSpeed) = viewModel.setRecordSpeed(speed)
        override fun import() = importVideo()
        override fun deleteLast() {
            // The last clip is the one that was just recorded, and not the one before it.
            if (!isAdding()) afterDelete = viewModel.removeLastClip()
        }
        override fun undoDelete() {
            if (state.project == afterDelete) viewModel.undo()
            afterDelete = null
        }
        override fun edit() = onOpenEditor()
        override fun shutter() = when {
            countdown > 0 -> countdown = 0
            starting != null -> stopStarting()
            session.isRecording -> {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                session.stop()
            }
            !session.canRecord || isAdding() -> Unit
            !mayUseMic && wantsMic && !hasAskedForMic -> {
                isRecordingWanted = true
                permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            }
            else -> beginRecording()
        }
    }

    // --- The screen ---

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val need = cameraNeed(mayUseCamera, mustOpenSettings, session.status)
    val touch = object : CameraTouch {
        override fun tap(at: Offset) {
            if (isTrayOpen) {
                isTrayOpen = false
                return
            }
            session.focus(previewView.meteringPointFactory.createPoint(at.x, at.y))
            focusPoint = at
        }
        override fun swipe(by: Int) {
            if (session.hasLooks) viewModel.changeLiveLook { LiveLooks.next(it, state.filters, if (isRtl) -by else by) }
        }
        override fun hold(isDown: Boolean) {
            // What is seen is recorded, so there is no comparing in the middle of a clip.
            if (!isBusy) isComparing = isDown && session.hasLooks && !look.isPlain
        }
        override fun pinch(by: Float) {
            session.zoomTo(session.zoom * by)
            isZooming = true
        }
    }
    LaunchedEffect(session.zoom, isZooming) {
        if (isZooming) {
            delay(900L)
            isZooming = false
        }
    }
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(900L)
            focusPoint = null
        }
    }
    LaunchedEffect(afterDelete) {
        if (afterDelete != null) {
            delay(6_000L)
            afterDelete = null
        }
    }

    // One for the whole screen, so that the pictures of the effects are still there when the tray opens again.
    val tiles = rememberTileMaker()
    CompositionLocalProvider(LocalTileMaker provides tiles) {
        Box(Modifier.fillMaxSize().background(StudioBackground)) {
            if (need == null) {
                CameraStage(aspect) {
                    AndroidView({ previewView }, Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().cameraTouch(touch).testTag("camera_picture"))
                    CameraMarks(
                        state.showGridGuide, focusPoint, if (isZooming) session.zoom else null, isComparing,
                        state.filters.find { it.id == look.filterId }?.name.orEmpty()
                    )
                }
            } else {
                GlowBackdrop(null)
                CameraNeeded(need, {
                    when (need) {
                        CameraNeed.PERMISSION -> permissions.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                        CameraNeed.PERMISSION_IN_SETTINGS -> openSettings()
                        else -> session.retry()
                    }
                }, importVideo)
            }
            RecordControls(
                state,
                RecordView(
                    canRecord = need == null, isRecording = session.isRecording, isCountingDown = countdown > 0 || starting != null,
                    activeMs = RecordingRules.onTimeline(session.recordedMs, state.recordSpeed.multiplier), hasLooks = session.hasLooks,
                    isLookOn = !look.isPlain, isTrayOpen = isTrayOpen && need == null && countdown == 0, hasLight = session.hasLight,
                    canFlip = session.hasBothSides, mayUseMic = mayUseMic, hasSong = songPlan != null, isSilenced = session.isSilenced,
                    canUndoDelete = afterDelete != null && afterDelete == state.project
                ),
                actions
            ) {
                LooksTray(
                    look, state.filters, state.effects, faceTools, picture, session.isRecording, viewModel::changeLiveLook, { isTrayOpen = false }, tab, { tab = it },
                    if (session.isRecording) Modifier else Modifier.navigationBarsPadding(), backdropTools
                )
            }
            if (countdown > 0) Countdown(countdown)
        }
    }

    if (isSongOpen) {
        ModalBottomSheet({ isSongOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = StudioDock) {
            Box(Modifier.navigationBarsPadding()) {
                SongSheet(state.selectedMusic?.title.orEmpty(), if (songPlan == null) null else state.isMicOnWithSong && mayUseMic, actions::mic, {
                    isSongOpen = false
                    chooseSong()
                }) {
                    isSongOpen = false
                    viewModel.removeSongs()
                }
            }
        }
    }

    if (isSettingsOpen) {
        ModalBottomSheet({ isSettingsOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = StudioDock) {
            Box(Modifier.navigationBarsPadding()) {
                RecordSettings(state, session.zoom, session.zoomRange, viewModel::toggleGridGuide, session::zoomTo, viewModel::setExposureFraction, viewModel::updateExportProfile)
            }
        }
    }
}

/** Why there is no picture, or null if there is one or it is on its way. */
internal fun cameraNeed(mayUseCamera: Boolean, mustOpenSettings: Boolean, status: CameraStatus): CameraNeed? = when {
    !mayUseCamera -> if (mustOpenSettings) CameraNeed.PERMISSION_IN_SETTINGS else CameraNeed.PERMISSION
    else -> when (status) {
        CameraStatus.STARTING, CameraStatus.OPEN -> null
        CameraStatus.BUSY -> CameraNeed.BUSY
        CameraStatus.BLOCKED -> CameraNeed.BLOCKED
        CameraStatus.BROKEN -> CameraNeed.BROKEN
        CameraStatus.MISSING -> CameraNeed.MISSING
    }
}

/** The camera picture in the shape of the project: what is outside of it is not recorded either. */
@Composable
internal fun CameraStage(aspect: Float, content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val (w, h) = CameraFrame.fit(aspect, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        // On a long phone it sits right below the clock, and the buttons get the free room at the bottom.
        val free = constraints.maxHeight - h
        val top = if (aspect < 1f) minOf(WindowInsets.statusBars.getTop(density).toFloat(), free) else free / 2
        Box(
            Modifier.align(Alignment.TopCenter).offset { IntOffset(0, top.roundToInt()) }.size(with(density) { w.toDp() }, with(density) { h.toDp() }),
            content = content
        )
    }
}

/** What is drawn over the camera picture but not recorded. */
@Composable
internal fun BoxScope.CameraMarks(hasGrid: Boolean, focus: Offset?, zoom: Float?, isComparing: Boolean, filterName: String) {
    if (hasGrid) RuleOfThirdsGrid()
    focus?.let { point ->
        val half = with(LocalDensity.current) { 36.dp.toPx() }
        Box(
            Modifier.absoluteOffset { IntOffset((point.x - half).roundToInt(), (point.y - half).roundToInt()) }
                .size(72.dp).border(2.dp, Color.White, RoundedCornerShape(16.dp))
        )
    }
    // Only when it changes, not when the screen opens.
    var known by remember { mutableStateOf(filterName) }
    var isNew by remember { mutableStateOf(false) }
    LaunchedEffect(filterName) {
        if (known.isEmpty() || known == filterName) {
            known = filterName
            return@LaunchedEffect
        }
        known = filterName
        isNew = true
        delay(1_100L)
        isNew = false
    }
    val words = when {
        isComparing -> stringResource(R.string.camera_plain)
        zoom != null -> stringResource(R.string.camera_zoom, Zoom.label(zoom))
        else -> filterName
    }
    AnimatedVisibility(isComparing || zoom != null || isNew, Modifier.align(Alignment.Center), enter = fadeIn(), exit = fadeOut()) {
        Text(
            words, style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.background(Smoke, CircleShape).padding(horizontal = 24.dp, vertical = 10.dp).testTag("camera_words")
        )
    }
}

/** Surface.ROTATION_ of the screen, also when it goes from one side straight to the other. */
@Composable
private fun rememberScreenRotation(): Int {
    val view = LocalView.current
    // A new configuration reads it again.
    val configuration = LocalConfiguration.current
    var turns by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    DisposableEffect(context) {
        val displays = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                turns++
            }
        }
        displays.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { displays.unregisterDisplayListener(listener) }
    }
    return remember(configuration, turns, view) { view.display?.rotation ?: Surface.ROTATION_0 }
}

/** Long enough for a slow phone to open the camera. */
private const val WAIT_FOR_PICTURE_MS = 8_000L
private const val TILE_SIDE = 240
