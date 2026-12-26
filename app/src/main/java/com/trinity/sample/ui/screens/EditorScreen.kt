package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.DefaultTimelineMathEngine
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.gl.RenderFrameParams
import com.trinity.sample.ui.components.GlVideoPreview
import com.trinity.sample.ui.components.MultiTrackTimeline
import com.trinity.sample.ui.theme.AmberAudio
import com.trinity.sample.ui.theme.CoralRecord
import com.trinity.sample.ui.theme.CyanAccent
import com.trinity.sample.ui.theme.Obsidian
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.theme.StudioHairline
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VioletFx
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class EditorDockTool(val label: String, val icon: ImageVector, val accent: Color) {
    EDIT("Edit", Icons.Rounded.ContentCut, Color.White),
    CANVAS("Canvas", Icons.Outlined.AspectRatio, CyanAccent),
    FILTERS("Filters", Icons.Outlined.Palette, CyanAccent),
    EFFECTS("FX", Icons.Rounded.AutoAwesome, VioletFx),
    ADJUST("Adjust", Icons.Outlined.Tune, AmberAudio),
    TEXT("Text", Icons.Outlined.Title, AmberAudio),
    STICKERS("Overlays", Icons.Rounded.EmojiEmotions, CoralRecord),
    KEYFRAME("Keyframe", Icons.Rounded.Diamond, AmberAudio),
    AUDIO("Audio", Icons.Outlined.GraphicEq, CyanAccent)
}

@Composable
fun EditorScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onOpenMusicPicker: () -> Unit,
    onOpenExport: () -> Unit
) {
    BackHandler(onBack = onBack)

    val timelineMath = remember { DefaultTimelineMathEngine() }
    var activeTool by remember { mutableStateOf(EditorDockTool.EDIT) }
    var isPlaying by remember { mutableStateOf(false) }
    var isFullscreenPreview by remember { mutableStateOf(false) }
    var playheadGlobalMs by remember { mutableLongStateOf(0L) }
    var pendingSeekLocalMs by remember { mutableStateOf<Long?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(state.projectTitle) { mutableStateOf(state.projectTitle) }

    val addClipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importVideoUri(uri)
    }
    val replaceClipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importVideoUri(uri, replaceIndex = state.selectedClipIndex)
    }

    val totalDurationMs = state.totalDurationMs.coerceAtLeast(0L)
    val location = remember(state.clips, playheadGlobalMs) {
        timelineMath.locatePlayhead(state.clips, playheadGlobalMs)
    }
    val activeClip = state.clips.getOrNull(location?.clipIndex ?: state.selectedClipIndex) ?: state.selectedClip
    val clipOffsetMs = remember(state.clips, location?.clipIndex) {
        timelineMath.globalOffsetForClip(state.clips, location?.clipIndex ?: 0)
    }
    val localEffectiveMs = (playheadGlobalMs - clipOffsetMs).coerceAtLeast(0L)

    // Keep background music player synchronized during playback
    var bgmPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { bgmPlayer?.stop(); bgmPlayer?.release() }
            bgmPlayer = null
        }
    }
    LaunchedEffect(state.selectedMusic?.path) {
        runCatching { bgmPlayer?.stop(); bgmPlayer?.release() }
        bgmPlayer = null
        val track = state.selectedMusic ?: return@LaunchedEffect
        val mp = MediaPlayer()
        runCatching {
            mp.setDataSource(track.path)
            mp.isLooping = true
            mp.setVolume(state.musicVolume, state.musicVolume)
            mp.prepare()
            bgmPlayer = mp
        }.onFailure { runCatching { mp.release() } }
    }
    LaunchedEffect(isPlaying, bgmPlayer) {
        val mp = bgmPlayer ?: return@LaunchedEffect
        runCatching {
            if (isPlaying && !mp.isPlaying) mp.start()
            else if (!isPlaying && mp.isPlaying) mp.pause()
        }
    }
    LaunchedEffect(state.musicVolume, bgmPlayer) {
        runCatching { bgmPlayer?.setVolume(state.musicVolume, state.musicVolume) }
    }

    // Advance playhead timer for freeze-frame still clips
    LaunchedEffect(isPlaying, activeClip?.id, activeClip?.isFreezeFrame) {
        while (isPlaying && activeClip?.isFreezeFrame == true) {
            delay(40L)
            val next = playheadGlobalMs + 40L
            if (next >= totalDurationMs) {
                playheadGlobalMs = 0L
                isPlaying = false
            } else {
                playheadGlobalMs = next
            }
        }
    }

    // Compute live GLSL shader parameters for exact frame parity with baked export
    val activeFilter = state.selectedFilter
    val activeFx = remember(state.appliedEffects, playheadGlobalMs) {
        state.appliedEffects.lastOrNull { playheadGlobalMs in it.startMs..it.endMs }
    }
    val evaluatedKf = remember(activeClip?.keyframes, localEffectiveMs) {
        InterpolationEngine.evaluateKeyframes(activeClip?.keyframes.orEmpty(), localEffectiveMs)
    }
    val evaluatedSpeed = remember(activeClip?.speed, activeClip?.speedCurve, localEffectiveMs) {
        if (activeClip == null) 1f
        else {
            val prog = (localEffectiveMs.toFloat() / activeClip.effectiveDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
            InterpolationEngine.evaluateSpeedCurve(activeClip.speedCurve, prog, activeClip.speed)
        }
    }
    val renderParams = remember(
        state.canvasConfig, activeClip?.displayWidth, activeClip?.displayHeight,
        activeFilter, state.filterIntensity, state.adjustments,
        activeFx?.preset?.effectType, playheadGlobalMs, evaluatedKf
    ) {
        RenderFrameParams(
            canvasConfig = state.canvasConfig,
            videoWidth = activeClip?.displayWidth ?: 720,
            videoHeight = activeClip?.displayHeight ?: 1280,
            lutAssetPath = activeFilter?.lutAssetPath,
            filterIntensity = if (activeFilter == null || activeFilter.id == "original") 0f else state.filterIntensity,
            adjustments = state.adjustments,
            fallbackContrast = activeFilter?.contrast ?: 1f,
            fallbackSaturation = activeFilter?.saturation ?: 1f,
            fallbackBrightness = activeFilter?.brightness ?: 0f,
            fallbackTintR = activeFilter?.tintRed ?: 1f,
            fallbackTintG = activeFilter?.tintGreen ?: 1f,
            fallbackTintB = activeFilter?.tintBlue ?: 1f,
            effectType = activeFx?.preset?.effectType ?: GlEffectType.NONE,
            effectElapsedSec = playheadGlobalMs / 1000f,
            keyframe = evaluatedKf
        )
    }

    val canvasAspect = remember(state.canvasConfig.aspectRatio, activeClip?.displayWidth, activeClip?.displayHeight) {
        state.canvasConfig.aspectRatio.ratio ?: run {
            val w = activeClip?.displayWidth ?: 720
            val h = activeClip?.displayHeight ?: 1280
            (w.toFloat() / h.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.2f)
        }
    }

    Scaffold(
        containerColor = Obsidian
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
        ) {
            // Top Compact Studio Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Obsidian)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showRenameDialog = true }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = state.projectTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.canvasConfig.aspectRatio.label} · ${state.canvasConfig.scaleMode.label}" +
                            if (activeFilter != null && activeFilter.id != "original") " · ${activeFilter.name}" else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = CyanAccent
                    )
                }
                IconButton(onClick = { viewModel.saveCurrentDraft() }, modifier = Modifier.testTag("editor_save_draft")) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save draft", tint = TextSecondary)
                }
                Button(
                    onClick = {
                        isPlaying = false
                        viewModel.saveCurrentDraft(silent = true)
                        onOpenExport()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRecord, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp).testTag("editor_export_button")
                ) {
                    Text("Export", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(4.dp))
            }

            // Live OpenGL ES Preview Canvas Stage
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (isFullscreenPreview) 1f else 0.50f)
                    .background(Color(0xFF050608))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                if (state.clips.isEmpty()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Import a clip to start editing", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Button(
                            onClick = { addClipLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralRecord)
                        ) {
                            Icon(Icons.Rounded.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Import Video")
                        }
                    }
                } else {
                    BoxWithConstraints(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .aspectRatio(canvasAspect, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, StudioOutline, RoundedCornerShape(10.dp))
                    ) {
                        val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                        val density = LocalDensity.current

                        GlVideoPreview(
                            clip = activeClip,
                            params = renderParams,
                            isPlaying = isPlaying,
                            effectivePlaybackSpeed = evaluatedSpeed,
                            volume = if (activeClip?.isMuted == true) 0f else state.originalVolume,
                            seekRequestMs = pendingSeekLocalMs,
                            onSeekConsumed = { pendingSeekLocalMs = null },
                            onPositionUpdateMs = { localSrcMs ->
                                val c = activeClip ?: return@GlVideoPreview
                                val rel = ((localSrcMs - c.safeTrimStartMs).coerceAtLeast(0L) / c.speed.coerceIn(0.25f, 4f)).toLong()
                                playheadGlobalMs = (clipOffsetMs + rel).coerceIn(0L, totalDurationMs)
                            },
                            onClipEnded = {
                                val nextIdx = (location?.clipIndex ?: 0) + 1
                                if (nextIdx < state.clips.size) {
                                    playheadGlobalMs = timelineMath.globalOffsetForClip(state.clips, nextIdx)
                                    viewModel.selectClip(nextIdx)
                                } else {
                                    isPlaying = false
                                    playheadGlobalMs = 0L
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Active PIP overlays
                        state.pipOverlays.filter { playheadGlobalMs in it.startMs..it.endMs }.forEach { pip ->
                            PipOverlayChip(
                                pip = pip,
                                isSelected = pip.id == state.selectedPipId,
                                stageW = stageW,
                                stageH = stageH,
                                onSelect = { viewModel.selectPip(pip.id) },
                                onDrag = { dx, dy ->
                                    viewModel.updatePip(pip.id) {
                                        it.copy(
                                            positionX = (it.positionX + dx / stageW).coerceIn(0.1f, 0.9f),
                                            positionY = (it.positionY + dy / stageH).coerceIn(0.1f, 0.9f)
                                        )
                                    }
                                }
                            )
                        }

                        // Active Sticker overlays
                        state.stickers.filter { playheadGlobalMs in it.startMs..it.endMs }.forEach { st ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset {
                                        IntOffset(
                                            (st.positionX * stageW - 24f).roundToInt(),
                                            (st.positionY * stageH - 24f).roundToInt()
                                        )
                                    }
                                    .pointerInput(st.id) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            viewModel.updateSticker(st.id) {
                                                it.copy(
                                                    positionX = (it.positionX + drag.x / stageW).coerceIn(0.08f, 0.92f),
                                                    positionY = (it.positionY + drag.y / stageH).coerceIn(0.08f, 0.92f)
                                                )
                                            }
                                        }
                                    }
                                    .clickable { viewModel.selectSticker(st.id) }
                            ) {
                                Text(st.glyph, fontSize = (36f * st.scale).sp)
                            }
                        }

                        // Active Title Overlays
                        state.textOverlays.filter { playheadGlobalMs in it.startMs..it.endMs }.forEach { item ->
                            val bg = when (item.style) {
                                TextStylePreset.PILL -> Color.Black.copy(alpha = 0.65f)
                                TextStylePreset.SUBTITLE -> Color.Black.copy(alpha = 0.55f)
                                else -> Color.Transparent
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset {
                                        IntOffset(
                                            (item.positionX * stageW - 60f).roundToInt(),
                                            (item.positionY * stageH - 20f).roundToInt()
                                        )
                                    }
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .border(
                                        width = if (item.id == state.selectedTextId) 1.dp else 0.dp,
                                        color = if (item.id == state.selectedTextId) AmberAudio else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .pointerInput(item.id) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            viewModel.updateTextOverlay(item.id) {
                                                it.copy(
                                                    positionX = (it.positionX + drag.x / stageW).coerceIn(0.1f, 0.9f),
                                                    positionY = (it.positionY + drag.y / stageH).coerceIn(0.1f, 0.9f)
                                                )
                                            }
                                        }
                                    }
                                    .clickable { viewModel.selectTextOverlay(item.id) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = item.text,
                                    color = parseHexColor(item.colorHex),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = with(density) { (15f * item.scale).sp }
                                )
                            }
                        }

                        // Active Timed Captions at lower third
                        val activeCaption = state.captions.firstOrNull { playheadGlobalMs in it.startMs..it.endMs }
                        if (activeCaption != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 16.dp, start = 12.dp, end = 12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = activeCaption.text,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Subtle active FX badge inside preview corner
                        if (activeFx != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(VioletFx.copy(alpha = 0.85f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = activeFx.preset.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Compact Transport Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioDock)
                    .border(0.5.dp, StudioHairline)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, "Undo", tint = if (state.canUndo) TextPrimary else TextMuted, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, "Redo", tint = if (state.canRedo) TextPrimary else TextMuted, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${MediaUtils.formatTimeMs(playheadGlobalMs)} / ${MediaUtils.formatTimeMs(totalDurationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            if (state.clips.isNotEmpty()) isPlaying = !isPlaying
                        }
                        .testTag("editor_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { addClipLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }) {
                    Icon(Icons.Rounded.Add, "Add clip", tint = CyanAccent, modifier = Modifier.size(22.dp))
                }
                IconButton(onClick = { isFullscreenPreview = !isFullscreenPreview }) {
                    Icon(
                        if (isFullscreenPreview) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        "Toggle fullscreen",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = !isFullscreenPreview) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Stacked Multi-Track Filmstrip + Waveform Timeline
                    if (state.clips.isNotEmpty()) {
                        MultiTrackTimeline(
                            clips = state.clips,
                            selectedClipIndex = location?.clipIndex ?: state.selectedClipIndex,
                            effects = state.appliedEffects,
                            textOverlays = state.textOverlays,
                            captions = state.captions,
                            stickers = state.stickers,
                            pipOverlays = state.pipOverlays,
                            selectedMusic = state.selectedMusic,
                            bgmPeaks = state.bgmPeaks,
                            voiceovers = state.voiceovers,
                            beatMarkersMs = state.beatMarkersMs,
                            playheadMs = playheadGlobalMs,
                            totalDurationMs = totalDurationMs,
                            onSelectClip = { idx ->
                                viewModel.selectClip(idx)
                                val offset = timelineMath.globalOffsetForClip(state.clips, idx)
                                playheadGlobalMs = offset
                                pendingSeekLocalMs = state.clips[idx].safeTrimStartMs
                            },
                            onSeekMs = { requestedMs ->
                                val snapped = InterpolationEngine.snapToNearestBeat(requestedMs, state.beatMarkersMs)
                                playheadGlobalMs = snapped
                                val targetLoc = timelineMath.locatePlayhead(state.clips, snapped)
                                if (targetLoc != null) {
                                    viewModel.selectClip(targetLoc.clipIndex)
                                    pendingSeekLocalMs = targetLoc.localPositionMs
                                }
                            },
                            onBeatMarkerClick = { markerMs ->
                                playheadGlobalMs = markerMs
                                val targetLoc = timelineMath.locatePlayhead(state.clips, markerMs)
                                if (targetLoc != null) {
                                    pendingSeekLocalMs = targetLoc.localPositionMs
                                }
                            }
                        )
                    }

                    // Active Tool Drawer Surface
                    Surface(
                        color = StudioSurfaceHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        when (activeTool) {
                            EditorDockTool.EDIT -> EditClipPanel(
                                clip = activeClip,
                                clipCount = state.clips.size,
                                selectedClipIndex = location?.clipIndex ?: state.selectedClipIndex,
                                onSplit = { viewModel.splitAtPlayhead(playheadGlobalMs) },
                                onFreezeFrame = { viewModel.insertFreezeFrameAt(playheadGlobalMs) },
                                onDuplicate = { viewModel.duplicateClip(state.selectedClipIndex) },
                                onMoveLeft = { viewModel.moveClip(state.selectedClipIndex, state.selectedClipIndex - 1) },
                                onMoveRight = { viewModel.moveClip(state.selectedClipIndex, state.selectedClipIndex + 1) },
                                onToggleMute = { viewModel.toggleClipMuted(state.selectedClipIndex) },
                                onReplaceClip = { replaceClipLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                onDeleteClip = { viewModel.removeClipAt(state.selectedClipIndex) },
                                onSetSpeed = { viewModel.setClipSpeed(state.selectedClipIndex, it) },
                                onSetSpeedCurve = { viewModel.setClipSpeedCurve(state.selectedClipIndex, it) },
                                onSetTransition = { viewModel.setClipTransition(state.selectedClipIndex, it) }
                            )
                            EditorDockTool.CANVAS -> CanvasPanel(
                                config = state.canvasConfig,
                                onSetAspectRatio = viewModel::setAspectRatio,
                                onSetScaleMode = viewModel::setCanvasScaleMode,
                                onSetBlurIntensity = viewModel::setCanvasBlurIntensity,
                                onSetBackground = viewModel::setCanvasBackground
                            )
                            EditorDockTool.FILTERS -> FiltersPanel(
                                filters = state.filters,
                                selectedFilterId = state.selectedFilterId,
                                intensity = state.filterIntensity,
                                onSelectFilter = viewModel::selectFilter,
                                onIntensityChange = viewModel::setFilterIntensity
                            )
                            EditorDockTool.EFFECTS -> EffectsPanel(
                                effects = state.effects,
                                appliedCount = state.appliedEffects.size,
                                onApplyEffect = { viewModel.applyEffectAtPlayhead(it, playheadGlobalMs) },
                                onUndoEffect = viewModel::undoLastEffect,
                                onClearEffects = viewModel::clearEffects
                            )
                            EditorDockTool.ADJUST -> AdjustPanel(
                                adjustments = state.adjustments,
                                onUpdate = viewModel::updateAdjustments,
                                onReset = viewModel::resetAdjustments
                            )
                            EditorDockTool.TEXT -> TextAndCaptionsPanel(
                                textOverlays = state.textOverlays,
                                captions = state.captions,
                                selectedTextId = state.selectedTextId,
                                onAddText = { txt, st, col -> viewModel.addTextOverlay(txt, st, col, playheadGlobalMs) },
                                onSelectText = viewModel::selectTextOverlay,
                                onRemoveText = viewModel::removeTextOverlay,
                                onAddCaption = { txt -> viewModel.addCaption(txt, playheadGlobalMs) },
                                onRemoveCaption = viewModel::removeCaption,
                                onShowMessage = viewModel::showToast
                            )
                            EditorDockTool.STICKERS -> StickersAndPipPanel(
                                stickers = state.stickers,
                                pipOverlays = state.pipOverlays,
                                selectedPipId = state.selectedPipId,
                                onAddSticker = { g, l -> viewModel.addSticker(g, l, playheadGlobalMs) },
                                onRemoveSticker = viewModel::removeSticker,
                                onImportPip = { uri -> viewModel.importPipMedia(uri, playheadGlobalMs) },
                                onSelectPip = viewModel::selectPip,
                                onUpdatePip = viewModel::updatePip,
                                onRemovePip = viewModel::removePip
                            )
                            EditorDockTool.KEYFRAME -> KeyframesPanel(
                                clip = activeClip,
                                localTimeOffsetMs = localEffectiveMs,
                                onAddOrUpdateKeyframe = { s, x, y, r, o ->
                                    viewModel.addOrUpdateKeyframe(
                                        location?.clipIndex ?: state.selectedClipIndex,
                                        localEffectiveMs,
                                        s, x, y, r, o
                                    )
                                },
                                onRemoveKeyframe = { id ->
                                    viewModel.removeKeyframe(location?.clipIndex ?: state.selectedClipIndex, id)
                                }
                            )
                            EditorDockTool.AUDIO -> AudioProPanel(
                                selectedMusic = state.selectedMusic,
                                originalVolume = state.originalVolume,
                                musicVolume = state.musicVolume,
                                musicFadeIn = state.musicFadeIn,
                                musicFadeOut = state.musicFadeOut,
                                isRecordingVoiceover = state.isRecordingVoiceover,
                                voiceovers = state.voiceovers,
                                beatCount = state.beatMarkersMs.size,
                                onOpenMusicPicker = onOpenMusicPicker,
                                onRemoveMusic = viewModel::removeMusic,
                                onOriginalVolumeChange = viewModel::setOriginalVolume,
                                onMusicVolumeChange = viewModel::setMusicVolume,
                                onFadeInChange = viewModel::setMusicFadeIn,
                                onFadeOutChange = viewModel::setMusicFadeOut,
                                onStartVoiceover = { viewModel.startVoiceoverRecording(playheadGlobalMs) },
                                onStopVoiceover = viewModel::stopVoiceoverRecording,
                                onRemoveVoiceover = viewModel::removeVoiceover,
                                onPinBeat = { viewModel.toggleBeatMarker(playheadGlobalMs) },
                                onAutoBeats = viewModel::autoSuggestBeats,
                                onClearBeats = viewModel::clearBeatMarkers,
                                onShowMessage = viewModel::showToast
                            )
                        }
                    }

                    // Bottom CapCut-style Horizontally Scrollable Tool Dock
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Obsidian)
                            .border(0.5.dp, StudioHairline)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        EditorDockTool.entries.forEach { tool ->
                            val selected = activeTool == tool
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .width(60.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) StudioSurfaceBright else Color.Transparent)
                                    .clickable { activeTool = tool }
                                    .padding(vertical = 6.dp)
                                    .testTag("dock_tool_${tool.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = tool.icon,
                                    contentDescription = tool.label,
                                    tint = if (selected) tool.accent else TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = tool.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) tool.accent else TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = StudioDock,
            title = { Text("Rename Project", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    label = { Text("Project name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameProject(renameDraft)
                    showRenameDialog = false
                }) { Text("Save", color = CyanAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel", color = TextMuted) }
            }
        )
    }
}

@Composable
private fun PipOverlayChip(
    pip: PipOverlayItem,
    isSelected: Boolean,
    stageW: Float,
    stageH: Float,
    onSelect: () -> Unit,
    onDrag: (Float, Float) -> Unit
) {
    var thumb by remember(pip.path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pip.path, pip.isVideo) {
        thumb = FilmstripCache.getRepresentativeThumbnail(pip.path, isImage = !pip.isVideo)
    }
    val density = LocalDensity.current
    val sizePx = (stageW * pip.scale.coerceIn(0.18f, 0.72f)).coerceAtLeast(64f)
    val sizeDp = with(density) { sizePx.toDp() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    (pip.positionX * stageW - sizePx / 2f).roundToInt(),
                    (pip.positionY * stageH - sizePx / 2f).roundToInt()
                )
            }
            .size(sizeDp)
            .alpha(pip.opacity.coerceIn(0.2f, 1f))
            .clip(RoundedCornerShape(pip.cornerRadiusDp.dp))
            .background(StudioSurfaceBright)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) VioletFx else Color.White.copy(alpha = 0.5f), RoundedCornerShape(pip.cornerRadiusDp.dp))
            .pointerInput(pip.id) {
                detectDragGestures { change, drag ->
                    change.consume()
                    onDrag(drag.x, drag.y)
                }
            }
            .clickable(onClick = onSelect)
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb!!.asImageBitmap(),
                contentDescription = pip.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text("PIP", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
        }
    }
}
