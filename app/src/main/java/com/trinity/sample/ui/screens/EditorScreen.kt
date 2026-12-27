package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.LookPreview
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.components.Lane
import com.trinity.sample.ui.components.PictureTouchLayer
import com.trinity.sample.ui.components.PlayerSurface
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.components.Timeline
import com.trinity.sample.ui.components.TimelineActions
import com.trinity.sample.ui.components.TimelineState
import com.trinity.sample.ui.components.lanesOf
import com.trinity.sample.ui.components.timelineHeight
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.StudioHairline
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioStage
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel

/** Tools that open in place of the timeline. */
enum class EditorPanel(@StringRes val title: Int) {
    TEXT(R.string.tool_text),
    SOUND(R.string.tool_sound),
    SHAPE(R.string.tool_shape),
    MORE(R.string.tool_more),
    FILTERS(R.string.tool_filters),
    ADJUST(R.string.tool_adjust),
    EFFECTS(R.string.tool_effects),
    OVERLAYS(R.string.tool_overlays),
    SPEED(R.string.tool_speed),
    ANIMATE(R.string.tool_animate),
    LOOK(R.string.tool_look),
    VOLUME(R.string.tool_volume),
    CLIP_MORE(R.string.tool_more)
}

@Composable
fun EditorScreen(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onOpenMusicPicker: () -> Unit,
    onOpenExport: () -> Unit
) {
    var panel by rememberSaveable { mutableStateOf<EditorPanel?>(null) }
    val player = viewModel.player
    val position = player.positionMs.collectAsState()
    val isPlaying by player.isPlaying.collectAsState()
    val previewError by player.error.collectAsState()
    val videoOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
    val addClip = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importVideoUri(uri)
    }
    val replaceClip = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val clip = state.selection?.takeIf { it.kind == ItemKind.CLIP }
        if (uri != null && clip != null) viewModel.importVideoUri(uri, replaceId = clip.id)
    }
    val currentAddClip by rememberUpdatedState { addClip.launch(videoOnly) }
    val haptics = LocalHapticFeedback.current
    val timeline = remember(viewModel) {
        TimelineState(object : TimelineActions {
            override fun seekTo(ms: Long) = player.seekTo(ms)
            override fun select(item: ItemRef?) = viewModel.select(item)
            override fun startDrag() {
                player.pause()
                viewModel.startDrag()
            }
            override fun drag(change: (EditorSnapshot) -> EditorSnapshot) = viewModel.drag(change)
            override fun endDrag() = viewModel.endDrag()
            override fun add(lane: Lane) = when (lane) {
                Lane.VIDEO -> currentAddClip()
                Lane.TEXT -> panel = EditorPanel.TEXT
                Lane.SOUND -> panel = EditorPanel.SOUND
            }
            override fun onSnap() = haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        })
    }
    val actions = timeline.actions

    // A tool for a selected item closes when that item is no longer selected.
    LaunchedEffect(state.selection) {
        if (panel in listOf(EditorPanel.SPEED, EditorPanel.ANIMATE, EditorPanel.LOOK, EditorPanel.VOLUME, EditorPanel.CLIP_MORE)) panel = null
    }
    BackHandler {
        when {
            panel != null -> panel = null
            state.selection != null -> viewModel.select(null)
            else -> onBack()
        }
    }

    CompositionLocalProvider(LocalEndGesture provides viewModel::endGesture) {
        EditorLayout(
            state = state,
            position = position,
            isPlaying = isPlaying,
            panel = panel,
            onOpenPanel = { panel = it },
            onBack = onBack,
            onSave = {
                player.pause()
                viewModel.saveNow()
                onOpenExport()
            },
            onRename = viewModel::renameProject,
            onPlayPause = { if (isPlaying) player.pause() else player.play() },
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            onTool = { tool ->
                val selected = state.selection
                when (tool) {
                    Tool.ADD_CLIP -> addClip.launch(videoOnly)
                    Tool.SPLIT -> viewModel.split()
                    Tool.DUPLICATE -> selected?.let(viewModel::duplicate)
                    Tool.DELETE -> selected?.let(viewModel::delete)
                    Tool.FREEZE -> viewModel.insertFreezeFrame()
                    Tool.MUTE -> selected?.let { viewModel.toggleClipMuted(it.id) }
                    Tool.REPLACE -> replaceClip.launch(videoOnly)
                    Tool.EARLIER, Tool.LATER -> selected?.let { viewModel.moveClip(it.id, if (tool == Tool.EARLIER) -1 else 1) }
                    else -> panel = tool.panel
                }
            },
            preview = {
                PlayerSurface(player, Modifier.fillMaxSize())
                PictureTouchLayer(
                    state.project, state.selection, { position.value }, viewModel::select, viewModel::moveOnPicture, viewModel::endGesture
                )
                previewError?.let {
                    Text(
                        stringResource(R.string.preview_failed, it), color = Color.White, textAlign = TextAlign.Center,
                        modifier = Modifier.background(DangerRed).padding(8.dp)
                    )
                }
            },
            timeline = { modifier ->
                Timeline(state.project, state.selection, { position.value }, timeline, actions, viewModel::soundLevels, modifier)
            },
            panelContent = { EditorPanelContent(it, state, viewModel, position, onOpenMusicPicker) { tool -> panel = tool } }
        )
    }
}

/** What the buttons in the bottom bar and the "More" lists do. */
enum class Tool(@StringRes val label: Int, val icon: ImageVector, val panel: EditorPanel? = null) {
    ADD_CLIP(R.string.tool_add_clip, Icons.Rounded.Add),
    TEXT(R.string.tool_text, Icons.Outlined.Title, EditorPanel.TEXT),
    SOUND(R.string.tool_sound, Icons.Outlined.MusicNote, EditorPanel.SOUND),
    SHAPE(R.string.tool_shape, Icons.Outlined.AspectRatio, EditorPanel.SHAPE),
    MORE(R.string.tool_more, Icons.Rounded.MoreHoriz, EditorPanel.MORE),
    FILTERS(R.string.tool_filters, Icons.Outlined.Palette, EditorPanel.FILTERS),
    ADJUST(R.string.tool_adjust, Icons.Outlined.Tune, EditorPanel.ADJUST),
    EFFECTS(R.string.tool_effects, Icons.Rounded.AutoAwesome, EditorPanel.EFFECTS),
    OVERLAYS(R.string.tool_overlays, Icons.Outlined.EmojiEmotions, EditorPanel.OVERLAYS),
    SPLIT(R.string.tool_split, StudioIcons.Split),
    SPEED(R.string.tool_speed, Icons.Outlined.Speed, EditorPanel.SPEED),
    ANIMATE(R.string.tool_animate, StudioIcons.Animate, EditorPanel.ANIMATE),
    LOOK(R.string.tool_look, Icons.Outlined.PictureInPicture, EditorPanel.LOOK),
    VOLUME(R.string.tool_volume, Icons.AutoMirrored.Rounded.VolumeUp, EditorPanel.VOLUME),
    DUPLICATE(R.string.tool_duplicate, Icons.Outlined.ContentCopy),
    DELETE(R.string.tool_delete, Icons.Outlined.DeleteOutline),
    CLIP_MORE(R.string.tool_more, Icons.Rounded.MoreHoriz, EditorPanel.CLIP_MORE),
    MUTE(R.string.tool_mute, Icons.AutoMirrored.Rounded.VolumeOff),
    FREEZE(R.string.tool_freeze, Icons.Rounded.AcUnit),
    REPLACE(R.string.tool_replace, Icons.Outlined.SwapHoriz),
    EARLIER(R.string.tool_earlier, Icons.AutoMirrored.Rounded.ArrowBack),
    LATER(R.string.tool_later, Icons.AutoMirrored.Rounded.ArrowForward)
}

private fun toolsFor(selection: ItemRef?): List<Tool> = when (selection?.kind) {
    null -> listOf(Tool.ADD_CLIP, Tool.TEXT, Tool.SOUND, Tool.SHAPE, Tool.MORE)
    ItemKind.CLIP -> listOf(Tool.SPLIT, Tool.SPEED, Tool.ANIMATE, Tool.DELETE, Tool.CLIP_MORE)
    ItemKind.SOUND -> listOf(Tool.SPLIT, Tool.VOLUME, Tool.DUPLICATE, Tool.DELETE)
    ItemKind.VIDEO_OVERLAY -> listOf(Tool.SPLIT, Tool.LOOK, Tool.DUPLICATE, Tool.DELETE)
    else -> listOf(Tool.SPLIT, Tool.DUPLICATE, Tool.DELETE)
}

private fun moreTools(panel: EditorPanel): List<Tool> =
    if (panel == EditorPanel.MORE) listOf(Tool.OVERLAYS, Tool.FILTERS, Tool.ADJUST, Tool.EFFECTS)
    else listOf(Tool.DUPLICATE, Tool.MUTE, Tool.FREEZE, Tool.REPLACE, Tool.EARLIER, Tool.LATER)

/** The screen without the player, so that it can be drawn in tests. */
@Composable
fun EditorLayout(
    state: StudioUiState,
    position: State<Long>,
    isPlaying: Boolean,
    panel: EditorPanel?,
    onOpenPanel: (EditorPanel?) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onRename: (String) -> Unit,
    onPlayPause: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onTool: (Tool) -> Unit,
    preview: @Composable () -> Unit,
    timeline: @Composable (Modifier) -> Unit,
    panelContent: @Composable (EditorPanel) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(StudioBackground).safeDrawingPadding()) {
        val rows = remember(state.project) { lanesOf(state.project).sumOf { it.rows.size } }
        // The picture always keeps a good part of the screen; extra rows scroll.
        val lower = timelineHeight(rows).coerceIn(timelineHeight(3), maxOf(timelineHeight(3), maxHeight * 0.42f))
        Column(Modifier.fillMaxSize()) {
            TopBar(state.projectTitle, canSave = state.clips.isNotEmpty(), onBack, onSave, onRename)
            Box(Modifier.fillMaxWidth().weight(1f).background(StudioStage), contentAlignment = Alignment.Center) {
                if (state.clips.isEmpty()) {
                    EmptyProject { onTool(Tool.ADD_CLIP) }
                } else {
                    Box(Modifier.aspectRatio(ExportPlan.aspect(state.project), matchHeightConstraintsFirst = true)) { preview() }
                }
                if (state.isImporting) CircularProgressIndicator()
            }
            Transport(state, position, isPlaying, onPlayPause, onUndo, onRedo)
            AnimatedContent(
                targetState = panel,
                transitionSpec = {
                    val up = initialState == null
                    (slideInVertically(tween(220)) { if (up) it / 3 else 0 } + fadeIn(tween(180))) togetherWith fadeOut(tween(120))
                },
                label = "tools"
            ) { open ->
                if (open == null) {
                    Column {
                        timeline(Modifier.fillMaxWidth().height(lower))
                        ToolBar(toolsFor(state.selection), onTool)
                    }
                } else {
                    PanelSheet(open, state, Modifier.fillMaxWidth().height(lower + ToolBarHeight), onOpenPanel, onTool, panelContent)
                }
            }
        }
    }
}

private val ToolBarHeight = 72.dp

@Composable
private fun PanelSheet(
    panel: EditorPanel, state: StudioUiState, modifier: Modifier, onOpenPanel: (EditorPanel?) -> Unit, onTool: (Tool) -> Unit,
    content: @Composable (EditorPanel) -> Unit
) {
    Column(modifier.background(StudioBackground)) {
        HorizontalDivider(color = StudioHairline)
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(panel.title), style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { onOpenPanel(null) }.testTag("panel_done"),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(36.dp).background(TextPrimary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, stringResource(R.string.action_done), tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (panel == EditorPanel.MORE || panel == EditorPanel.CLIP_MORE) {
                MoreTools(moreTools(panel), state) { tool ->
                    if (tool.panel == null) onOpenPanel(null)
                    onTool(tool)
                }
            } else content(panel)
        }
    }
}

@Composable
private fun TopBar(title: String, canSave: Boolean, onBack: () -> Unit, onSave: () -> Unit, onRename: (String) -> Unit) {
    var renaming by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = TextPrimary)
        }
        Box(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = stringResource(R.string.rename_project)) { renaming = true }.padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
            onClick = onSave,
            enabled = canSave,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TextPrimary, contentColor = Color.White),
            modifier = Modifier.padding(4.dp).heightIn(min = 48.dp).testTag("editor_export_button")
        ) {
            Text(stringResource(R.string.save_video), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (renaming) {
        var name by remember { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.rename_project)) },
            text = {
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.project_name)) })
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(name)
                    renaming = false
                }) { Text(stringResource(R.string.action_done)) }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun EmptyProject(onAdd: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(24.dp)) {
        BrandMark(Modifier.size(64.dp), onDark = true)
        Text(stringResource(R.string.empty_project), style = MaterialTheme.typography.titleLarge, color = Color.White, textAlign = TextAlign.Center)
        BigButton(stringResource(R.string.tool_add_clip), onAdd, icon = Icons.Rounded.Add)
    }
}

@Composable
private fun Transport(
    state: StudioUiState, position: State<Long>, isPlaying: Boolean, onPlayPause: () -> Unit, onUndo: () -> Unit, onRedo: () -> Unit
) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f)) {
            HistoryButton(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), state.canUndo, onUndo, "undo_button")
            HistoryButton(Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.redo), state.canRedo, onRedo, "redo_button")
        }
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(if (state.clips.isEmpty()) StudioSurfaceBright else VideoBlue)
                .clickable(enabled = state.clips.isNotEmpty(), role = Role.Button, onClick = onPlayPause).testTag("play_button"),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(isPlaying, animationSpec = tween(150), label = "play") { playing -> Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                stringResource(if (isPlaying) R.string.pause else R.string.play), tint = Color.White, modifier = Modifier.size(28.dp)
            ) }
        }
        PlayTime(position, state.totalDurationMs, Modifier.weight(1f).padding(end = 8.dp))
    }
}

/** On its own, so that only these few letters change while the video plays. */
@Composable
private fun PlayTime(position: State<Long>, totalMs: Long, modifier: Modifier) {
    val now = MediaUtils.formatCompactDuration(position.value)
    Text(
        stringResource(R.string.time_of_total, now, MediaUtils.formatCompactDuration(totalMs)),
        // The time now stays before the total in right-to-left languages too.
        style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr),
        color = TextSecondary, textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Left else TextAlign.Right,
        maxLines = 1, modifier = modifier
    )
}

@Composable
private fun HistoryButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, tag: String) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag)) {
        Icon(icon, label, tint = if (enabled) TextPrimary else StudioOutline)
    }
}

@Composable
private fun ToolBar(tools: List<Tool>, onTool: (Tool) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(ToolBarHeight)) {
        // Large text gets room by scrolling sideways instead of being cut.
        val least = maxWidth / tools.size
        Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            tools.forEach { tool -> ToolButton(tool.icon, tool, stringResource(tool.label), Modifier.widthIn(min = least), onTool) }
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, tool: Tool, label: String, modifier: Modifier, onTool: (Tool) -> Unit) {
    val tint = if (tool == Tool.DELETE) DangerRed else TextPrimary
    Column(
        modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onTool(tool) }
            .padding(horizontal = 4.dp, vertical = 6.dp).testTag("tool_${tool.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 2, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MoreTools(tools: List<Tool>, state: StudioUiState, onTool: (Tool) -> Unit) {
    val index = state.clips.indexOfFirst { it.id == state.selection?.id }
    val usable = tools.filter { (it != Tool.EARLIER || index > 0) && (it != Tool.LATER || index in 0 until state.clips.lastIndex) }
    usable.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { tool ->
                val isMuted = tool == Tool.MUTE && state.clips.getOrNull(index)?.isMuted == true
                ToolButton(
                    if (isMuted) Icons.AutoMirrored.Rounded.VolumeUp else tool.icon, tool,
                    stringResource(if (isMuted) R.string.tool_unmute else tool.label),
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(StudioSurfaceHigh).heightIn(min = 76.dp), onTool
                )
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun EditorPanelContent(
    panel: EditorPanel, state: StudioUiState, viewModel: StudioViewModel, position: State<Long>,
    onOpenMusicPicker: () -> Unit, onOpenPanel: (EditorPanel?) -> Unit
) {
    val project = state.project
    val selected = state.selection
    val clip: MediaClip? = project.clips.find { it.id == selected?.id }
    // The filters and effects are shown on the clip that is on screen when the panel opens.
    val assets = LocalContext.current.assets
    var frame by remember { mutableStateOf<Bitmap?>(null) }
    if (panel == EditorPanel.FILTERS || panel == EditorPanel.EFFECTS) {
        LaunchedEffect(Unit) {
            val shown = TimelineEditor.clipAt(project, position.value) ?: return@LaunchedEffect
            frame = FilmstripCache.getRepresentativeThumbnail(
                if (shown.isFreezeFrame) shown.freezeImagePath else shown.path, isImage = shown.isFreezeFrame
            )
        }
    }
    when (panel) {
        EditorPanel.TEXT -> TextAndCaptionsPanel(
            onAddText = { text, style, color ->
                viewModel.addTextOverlay(text, style, color)
                onOpenPanel(null)
            },
            onAddCaption = viewModel::addCaption,
            onShowMessage = viewModel::showToast
        )
        EditorPanel.SOUND -> SoundPanel(
            originalVolume = project.originalVolume,
            musicVolume = project.musicVolume,
            isRecordingVoice = state.isRecordingVoiceover,
            hasMusic = state.selectedMusic != null,
            hasBeats = project.beatMarkersMs.isNotEmpty(),
            onOpenMusicPicker = onOpenMusicPicker,
            onStartVoice = viewModel::startVoiceoverRecording,
            onStopVoice = viewModel::stopVoiceoverRecording,
            onOriginalVolumeChange = viewModel::setOriginalVolume,
            onMusicVolumeChange = viewModel::setMusicVolume,
            onMarkBeat = viewModel::toggleBeatMarker,
            onFindBeats = viewModel::findBeats,
            onClearBeats = viewModel::clearBeatMarkers,
            onShowMessage = viewModel::showToast
        )
        EditorPanel.SHAPE -> CanvasPanel(
            config = state.canvasConfig,
            onSetAspectRatio = viewModel::setAspectRatio,
            onSetScaleMode = viewModel::setCanvasScaleMode,
            onSetBlurIntensity = viewModel::setCanvasBlurIntensity,
            onSetBackground = viewModel::setCanvasBackground
        )
        EditorPanel.FILTERS -> FiltersPanel(
            state.filters, state.selectedFilterId, state.filterIntensity, frame,
            { picture, filter -> LookPreview.render(assets, picture, filter) }, viewModel::selectFilter, viewModel::setFilterIntensity
        )
        EditorPanel.ADJUST -> AdjustPanel(state.adjustments, viewModel::updateAdjustments, viewModel::resetAdjustments)
        EditorPanel.EFFECTS -> EffectsPanel(state.effects, state.appliedEffects.size, frame, viewModel::applyEffect, viewModel::clearEffects)
        EditorPanel.OVERLAYS -> StickersAndPipPanel(viewModel::addSticker, viewModel::importPipMedia)
        EditorPanel.SPEED -> if (clip != null) {
            SpeedPanel(clip, { viewModel.setClipSpeed(clip.id, it) }, { viewModel.setClipSpeedCurve(clip.id, it) })
        }
        EditorPanel.ANIMATE -> if (clip != null && selected != null) {
            val start = TimelineEditor.span(project, selected)?.startMs ?: 0L
            val at = (position.value - start).coerceIn(0L, clip.effectiveDurationMs)
            KeyframesPanel(
                clip, at,
                { scale, x, y, turn, opacity -> viewModel.addOrUpdateKeyframe(clip.id, at, scale, x, y, turn, opacity) },
                { viewModel.removeKeyframe(clip.id, it) }
            )
        }
        EditorPanel.LOOK -> project.pipOverlays.find { it.id == selected?.id }?.let { item ->
            OverlayLookPanel(item) { change -> viewModel.updatePip(item.id, change) }
        }
        EditorPanel.VOLUME -> project.sounds.find { it.id == selected?.id }?.let { sound ->
            VolumePanel(sound) { change -> viewModel.updateSound(sound.id, change) }
        }
        EditorPanel.MORE, EditorPanel.CLIP_MORE -> Unit
    }
}
