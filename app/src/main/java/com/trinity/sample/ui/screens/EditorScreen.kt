package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.LookPreview
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.Lane
import com.trinity.sample.ui.components.PictureTouchLayer
import com.trinity.sample.ui.components.PlayerSurface
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.Timeline
import com.trinity.sample.ui.components.TimelineActions
import com.trinity.sample.ui.components.TimelineState
import com.trinity.sample.ui.components.ToolTile
import com.trinity.sample.ui.components.lanesOf
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.components.timelineHeight
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [tabs] stand in place of the title, which leaves more room for the tool itself. */
enum class EditorPanel(@StringRes val title: Int, val needsItem: Boolean = false, val tabs: List<Int> = emptyList()) {
    TEXT(R.string.tool_text, tabs = listOf(R.string.text_title, R.string.text_caption)),
    SOUND(R.string.tool_sound),
    LOOK(R.string.tool_look, tabs = listOf(R.string.tool_filters, R.string.tool_adjust, R.string.tool_effects)),
    MORE(R.string.tool_more),
    SHAPE(R.string.tool_shape),
    STICKERS(R.string.tool_stickers),
    SPEED(R.string.tool_speed, needsItem = true),
    ANIMATE(R.string.tool_animate, needsItem = true),
    OVERLAY(R.string.tool_change, needsItem = true),
    VOLUME(R.string.tool_volume, needsItem = true),
    TRANSITION(R.string.tool_transition)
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
    /** The clip before the place that the transition panel is about. */
    var joinId by rememberSaveable { mutableStateOf<String?>(null) }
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
            override fun openJoin(clipId: String) {
                joinId = clipId
                viewModel.select(null)
                viewModel.playTransition(clipId)
                panel = EditorPanel.TRANSITION
            }
            override fun onSnap() = haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        })
    }
    val actions = timeline.actions

    // A tool for one item closes when another item, or nothing, is selected.
    var panelItem by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.selection) {
        if (panel?.needsItem == true && state.selection?.id != panelItem) panel = null
    }
    val clipNow by remember(state.project) { derivedStateOf { TimelineEditor.clipAt(state.project, position.value) } }
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(clipNow?.id) {
        val clip = clipNow ?: return@LaunchedEffect
        picture = FilmstripCache.poster(if (clip.isFreezeFrame) clip.freezeImagePath else clip.path, clip.isFreezeFrame) ?: picture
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
            picture = picture,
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
                // A tool for a clip works on the clip that is on screen, so nothing has to be selected first.
                val selected = state.selection ?: clipNow?.takeIf { tool.isForClip }?.let { ItemRef(ItemKind.CLIP, it.id) }
                if (selected != state.selection && tool != Tool.SPLIT) viewModel.select(selected)
                when (tool) {
                    Tool.ADD_CLIP -> addClip.launch(videoOnly)
                    Tool.SPLIT -> viewModel.split()
                    Tool.DUPLICATE -> selected?.let(viewModel::duplicate)
                    Tool.DELETE -> selected?.let(viewModel::delete)
                    Tool.FREEZE -> viewModel.insertFreezeFrame()
                    Tool.MUTE -> selected?.let { viewModel.toggleClipMuted(it.id) }
                    Tool.REPLACE -> replaceClip.launch(videoOnly)
                    Tool.TRANSITION -> Joins.nearest(state.project, position.value)?.let { actions.openJoin(it.clipId) }
                    Tool.EARLIER, Tool.LATER -> selected?.let { viewModel.moveClip(it.id, if (tool == Tool.EARLIER) -1 else 1) }
                    else -> {
                        panelItem = selected?.id
                        panel = tool.panel
                    }
                }
            },
            preview = {
                PlayerSurface(player, Modifier.fillMaxSize())
                PictureTouchLayer(
                    state.project, state.selection, { position.value }, viewModel::select,
                    onTapPicture = {
                        if (state.selection != null) viewModel.select(null) else if (isPlaying) player.pause() else player.play()
                    },
                    onSwipe = if (panel != EditorPanel.LOOK) null else { step ->
                        val at = state.filters.indexOfFirst { it.id == state.selectedFilterId }
                        state.filters.getOrNull(at + step)?.let { viewModel.selectFilter(it.id) }
                    },
                    viewModel::moveOnPicture, viewModel::transformOnPicture, viewModel::endGesture
                )
                if (panel == EditorPanel.LOOK) FilterName(state.selectedFilter)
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
            panelContent = { open, tab -> EditorPanelContent(open, tab, joinId, state, viewModel, position, picture, onOpenMusicPicker) { tool -> panel = tool } }
        )
    }
}

/** The name of a filter, large on the picture for a moment after a swipe or a tap. */
@Composable
private fun FilterName(filter: FilterPreset?) {
    var isShown by remember { mutableStateOf(false) }
    val first = remember { filter?.id }
    LaunchedEffect(filter?.id) {
        if (filter?.id == first && !isShown) return@LaunchedEffect
        isShown = true
        delay(900L)
        isShown = false
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(isShown, enter = fadeIn(), exit = fadeOut()) {
            Text(
                filterLabel(filter), color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.headlineMedium.copy(shadow = Shadow(Color.Black, Offset(0f, 2f), 16f))
            )
        }
    }
}

/** What the tools under the timeline and in "More" do. */
enum class Tool(
    @StringRes val label: Int, val icon: ImageVector, val fill: Brush, val panel: EditorPanel? = null, val isForClip: Boolean = false
) {
    ADD_CLIP(R.string.tool_add_clip, Icons.Rounded.Add, Fill.Sky),
    SPLIT(R.string.tool_split, StudioIcons.Split, Fill.Sky, isForClip = true),
    SPEED(R.string.tool_speed, Icons.Rounded.Speed, Fill.Sea, EditorPanel.SPEED, isForClip = true),
    LOOK(R.string.tool_look, StudioIcons.Look, Fill.Violet, EditorPanel.LOOK),
    TEXT(R.string.tool_text, Icons.Rounded.Title, Fill.Rose, EditorPanel.TEXT),
    SOUND(R.string.tool_sound, Icons.Rounded.MusicNote, Fill.Amber, EditorPanel.SOUND),
    MORE(R.string.tool_more, Icons.Rounded.MoreHoriz, Fill.Slate, EditorPanel.MORE),
    ANIMATE(R.string.tool_animate, StudioIcons.Animate, Fill.Violet, EditorPanel.ANIMATE, isForClip = true),
    OVERLAY(R.string.tool_change, Icons.Rounded.Tune, Fill.Violet, EditorPanel.OVERLAY),
    VOLUME(R.string.tool_volume, Icons.AutoMirrored.Rounded.VolumeUp, Fill.Amber, EditorPanel.VOLUME),
    DUPLICATE(R.string.tool_duplicate, Icons.Rounded.ContentCopy, Fill.Sea, isForClip = true),
    DELETE(R.string.tool_delete, Icons.Rounded.DeleteOutline, Fill.Coral, isForClip = true),
    STICKERS(R.string.tool_stickers, Icons.Rounded.EmojiEmotions, Fill.Rose, EditorPanel.STICKERS),
    TRANSITION(R.string.tool_transitions, StudioIcons.Transition, Fill.Violet),
    SHAPE(R.string.tool_shape, Icons.Rounded.AspectRatio, Fill.Sky, EditorPanel.SHAPE),
    MUTE(R.string.tool_mute, Icons.AutoMirrored.Rounded.VolumeOff, Fill.Amber, isForClip = true),
    FREEZE(R.string.tool_freeze, Icons.Rounded.AcUnit, Fill.Sky, isForClip = true),
    REPLACE(R.string.tool_replace, Icons.Rounded.SwapHoriz, Fill.Sea, isForClip = true),
    EARLIER(R.string.tool_earlier, Icons.AutoMirrored.Rounded.ArrowBack, Fill.Slate, isForClip = true),
    LATER(R.string.tool_later, Icons.AutoMirrored.Rounded.ArrowForward, Fill.Slate, isForClip = true)
}

private fun toolsFor(selection: ItemRef?): List<Tool> = when (selection?.kind) {
    null -> listOf(Tool.SPLIT, Tool.SPEED, Tool.LOOK, Tool.TEXT, Tool.SOUND, Tool.MORE)
    ItemKind.CLIP -> listOf(Tool.SPLIT, Tool.SPEED, Tool.ANIMATE, Tool.DELETE, Tool.MORE)
    ItemKind.SOUND -> listOf(Tool.SPLIT, Tool.VOLUME, Tool.DUPLICATE, Tool.DELETE)
    ItemKind.VIDEO_OVERLAY -> listOf(Tool.SPLIT, Tool.OVERLAY, Tool.DUPLICATE, Tool.DELETE)
    else -> listOf(Tool.SPLIT, Tool.DUPLICATE, Tool.DELETE)
}

/** The screen without the player, so that it can be drawn in tests. */
@Composable
fun EditorLayout(
    state: StudioUiState,
    position: State<Long>,
    isPlaying: Boolean,
    picture: Bitmap?,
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
    panelContent: @Composable (EditorPanel, Int) -> Unit
) {
    GlowBackdrop(picture, fadeFrom = 0.5f)
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val lanes = remember(state.project) { lanesOf(state.project) }
        val least = remember { timelineHeight(lanesOf(EditorSnapshot())) }
        // The picture always keeps a good part of the screen; extra rows scroll.
        val lower = timelineHeight(lanes).coerceIn(least, maxOf(least, maxHeight * 0.42f))
        Column(Modifier.fillMaxSize()) {
            TopBar(state.projectTitle, canSave = state.clips.isNotEmpty(), onBack, onSave, onRename)
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                if (state.clips.isEmpty()) {
                    EmptyProject { onTool(Tool.ADD_CLIP) }
                } else {
                    val shape = RoundedCornerShape(20.dp)
                    Box(
                        Modifier.aspectRatio(ExportPlan.aspect(state.project), matchHeightConstraintsFirst = true)
                            .shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                            .background(Color.Black, shape).clip(shape).border(1.dp, GlassEdge, shape)
                    ) { preview() }
                }
                if (state.isImporting) CircularProgressIndicator(color = SoundAmber)
            }
            Transport(state, position, isPlaying, onPlayPause, onUndo, onRedo)
            AnimatedContent(
                targetState = panel,
                transitionSpec = {
                    val up = initialState == null
                    (slideInVertically(spring(stiffness = 420f)) { if (up) it / 2 else 0 } + fadeIn(tween(180))) togetherWith fadeOut(tween(120))
                },
                label = "tools"
            ) { open ->
                if (open == null) {
                    Column {
                        timeline(Modifier.fillMaxWidth().height(lower))
                        ToolBar(toolsFor(state.selection), onTool)
                    }
                } else {
                    PanelSheet(open, state, position, Modifier.fillMaxWidth().height(lower + ToolBarHeight), onOpenPanel, onTool, panelContent)
                }
            }
        }
    }
}

private val ToolBarHeight = 92.dp

@Composable
private fun PanelSheet(
    panel: EditorPanel, state: StudioUiState, position: State<Long>, modifier: Modifier, onOpenPanel: (EditorPanel?) -> Unit, onTool: (Tool) -> Unit,
    content: @Composable (EditorPanel, Int) -> Unit
) {
    var tab by rememberSaveable(panel) { mutableIntStateOf(0) }
    Column(
        modifier.padding(horizontal = 8.dp).background(StudioDock.copy(alpha = 0.94f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .border(1.dp, Brush.verticalGradient(listOf(GlassEdge, Color.Transparent)), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
    ) {
        Row(Modifier.fillMaxWidth().padding(start = if (panel.tabs.isEmpty()) 20.dp else 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (panel.tabs.isEmpty()) {
                Text(stringResource(panel.title), style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.weight(1f))
            } else Tabs(panel.tabs.map { stringResource(it) }, tab, { tab = it }, Modifier.weight(1f).padding(end = 8.dp))
            Box(Modifier.size(48.dp).press { onOpenPanel(null) }.testTag("panel_done"), contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, stringResource(R.string.action_done), tint = Ink, modifier = Modifier.size(24.dp))
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (panel == EditorPanel.MORE) {
                MoreTools(state, position) { tool ->
                    if (tool.panel == null) onOpenPanel(null)
                    onTool(tool)
                }
            } else content(panel, tab)
        }
    }
}

@Composable
private fun TopBar(title: String, canSave: Boolean, onBack: () -> Unit, onSave: () -> Unit, onRename: (String) -> Unit) {
    var renaming by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), onBack, Modifier.testTag("editor_back_button"))
        Box(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = stringResource(R.string.rename_project)) { renaming = true }.padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BigButton(stringResource(R.string.save), onSave, Modifier.testTag("editor_export_button"), enabled = canSave, height = 48.dp)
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
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(16.dp)) {
        BrandMark(Modifier.size(72.dp))
        Text(stringResource(R.string.empty_project), style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
        BigButton(stringResource(R.string.tool_add_clip), onAdd, icon = Icons.Rounded.Add)
    }
}

@Composable
private fun Transport(
    state: StudioUiState, position: State<Long>, isPlaying: Boolean, onPlayPause: () -> Unit, onUndo: () -> Unit, onRedo: () -> Unit
) {
    Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f)) {
            HistoryButton(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), state.canUndo, onUndo, "undo_button")
            HistoryButton(Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.redo), state.canRedo, onRedo, "redo_button")
        }
        val canPlay = state.clips.isNotEmpty()
        Box(
            Modifier.size(56.dp).press(canPlay, onPlayPause).shadow(if (canPlay) 10.dp else 0.dp, CircleShape)
                .background(if (canPlay) Color.White else Glass, CircleShape).testTag("play_button"),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(isPlaying, animationSpec = tween(150), label = "play") { playing -> Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (isPlaying) R.string.pause else R.string.play),
                tint = if (canPlay) Ink else TextMuted, modifier = Modifier.size(34.dp)
            ) }
        }
        PlayTime(position, state.totalDurationMs, Modifier.weight(1f).padding(end = 4.dp))
    }
}

/** On its own, so that only these few letters change while the video plays. */
@Composable
private fun PlayTime(position: State<Long>, totalMs: Long, modifier: Modifier) {
    val now = MediaUtils.formatCompactDuration(position.value)
    val words = stringResource(R.string.time_of_total, now, MediaUtils.formatCompactDuration(totalMs))
    Text(
        buildAnnotatedString {
            append(words)
            addStyle(SpanStyle(color = TextPrimary, fontWeight = FontWeight.SemiBold), 0, now.length.coerceAtMost(words.length))
        },
        // The time now stays before the total in right-to-left languages too.
        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
        color = TextSecondary, textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Left else TextAlign.Right,
        maxLines = 1, modifier = modifier
    )
}

@Composable
private fun HistoryButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, tag: String) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag)) {
        Icon(icon, label, tint = if (enabled) TextPrimary else Color.White.copy(alpha = 0.3f), modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun ToolBar(tools: List<Tool>, onTool: (Tool) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(ToolBarHeight)) {
        // Large text gets room by scrolling sideways instead of being cut.
        val least = (maxWidth - 16.dp) / tools.size
        Row(
            Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tools.forEach { tool ->
                ToolTile(tool.icon, stringResource(tool.label), tool.fill, { onTool(tool) }, Modifier.widthIn(min = least).testTag("tool_${tool.name.lowercase()}"))
            }
        }
    }
}

/** Everything that does not fit under the timeline, in two groups: for the clip on screen, and for the whole video. */
@Composable
private fun MoreTools(state: StudioUiState, position: State<Long>, onTool: (Tool) -> Unit) {
    val clip = state.selection?.takeIf { it.kind == ItemKind.CLIP }?.id ?: TimelineEditor.clipAt(state.project, position.value)?.id
    val index = state.clips.indexOfFirst { it.id == clip }
    val forClip = listOf(Tool.ANIMATE, Tool.MUTE, Tool.FREEZE, Tool.REPLACE, Tool.DUPLICATE, Tool.DELETE, Tool.EARLIER, Tool.LATER)
        .filter { (it != Tool.EARLIER || index > 0) && (it != Tool.LATER || index in 0 until state.clips.lastIndex) }
    ToolGroup(R.string.more_for_video, listOf(Tool.STICKERS, Tool.TRANSITION, Tool.SHAPE, Tool.ADD_CLIP).filter { it != Tool.TRANSITION || state.clips.size > 1 }, false, onTool)
    if (state.clips.isNotEmpty()) ToolGroup(R.string.more_for_clip, forClip, state.clips.getOrNull(index)?.isMuted == true, onTool)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolGroup(@StringRes title: Int, tools: List<Tool>, isMuted: Boolean, onTool: (Tool) -> Unit) {
    Text(
        stringResource(title), style = MaterialTheme.typography.labelLarge, color = TextSecondary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp)
    )
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp), maxItemsInEachRow = 4) {
        tools.forEach { tool ->
            val unmutes = tool == Tool.MUTE && isMuted
            ToolTile(
                if (unmutes) Icons.AutoMirrored.Rounded.VolumeUp else tool.icon, stringResource(if (unmutes) R.string.tool_unmute else tool.label),
                tool.fill, { onTool(tool) }, Modifier.weight(1f).testTag("more_${tool.name.lowercase()}")
            )
        }
        repeat((4 - tools.size % 4) % 4) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun EditorPanelContent(
    panel: EditorPanel, tab: Int, joinId: String?, state: StudioUiState, viewModel: StudioViewModel, position: State<Long>, frame: Bitmap?,
    onOpenMusicPicker: () -> Unit, onOpenPanel: (EditorPanel?) -> Unit
) {
    val project = state.project
    val selected = state.selection
    val clip: MediaClip? = project.clips.find { it.id == selected?.id }
    // Choices are shown on the clip that is on screen.
    val assets = LocalContext.current.assets
    when (panel) {
        EditorPanel.TEXT -> TextAndCaptionsPanel(
            onAddText = { text, style, color ->
                viewModel.addTextOverlay(text, style, color)
                onOpenPanel(null)
            },
            isCaption = tab == 1,
            frame = frame,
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
            frame = frame,
            onSetAspectRatio = viewModel::setAspectRatio,
            onSetScaleMode = viewModel::setCanvasScaleMode,
            onSetBlurIntensity = viewModel::setCanvasBlurIntensity,
            onSetBackground = viewModel::setCanvasBackground
        )
        EditorPanel.LOOK -> when (tab) {
            0 -> FiltersPanel(
                state.filters, state.selectedFilterId, state.filterIntensity, frame,
                { picture, filter -> LookPreview.render(assets, picture, filter) }, viewModel::selectFilter, viewModel::setFilterIntensity
            )
            1 -> AdjustPanel(state.adjustments, viewModel::updateAdjustments, viewModel::resetAdjustments)
            else -> EffectsPanel(state.effects, state.appliedEffects.size, frame, viewModel::applyEffect, viewModel::clearEffects)
        }
        EditorPanel.STICKERS -> StickersAndPipPanel(viewModel::addSticker, viewModel::importPipMedia)
        EditorPanel.SPEED -> if (clip != null) {
            SpeedPanel(clip, frame, { viewModel.setClipSpeed(clip.id, it) }, { viewModel.setClipSpeedCurve(clip.id, it) })
        }
        EditorPanel.ANIMATE -> if (clip != null && selected != null) {
            val start = TimelineEditor.span(project, selected)?.startMs ?: 0L
            val at = (position.value - start).coerceIn(0L, clip.effectiveDurationMs)
            KeyframesPanel(
                clip, at,
                { pin -> viewModel.addOrUpdateKeyframe(clip.id, at, pin.scale, pin.offsetX, pin.offsetY, pin.rotationDeg, pin.opacity) },
                { viewModel.player.seekTo(start + it) },
                { viewModel.removeKeyframe(clip.id, it) }
            )
        }
        EditorPanel.OVERLAY -> project.pipOverlays.find { it.id == selected?.id }?.let { item ->
            OverlayLookPanel(item) { change -> viewModel.updatePip(item.id, change) }
        }
        EditorPanel.VOLUME -> project.sounds.find { it.id == selected?.id }?.let { sound ->
            VolumePanel(sound) { change -> viewModel.updateSound(sound.id, change) }
        }
        EditorPanel.TRANSITION -> {
            val join = remember(project.clips, joinId) { Joins.of(project.clips).find { it.clipId == joinId } }
            // Undo can take away one of the two clips.
            LaunchedEffect(join == null) { if (join == null) onOpenPanel(null) }
            if (join != null) CompositionLocalProvider(LocalEndGesture provides {
                viewModel.endGesture()
                viewModel.playTransition(join.clipId)
            }) {
                TransitionPanel(
                    join, rememberPoster(project.clips.find { it.id == join.clipId }), rememberPoster(project.clips.find { it.id == join.nextId }),
                    onChoose = { viewModel.setTransition(join.clipId, it) },
                    onLength = { viewModel.setTransitionLength(join.clipId, it) },
                    onEverywhere = if (project.clips.size > 2) ({ viewModel.useTransitionEverywhere(join.clipId) }) else null
                )
            }
        }
        EditorPanel.MORE -> Unit
    }
}
