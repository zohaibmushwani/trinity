package com.trinity.sample.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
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
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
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
import androidx.core.content.ContextCompat
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.domain.engine.Motions
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.ShapePainter
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.components.CaptionTouch
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.Lane
import com.trinity.sample.ui.components.PictureTouchLayer
import com.trinity.sample.ui.components.PlayerSurface
import com.trinity.sample.ui.components.SafeAreaGuides
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.components.Timeline
import com.trinity.sample.ui.components.TimelineActions
import com.trinity.sample.ui.components.TimelineState
import com.trinity.sample.ui.components.ToolTile
import com.trinity.sample.ui.components.fadingEdges
import com.trinity.sample.ui.components.lanesOf
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.components.spotlight
import com.trinity.sample.ui.components.timelineHeight
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.cancelReverse
import com.trinity.sample.ui.viewmodel.changeSticker
import com.trinity.sample.ui.viewmodel.importMedia
import com.trinity.sample.ui.viewmodel.moveCaptions
import com.trinity.sample.ui.viewmodel.placeOnPicture
import com.trinity.sample.ui.viewmodel.replaceClip
import com.trinity.sample.ui.viewmodel.resetPlace
import com.trinity.sample.ui.viewmodel.selectFilter
import com.trinity.sample.ui.viewmodel.setBackgroundColours
import com.trinity.sample.ui.viewmodel.setBackgroundPhoto
import com.trinity.sample.ui.viewmodel.setFraming
import com.trinity.sample.ui.viewmodel.setKeepPitch
import com.trinity.sample.ui.viewmodel.setMoment
import com.trinity.sample.ui.viewmodel.shownFilter
import com.trinity.sample.ui.viewmodel.startTitle
import com.trinity.sample.ui.viewmodel.takeSoundOut
import com.trinity.sample.ui.viewmodel.toggleReverse
import com.trinity.sample.ui.viewmodel.toggleSoundMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class EditorPanel(@StringRes val title: Int, val needsItem: Boolean = false) {
    TEXT(R.string.tool_add_text, needsItem = true),
    CAPTION(R.string.text_caption),
    SOUND(R.string.tool_sound),
    FILTERS(R.string.tool_filters),
    EFFECTS(R.string.tool_effects),
    ADJUST(R.string.tool_adjust),
    SHAPE(R.string.tool_shape),
    STICKERS(R.string.tool_stickers),
    STICKER_COLOUR(R.string.tool_sticker_colour, needsItem = true),
    SPEED(R.string.tool_speed, needsItem = true),
    CURVE(R.string.tool_curve, needsItem = true),
    ANIMATE(R.string.tool_animate, needsItem = true),
    MOTION(R.string.tool_motion, needsItem = true),
    OVERLAY(R.string.tool_change, needsItem = true),
    VOLUME(R.string.tool_volume, needsItem = true),
    TRANSITION(R.string.tool_transition),
    SOUND_EFFECTS(R.string.panel_sound_effects),
    VOICE(R.string.panel_voice),
    ADD(R.string.add_title)
}

/** The bottom row, and the rows that open in its place. */
enum class ToolMenu { MAIN, CLIP, SPEED, TEXT, ITEM }

/** [chosen] is the row the user opened; what is selected decides whether it can still show. */
private fun menuFor(chosen: ToolMenu, selection: ItemRef?): ToolMenu = when (selection?.kind) {
    ItemKind.CLIP -> if (chosen == ToolMenu.SPEED) ToolMenu.SPEED else ToolMenu.CLIP
    null -> if (chosen == ToolMenu.TEXT) ToolMenu.TEXT else ToolMenu.MAIN
    else -> ToolMenu.ITEM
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
    var isFull by rememberSaveable { mutableStateOf(false) }
    var chosenMenu by rememberSaveable { mutableStateOf(ToolMenu.MAIN) }
    /** The clip or overlay on the crop screen. */
    var cropping by rememberSaveable { mutableStateOf<String?>(null) }
    val player = viewModel.player
    val position = player.positionMs.collectAsState()
    val isPlaying by player.isPlaying.collectAsState()
    val previewError by player.error.collectAsState()
    val anyMedia = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo, isOrderedSelection = true)
    val addClip = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICKED)) { viewModel.importMedia(it) }
    val addOverlay = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(viewModel::importPipMedia) }
    /** The clip that a new one is picked for. Kept, because the picker can outlive the app. */
    var replacing by rememberSaveable { mutableStateOf<String?>(null) }
    val replaceClip = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = replacing
        if (uri != null && id != null) viewModel.replaceClip(id, uri)
        replacing = null
    }
    var panelItem by rememberSaveable { mutableStateOf<String?>(null) }
    val editTitle = { id: String ->
        panelItem = id
        panel = EditorPanel.TEXT
    }
    val currentAddClip by rememberUpdatedState { addClip.launch(anyMedia) }
    val view = LocalView.current
    var tappedAgain by remember { mutableStateOf<String?>(null) }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) panel = EditorPanel.VOICE else viewModel.say(R.string.message_microphone_unavailable)
    }
    val recordVoice = {
        val isGranted = ContextCompat.checkSelfPermission(view.context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (isGranted) panel = EditorPanel.VOICE else microphone.launch(Manifest.permission.RECORD_AUDIO)
    }
    val timeline = remember(viewModel) {
        TimelineState(object : TimelineActions {
            override fun seekTo(ms: Long) = player.seekTo(ms)
            override fun select(item: ItemRef?) {
                // A tap on a sound that is already selected opens its tool. Holding it, to move it, also comes here first.
                if (item?.kind == ItemKind.SOUND && item == viewModel.uiState.value.selection) tappedAgain = item.id
                viewModel.select(item)
            }
            override fun startDrag() {
                player.pause()
                viewModel.startDrag()
            }
            override fun drag(change: (EditorSnapshot) -> EditorSnapshot) = viewModel.drag(change)
            override fun endDrag() = viewModel.endDrag()
            override fun add(lane: Lane) {
                val tool = when (lane) {
                    Lane.VIDEO -> Tool.ADD_CLIP
                    Lane.TEXT -> Tool.ADD_TEXT
                    Lane.SOUND -> Tool.SOUND
                }
                val reason = whyNot(tool, viewModel.uiState.value, player.positionMs.value)
                if (reason != null) viewModel.say(reason) else when (lane) {
                    Lane.VIDEO -> currentAddClip()
                    Lane.TEXT -> editTitle(viewModel.startTitle())
                    Lane.SOUND -> panel = EditorPanel.SOUND
                }
            }
            override fun openJoin(clipId: String) {
                joinId = clipId
                viewModel.select(null)
                viewModel.playTransition(clipId)
                panel = EditorPanel.TRANSITION
            }
            override fun openAdd() {
                panel = EditorPanel.ADD
            }
            override fun muteClips(muted: Boolean) = viewModel.muteClips(muted)
            // A firm click: sticking has to be felt while the finger covers it.
            override fun onSnap() {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            }
        })
    }
    val actions = timeline.actions

    // A tool for one item closes when another item, or nothing, is selected.
    LaunchedEffect(tappedAgain) {
        val sound = tappedAgain ?: return@LaunchedEffect
        tappedAgain = null
        if (!timeline.isDragging) {
            panelItem = sound
            panel = EditorPanel.VOLUME
        }
    }
    LaunchedEffect(state.selection) {
        if (panel?.needsItem == true && state.selection?.id != panelItem) panel = null
    }
    // The crop screen belongs to what was selected, and does not come back by itself later.
    LaunchedEffect(state.selection, cropping) { if (state.selection?.id != cropping) cropping = null }
    val clipNow by remember(state.project) { derivedStateOf { TimelineEditor.clipAt(state.project, position.value) } }
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(clipNow?.id) {
        val clip = clipNow ?: return@LaunchedEffect
        picture = FilmstripCache.poster(if (clip.isFreezeFrame) clip.freezeImagePath else clip.path, clip.isFreezeFrame) ?: picture
    }
    val closeMenu = {
        if (menuFor(chosenMenu, state.selection) == ToolMenu.SPEED) chosenMenu = ToolMenu.CLIP
        else {
            chosenMenu = ToolMenu.MAIN
            viewModel.select(null)
        }
    }
    // A photo has no speed, so its tools do not open when the user goes there from a video.
    LaunchedEffect(state.selection) {
        if (chosenMenu == ToolMenu.SPEED && state.clips.find { it.id == state.selection?.id }?.isFreezeFrame == true) chosenMenu = ToolMenu.CLIP
    }
    // A sub menu of one clip does not come back by itself for the next one.
    LaunchedEffect(state.selection == null) { if (state.selection == null && chosenMenu != ToolMenu.TEXT) chosenMenu = ToolMenu.MAIN }
    BackHandler {
        when {
            isFull -> isFull = false
            panel != null -> panel = null
            menuFor(chosenMenu, state.selection) != ToolMenu.MAIN -> closeMenu()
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
            isFull = isFull,
            isDragging = timeline.isDragging,
            onFullScreen = { isFull = it },
            onSeek = player::seekTo,
            onSave = {
                player.pause()
                viewModel.saveNow()
                onOpenExport()
            },
            onRename = viewModel::renameProject,
            onPlayPause = { if (isPlaying) player.pause() else player.play() },
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
            menu = menuFor(chosenMenu, state.selection),
            onCloseMenu = closeMenu,
            onTool = { tool ->
                val selected = state.selection
                val reason = whyNot(tool, state, position.value)
                if (reason != null) viewModel.say(reason) else when (tool) {
                    // Opens the tools of the clip on screen, so nothing has to be selected first.
                    Tool.EDIT -> clipNow?.let {
                        chosenMenu = ToolMenu.CLIP
                        viewModel.select(ItemRef(ItemKind.CLIP, it.id))
                    } ?: addClip.launch(anyMedia)
                    Tool.ADD_CLIP -> addClip.launch(anyMedia)
                    Tool.SPLIT -> viewModel.split()
                    Tool.DUPLICATE -> selected?.let(viewModel::duplicate)
                    Tool.DELETE -> selected?.let(viewModel::delete)
                    Tool.REVERSE -> selected?.let { viewModel.toggleReverse(it.id) }
                    Tool.FREEZE -> viewModel.insertFreezeFrame()
                    Tool.TAKE_SOUND -> selected?.let { viewModel.takeSoundOut(it.id) }
                    Tool.REPLACE -> {
                        replacing = selected?.id
                        replaceClip.launch(anyMedia)
                    }
                    Tool.CROP -> {
                        player.pause()
                        cropping = selected?.id
                    }
                    Tool.ADD_TEXT -> editTitle(viewModel.startTitle())
                    Tool.TRANSITION -> Joins.nearest(state.project, position.value)?.let { actions.openJoin(it.clipId) }
                    Tool.EARLIER, Tool.LATER -> selected?.let { viewModel.moveClip(it.id, if (tool == Tool.EARLIER) -1 else 1) }
                    else -> if (tool.menu != null) chosenMenu = tool.menu else {
                        panelItem = selected?.id
                        panel = tool.panel
                    }
                }
            },
            preview = {
                PlayerSurface(player, Modifier.fillMaxSize())
                if (!isFull) PictureTouchLayer(
                    state.project, state.selection, { position.value }, viewModel::select,
                    onTapPicture = {
                        if (state.selection != null) viewModel.select(null) else if (isPlaying) player.pause() else player.play()
                    },
                    onSwipe = if (panel != EditorPanel.FILTERS) null else { step ->
                        val at = state.filters.indexOf(viewModel.shownFilter(state))
                        state.filters.getOrNull(at + step)?.let { viewModel.selectFilter(it.id) }
                    },
                    onStart = player::pause, viewModel::placeOnPicture, viewModel::endGesture, viewModel::resetPlace,
                    onDoubleTap = { if (it.kind == ItemKind.TEXT) editTitle(it.id) },
                    caption = CaptionTouch({ panel = EditorPanel.CAPTION }, viewModel::moveCaptions)
                )
                SafeAreaGuides(state.project, isChoosing = panel in setOf(EditorPanel.SHAPE, EditorPanel.TEXT, EditorPanel.CAPTION, EditorPanel.STICKERS))
                if (panel == EditorPanel.TEXT) state.project.textOverlays.find { it.id == panelItem }?.let { title ->
                    if (title.text.isBlank()) TitleHint(title)
                    KeepTitleInView(title, player)
                }
                if (panel == EditorPanel.FILTERS) FilterName(viewModel.shownFilter(state))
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
            panelContent = { open -> if (open == EditorPanel.ADD) AddPanel(picture) { kind ->
                if (kind != AddKind.MEDIA && state.clips.isEmpty()) viewModel.say(R.string.why_no_clip) else when (kind) {
                    AddKind.MEDIA -> {
                        panel = null
                        addClip.launch(anyMedia)
                    }
                    AddKind.OVERLAY -> {
                        panel = null
                        addOverlay.launch(anyMedia)
                    }
                    AddKind.MUSIC -> {
                        panel = null
                        onOpenMusicPicker()
                    }
                    AddKind.TEXT -> editTitle(viewModel.startTitle())
                    AddKind.VOICE -> recordVoice()
                    AddKind.SOUND_EFFECT -> panel = EditorPanel.SOUND_EFFECTS
                    AddKind.STICKER -> panel = EditorPanel.STICKERS
                    AddKind.EFFECT -> panel = EditorPanel.EFFECTS
                }
            } else EditorPanelContent(open, joinId, state, viewModel, position, isPlaying, picture, onOpenMusicPicker) { next -> panel = next } }
        )
        state.reverseProgress?.let { ReverseProgress(it, picture, viewModel::cancelReverse) }
    }
    state.selection?.takeIf { it.id == cropping }?.let { item ->
        CropScreen(state.project, item, position.value, onCancel = { cropping = null }) { framing, width, height ->
            viewModel.setFraming(item, framing, width, height)
            cropping = null
        }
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
                filter?.name.orEmpty(), color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.headlineMedium.copy(shadow = Shadow(Color.Black, Offset(0f, 2f), 16f))
            )
        }
    }
}

/** Everything the bottom rows can do. A tool opens a [panel], another row ([menu]) or acts at once. */
enum class Tool(
    @StringRes val label: Int, val icon: ImageVector, val fill: Brush, val panel: EditorPanel? = null, val menu: ToolMenu? = null
) {
    EDIT(R.string.tool_edit, StudioIcons.Clip, Fill.Sky, menu = ToolMenu.CLIP),
    SPLIT(R.string.tool_split, StudioIcons.Split, Fill.Sky),
    SOUND(R.string.tool_sound, Icons.Rounded.MusicNote, Fill.Amber, EditorPanel.SOUND),
    TEXT(R.string.tool_text, Icons.Rounded.Title, Fill.Rose, menu = ToolMenu.TEXT),
    STICKERS(R.string.tool_stickers, Icons.Rounded.EmojiEmotions, Fill.Rose, EditorPanel.STICKERS),
    FILTERS(R.string.tool_filters, StudioIcons.Look, Fill.Violet, EditorPanel.FILTERS),
    EFFECTS(R.string.tool_effects, Icons.Rounded.AutoAwesome, Fill.Violet, EditorPanel.EFFECTS),
    ADJUST(R.string.tool_adjust, Icons.Rounded.Tune, Fill.Sea, EditorPanel.ADJUST),
    TRANSITION(R.string.tool_transitions, StudioIcons.Transition, Fill.Violet),
    SHAPE(R.string.tool_shape, Icons.Rounded.AspectRatio, Fill.Sky, EditorPanel.SHAPE),
    ADD_TEXT(R.string.tool_add_text, Icons.Rounded.Title, Fill.Rose, EditorPanel.TEXT),
    CAPTION(R.string.text_caption, Icons.Rounded.Subtitles, Fill.Rose, EditorPanel.CAPTION),
    EDIT_TEXT(R.string.tool_edit_text, Icons.Rounded.Edit, Fill.Rose, EditorPanel.TEXT),
    STICKER_COLOUR(R.string.tool_sticker_colour, Icons.Rounded.Palette, Fill.Rose, EditorPanel.STICKER_COLOUR),
    ADD_CLIP(R.string.tool_add_clip, Icons.Rounded.Add, Fill.Sky),
    SPEED(R.string.tool_speed, Icons.Rounded.Speed, Fill.Sea, menu = ToolMenu.SPEED),
    SPEED_NORMAL(R.string.tool_speed_normal, Icons.Rounded.Speed, Fill.Sea, EditorPanel.SPEED),
    SPEED_CURVE(R.string.tool_curve, StudioIcons.Curve, Fill.Sea, EditorPanel.CURVE),
    ANIMATE(R.string.tool_animate, StudioIcons.Animate, Fill.Violet, EditorPanel.ANIMATE),
    REVERSE(R.string.tool_reverse, Icons.Rounded.FastRewind, Fill.Sea),
    MOTION(R.string.tool_motion, Icons.Rounded.Animation, Fill.Violet, EditorPanel.MOTION),
    VOLUME(R.string.tool_volume, Icons.AutoMirrored.Rounded.VolumeUp, Fill.Amber, EditorPanel.VOLUME),
    OVERLAY(R.string.tool_change, Icons.Rounded.Tune, Fill.Violet, EditorPanel.OVERLAY),
    CROP(R.string.tool_crop, Icons.Rounded.Crop, Fill.Sky),
    DUPLICATE(R.string.tool_duplicate, Icons.Rounded.ContentCopy, Fill.Sea),
    DELETE(R.string.tool_delete, Icons.Rounded.DeleteOutline, Fill.Coral),
    FREEZE(R.string.tool_freeze, Icons.Rounded.AcUnit, Fill.Sky),
    REPLACE(R.string.tool_replace, Icons.Rounded.SwapHoriz, Fill.Sea),
    EARLIER(R.string.tool_earlier, Icons.AutoMirrored.Rounded.ArrowBack, Fill.Slate),
    LATER(R.string.tool_later, Icons.AutoMirrored.Rounded.ArrowForward, Fill.Slate),
    TAKE_SOUND(R.string.tool_take_sound, Icons.Rounded.GraphicEq, Fill.Amber)
}

internal fun toolsFor(menu: ToolMenu, state: StudioUiState): List<Tool> = when (menu) {
    ToolMenu.MAIN -> listOfNotNull(
        Tool.EDIT, Tool.SPLIT, Tool.SOUND, Tool.TEXT, Tool.STICKERS, Tool.FILTERS, Tool.EFFECTS, Tool.ADJUST,
        Tool.TRANSITION, Tool.SHAPE
    )
    ToolMenu.CLIP -> listOfNotNull(
        Tool.SPLIT, Tool.DELETE, Tool.CROP, Tool.SPEED, Tool.VOLUME, Tool.MOTION, Tool.ANIMATE, Tool.REVERSE, Tool.TAKE_SOUND, Tool.DUPLICATE,
        Tool.REPLACE, Tool.FREEZE,
        Tool.EARLIER, Tool.LATER
    )
    ToolMenu.SPEED -> listOf(Tool.SPEED_NORMAL, Tool.SPEED_CURVE)
    ToolMenu.TEXT -> listOf(Tool.ADD_TEXT, Tool.CAPTION)
    ToolMenu.ITEM -> listOfNotNull(
        Tool.EDIT_TEXT.takeIf { state.selection?.kind == ItemKind.TEXT },
        Tool.EFFECTS.takeIf { state.selection?.kind == ItemKind.EFFECT },
        Tool.STICKER_COLOUR.takeIf { state.project.stickers.any { it.id == state.selection?.id && ShapePainter.find(it.glyph) != null } },
        Tool.SPLIT,
        Tool.VOLUME.takeIf { state.selection?.kind == ItemKind.SOUND },
        Tool.OVERLAY.takeIf { state.selection?.kind == ItemKind.VIDEO_OVERLAY },
        Tool.MOTION.takeIf { state.selection?.let { Motions.of(state.project, it) } != null },
        Tool.CROP.takeIf { state.selection?.kind == ItemKind.VIDEO_OVERLAY },
        Tool.CAPTION.takeIf { state.selection?.kind == ItemKind.CAPTION },
        Tool.DUPLICATE, Tool.DELETE
    )
}

/** Why a tool cannot do anything now, in words for the user, or null when it can. */
@StringRes
internal fun whyNot(tool: Tool, state: StudioUiState, atMs: Long): Int? {
    val index = state.clips.indexOfFirst { it.id == state.selection?.id }
    return when {
        // What is left after the last clip was deleted can still be taken away.
        state.clips.isEmpty() -> when {
            tool == Tool.ADD_CLIP || tool == Tool.EDIT -> null
            (tool == Tool.DELETE || tool == Tool.DUPLICATE) && state.selection != null -> null
            else -> R.string.why_no_clip
        }
        tool == Tool.TRANSITION && state.clips.size < 2 -> R.string.why_one_clip
        tool == Tool.EARLIER && index == 0 -> R.string.why_first
        tool == Tool.LATER && index == state.clips.lastIndex -> R.string.why_last
        tool == Tool.SPLIT -> {
            val item = state.selection ?: TimelineEditor.clipAt(state.project, atMs)?.let { ItemRef(ItemKind.CLIP, it.id) }
            val span = item?.let { TimelineEditor.span(state.project, it) }
            when {
                span == null -> null
                atMs !in span.startMs..span.endMs -> R.string.why_line_outside
                minOf(atMs - span.startMs, span.endMs - atMs) < TimelineEditor.MIN_ITEM_MS -> R.string.message_split_too_close
                else -> null
            }
        }
        (tool == Tool.SPEED || tool == Tool.FREEZE || tool == Tool.REVERSE) && index >= 0 && state.clips[index].isFreezeFrame -> R.string.why_picture
        (tool == Tool.VOLUME || tool == Tool.TAKE_SOUND) && index >= 0 && state.clips[index].isFreezeFrame -> R.string.why_picture_sound
        tool == Tool.TAKE_SOUND && index >= 0 && isSoundTaken(state.project, state.clips[index]) -> R.string.why_sound_taken
        // It stops the picture under the line, which has to be one of this clip.
        tool == Tool.FREEZE && index >= 0 && TimelineEditor.clipAt(state.project, atMs) !== state.clips[index] -> R.string.why_line_not_on_clip
        else -> null
    }
}

/** True when the sound of a muted clip is a sound of its own already. It would be heard twice. */
private fun isSoundTaken(project: EditorSnapshot, clip: MediaClip): Boolean = clip.isMuted && project.sounds.any {
    it.kind == SoundKind.ORIGINAL && it.path == clip.path && it.trimStartMs < clip.safeTrimEndMs && it.trimEndMs > clip.safeTrimStartMs
}

/** The screen without the player, so that it can be drawn in tests. */
@OptIn(ExperimentalLayoutApi::class)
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
    menu: ToolMenu,
    onCloseMenu: () -> Unit,
    onTool: (Tool) -> Unit,
    preview: @Composable () -> Unit,
    timeline: @Composable (Modifier) -> Unit,
    panelContent: @Composable (EditorPanel) -> Unit,
    isFull: Boolean = false,
    isDragging: Boolean = false,
    onFullScreen: (Boolean) -> Unit = {},
    onSeek: (Long) -> Unit = {}
) {
    val aspect = ExportPlan.aspect(state.project)
    GlowBackdrop(picture, fadeFrom = 0.5f)
    if (isFull) {
        FullScreenWindow(aspect)
        Box(Modifier.fillMaxSize().background(Color.Black))
    }
    BoxWithConstraints(if (isFull) Modifier.fillMaxSize() else Modifier.fillMaxSize().safeDrawingPadding()) {
        val mode = if (isFull) FrameMode.FULL else if (maxWidth >= 560.dp && maxWidth > maxHeight * 1.1f) FrameMode.SIDE else FrameMode.TALL
        val lanes = remember(state.project) { lanesOf(state.project) }
        val least = remember { timelineHeight(lanesOf(EditorSnapshot())) }
        // The picture always keeps a good part of the screen; extra rows scroll.
        val wanted = timelineHeight(lanes).coerceIn(least, maxOf(least, maxHeight * if (mode == FrameMode.SIDE) 0.6f else 0.42f))
        // The video does not change its size under a finger, or while a tool is open.
        val held = remember { mutableStateOf(wanted) }
        if (!isDragging && panel == null) held.value = wanted
        val lower = held.value
        // The keyboard leaves little room, and the picture has to stay visible while a title is typed.
        val isTyping = panel == EditorPanel.TEXT && WindowInsets.isImeVisible
        StudioFrame(
            mode, aspect, Modifier.fillMaxSize(),
            top = { if (!isTyping) TopBar(state.projectTitle, canSave = state.clips.isNotEmpty(), onBack, onSave, onRename) },
            preview = {
                val space = if (isFull) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (mode == FrameMode.SIDE) 12.dp else 4.dp)
                Box(space, contentAlignment = Alignment.Center) {
                    if (state.clips.isEmpty()) {
                        EmptyProject { onTool(Tool.ADD_CLIP) }
                    } else {
                        val shape = RoundedCornerShape(if (isFull) 0.dp else 20.dp)
                        Box(
                            Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = true)
                                .shadow(if (isFull) 0.dp else 24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                                .background(Color.Black, shape).clip(shape).border(if (isFull) 0.dp else 1.dp, if (isFull) Color.Transparent else GlassEdge, shape)
                        ) { preview() }
                    }
                    if (state.isImporting) CircularProgressIndicator(color = SoundAmber)
                    if (isFull) FullScreenControls(state.project, position, isPlaying, onPlayPause, onSeek) { onFullScreen(false) }
                }
            },
            controls = { if (!isTyping) Transport(state, position, isPlaying, onPlayPause, onUndo, onRedo) { onFullScreen(true) } },
            lower = {
                AnimatedContent(
                    targetState = panel,
                    transitionSpec = {
                        val up = initialState == null
                        (slideInVertically(spring(stiffness = 420f)) { if (up) it / 2 else 0 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(tween(160)) { if (targetState == null) it / 3 else 0 } + fadeOut(tween(120)))
                    },
                    label = "tools"
                ) { open ->
                    if (open == null) {
                        Column(Modifier.heightIn(max = lower + ToolBarHeight)) {
                            timeline(Modifier.fillMaxWidth().weight(1f, fill = false).height(lower))
                            ToolBar(menu, toolsFor(menu, state), { whyNot(it, state, position.value) == null }, onCloseMenu, onTool)
                        }
                    } else {
                        // Beside the video there is room for more of the tool at once.
                        // A list of captions needs more room, but leaves some of the video, also above the keyboard.
                        val room = this@BoxWithConstraints.maxHeight
                        val tall = if (mode == FrameMode.SIDE) 480.dp
                        // The strip of the clip comes on top of what a panel usually has.
                        else if (open == EditorPanel.ANIMATE) maxOf(lower + ToolBarHeight, minOf(lower + ToolBarHeight + 56.dp, room * 0.52f))
                        else if (open != EditorPanel.CAPTION) lower + ToolBarHeight
                        else maxOf(lower + ToolBarHeight, room * 0.52f).coerceAtMost(maxOf(180.dp, room - 180.dp))
                        PanelSheet(open, Modifier.fillMaxWidth().then(if (isTyping) Modifier else Modifier.height(tall)), onOpenPanel, isTyping, panelContent)
                    }
                }
            }
        )
    }
}

private val ToolBarHeight = 90.dp
private const val MAX_PICKED = 30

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
        BigButton(stringResource(R.string.save), onSave, Modifier.testTag("editor_export_button").spotlight("save"), enabled = canSave, height = 48.dp)
    }
    if (renaming) RenameDialog(title, { renaming = false }, onRename)
}

@Composable
private fun EmptyProject(onAdd: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(16.dp)) {
        BrandMark(Modifier.size(72.dp))
        Text(stringResource(R.string.empty_project), style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
        BigButton(stringResource(R.string.tool_add_clip), onAdd, Modifier.testTag("empty_add").spotlight("empty_add"), icon = Icons.Rounded.Add)
    }
}

@Composable
private fun Transport(
    state: StudioUiState, position: State<Long>, isPlaying: Boolean, onPlayPause: () -> Unit, onUndo: () -> Unit, onRedo: () -> Unit, onFullScreen: () -> Unit
) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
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
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            PlayTime(position, state.totalDurationMs, Modifier.weight(1f))
            IconButton(onFullScreen, Modifier.testTag("full_screen_button"), enabled = canPlay) {
                Icon(
                    Icons.Rounded.Fullscreen, stringResource(R.string.full_screen), tint = if (canPlay) TextPrimary else Color.White.copy(alpha = 0.3f),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/** On its own, so that only these few letters change while the video plays. */
@Composable
private fun PlayTime(position: State<Long>, totalMs: Long, modifier: Modifier) {
    val now = MediaUtils.formatCompactDuration(position.value)
    // Large letters need two lines beside the buttons.
    val isLarge = LocalDensity.current.fontScale > 1.15f
    val words = stringResource(R.string.time_of_total, now, MediaUtils.formatCompactDuration(totalMs))
    Text(
        buildAnnotatedString {
            append(words)
            addStyle(SpanStyle(color = TextPrimary, fontWeight = FontWeight.SemiBold), 0, now.length.coerceAtMost(words.length))
        },
        // The time now stays before the total in right-to-left languages too.
        style = (if (isLarge) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium).copy(textDirection = TextDirection.Ltr),
        color = TextSecondary, textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Left else TextAlign.Right,
        maxLines = if (isLarge) 2 else 1, modifier = modifier
    )
}

@Composable
private fun HistoryButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, tag: String) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag)) {
        Icon(icon, label, tint = if (enabled) TextPrimary else Color.White.copy(alpha = 0.3f), modifier = Modifier.size(28.dp))
    }
}

/**
 * One row that scrolls sideways, and fades where there is more. In a row that opened from another,
 * back stays in place at the start. A tool that cannot work now stays in its place, but dimmed.
 */
@Composable
private fun ToolBar(menu: ToolMenu, tools: List<Tool>, canUse: (Tool) -> Boolean, onBack: () -> Unit, onTool: (Tool) -> Unit) {
    Row(Modifier.fillMaxWidth().height(ToolBarHeight), verticalAlignment = Alignment.CenterVertically) {
        if (menu != ToolMenu.MAIN) {
            Box(
                Modifier.padding(start = 8.dp).size(48.dp, 64.dp).press(onClick = onBack)
                    .background(Glass, RoundedCornerShape(16.dp)).testTag("tool_back").spotlight("tool_back"),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = TextPrimary) }
        }
        AnimatedContent(
            menu, Modifier.weight(1f), transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(90)) }, label = "row"
        ) { open ->
            val scroll = rememberScrollState()
            Row(
                Modifier.fillMaxSize().fadingEdges(scroll).horizontalScroll(scroll).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                // The row going away keeps its own tools while it fades.
                val shown = remember(open) { mutableStateOf(tools) }
                if (open == menu) shown.value = tools
                shown.value.forEachIndexed { i, tool ->
                    // Tools of one colour belong together.
                    val isNewGroup = i > 0 && shown.value[i - 1].fill != tool.fill
                    val now by rememberUpdatedState(canUse)
                    val isReady by remember(tool) { derivedStateOf { now(tool) } }
                    val name = "tool_${tool.name.lowercase()}"
                    ToolTile(
                        tool.icon, stringResource(tool.label), tool.fill, { onTool(tool) },
                        Modifier.padding(start = if (isNewGroup) 5.dp else 0.dp).widthIn(min = 66.dp).testTag(name).spotlight(name), isReady = isReady
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorPanelContent(
    panel: EditorPanel, joinId: String?, state: StudioUiState, viewModel: StudioViewModel, position: State<Long>, isPlaying: Boolean, frame: Bitmap?,
    onOpenMusicPicker: () -> Unit, onOpenPanel: (EditorPanel?) -> Unit
) {
    val project = state.project
    val selected = state.selection
    val clip: MediaClip? = project.clips.find { it.id == selected?.id }
    when (panel) {
        EditorPanel.TEXT -> project.textOverlays.find { it.id == selected?.id }?.let { TitleEditor(it, frame, viewModel) { onOpenPanel(null) } }
        EditorPanel.CAPTION -> CaptionsPanel(
            viewModel, project, selected?.takeIf { it.kind == ItemKind.CAPTION }?.id, position, frame
        )
        EditorPanel.SOUND -> SoundPanel(project, isPlaying, viewModel, onOpenMusicPicker) { onOpenPanel(it) }
        EditorPanel.SOUND_EFFECTS -> SoundEffectsPanel(viewModel)
        EditorPanel.VOICE -> VoicePanel(viewModel.voice, position.value, project.hasOtherSound) { onOpenPanel(null) }
        EditorPanel.SHAPE -> CanvasPanel(
            config = state.canvasConfig,
            frame = frame,
            onSetAspectRatio = viewModel::setAspectRatio,
            onSetScaleMode = viewModel::setCanvasScaleMode,
            onSetBlurIntensity = viewModel::setCanvasBlurIntensity,
            onSetBackground = { top, bottom -> viewModel.setBackgroundColours(top, bottom) },
            onSetPhoto = { viewModel.setBackgroundPhoto(it) }
        )
        EditorPanel.FILTERS, EditorPanel.ADJUST -> LookPanel(panel == EditorPanel.ADJUST, state, viewModel, position, frame)
        EditorPanel.EFFECTS -> {
            // Opened for one effect, the video goes to where that one is.
            LaunchedEffect(Unit) {
                project.appliedEffects.find { it.id == selected?.id }?.let { if (position.value !in it.startMs until it.endMs) viewModel.player.seekTo(it.startMs) }
            }
            EffectsTool(state, viewModel, position, frame)
        }
        EditorPanel.STICKERS -> StickerPanel(viewModel::addSticker, viewModel::importPipMedia)
        EditorPanel.STICKER_COLOUR -> project.stickers.find { it.id == selected?.id }?.let { sticker ->
            StickerColourPanel(sticker) { isDragging, hex -> viewModel.changeSticker(sticker.id, isDragging) { it.copy(colorHex = hex) } }
        }
        EditorPanel.SPEED -> if (clip != null) SpeedPanel(clip, { viewModel.setClipSpeed(clip.id, it) }, { viewModel.setKeepPitch(clip.id, it) })
        EditorPanel.CURVE -> if (clip != null) {
            SpeedCurvePanel(
                clip, frame, { viewModel.setClipSpeedCurve(clip.id, it) }, { viewModel.setClipCurvePoints(clip.id, it) },
                { viewModel.setKeepPitch(clip.id, it) }
            )
        }
        EditorPanel.ANIMATE -> if (clip != null && selected != null) {
            val start = TimelineEditor.span(project, selected)?.startMs ?: 0L
            val at = (position.value - start).coerceIn(0L, clip.effectiveDurationMs)
            // Its last picture: right at the end the next clip is seen already.
            val seek = { ms: Long -> viewModel.player.seekTo(start + ms.coerceIn(0L, clip.effectiveDurationMs - 1)) }
            // What is changed here has to be on screen.
            LaunchedEffect(clip.id, isPlaying) {
                if (!isPlaying && viewModel.player.positionMs.value - start !in 0L until clip.effectiveDurationMs) seek(at)
            }
            OwnMovesPanel(clip, at, frame, { viewModel.setMoment(clip.id, at, it) }, seek, { viewModel.removeKeyframe(clip.id, it) })
        }
        EditorPanel.MOTION -> if (selected != null) MotionTool(project, selected, viewModel, frame)
        EditorPanel.OVERLAY -> project.pipOverlays.find { it.id == selected?.id }?.let { item ->
            OverlayLookPanel(item) { change -> viewModel.updatePip(item.id, change) }
        }
        EditorPanel.VOLUME -> if (clip != null) {
            SoundShaper(
                path = clip.path, sourceMs = clip.durationMs, fromMs = clip.safeTrimStartMs, toMs = clip.safeTrimEndMs,
                lengthMs = clip.effectiveDurationMs, volume = clip.volume, muted = clip.isMuted,
                fadeInMs = clip.fadeInMs, fadeOutMs = clip.fadeOutMs, load = viewModel::soundLevels,
                onVolume = { viewModel.setClipVolume(clip.id, it) },
                onFades = { fadeIn, fadeOut -> viewModel.setClipFades(clip.id, fadeIn, fadeOut) },
                onToggleMute = { viewModel.toggleClipMuted(clip.id) },
                onReset = { viewModel.resetClipSound(clip.id) }
            )
        } else project.sounds.find { it.id == selected?.id }?.let { sound ->
            SoundShaper(
                path = sound.path, sourceMs = sound.sourceDurationMs, fromMs = sound.trimStartMs, toMs = sound.trimEndMs,
                lengthMs = sound.lengthMs, volume = sound.volume, muted = sound.isMuted || sound.volume == 0f,
                fadeInMs = sound.fadeInMs, fadeOutMs = sound.fadeOutMs, load = viewModel::soundLevels,
                onVolume = { v -> viewModel.updateSound(sound.id) { it.copy(volume = v, isMuted = false) } },
                onFades = { fadeIn, fadeOut -> viewModel.updateSound(sound.id) { it.copy(fadeInMs = fadeIn, fadeOutMs = fadeOut) } },
                onToggleMute = { viewModel.toggleSoundMuted(sound.id) },
                onReset = { viewModel.updateSound(sound.id) { it.copy(volume = 1f, isMuted = false, fadeInMs = 0L, fadeOutMs = 0L) } }
            )
        }
        // Opened in EditorScreen, which has the pickers.
        EditorPanel.ADD -> Unit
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
    }
}
