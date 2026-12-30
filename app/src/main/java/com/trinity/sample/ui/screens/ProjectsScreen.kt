package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportedVideoItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.MiniTimeline
import com.trinity.sample.ui.components.SavingChip
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.RecordRed
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioUiState
import kotlin.math.abs
import kotlin.math.pow
import kotlinx.coroutines.delay

/** How the guided first video is offered on the home screen. */
enum class GuideOffer {
    /** A large invitation, for someone who has not made anything yet. */
    FIRST,
    /** It was started and not finished. */
    GO_ON,
    /** Only the small button at the top. */
    QUIET
}

/**
 * Home. The project in the middle lights the whole screen; a swipe brings the next one. Starting a
 * new video is always under the thumb. Deleting asks nothing, because [undoName] can be brought back.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProjectsScreen(
    state: StudioUiState,
    onStartRecord: (AspectRatioPreset) -> Unit,
    onImportGallery: () -> Unit,
    onOpenDraft: (ProjectDraft) -> Unit,
    onDuplicateDraft: (String) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onWatch: (String) -> Unit,
    onShare: (String) -> Unit,
    onDeleteExport: (String) -> Unit,
    onRenameDraft: (ProjectDraft, String) -> Unit = { _, _ -> },
    undoName: String? = null,
    onUndoDelete: () -> Unit = {},
    guide: GuideOffer = GuideOffer.QUIET,
    onGuide: () -> Unit = {},
    onDeclineGuide: () -> Unit = {},
    onOpenSave: () -> Unit = {},
    /** The cover the user made for a project, or null. */
    coverOf: suspend (EditorSnapshot) -> Bitmap? = { null }
) {
    var renaming by remember { mutableStateOf<ProjectDraft?>(null) }
    var showSaved by rememberSaveable { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val pager = rememberPagerState { state.drafts.size }
    val shown = state.drafts.getOrNull(pager.currentPage)
    val card = CardActions(onOpenDraft, { renaming = it }, { onDuplicateDraft(it.id) }, { onDeleteDraft(it.id) }, coverOf)
    GlowBackdrop(rememberPoster(shown?.snapshot?.clips?.firstOrNull()), fadeFrom = 0.55f)
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val isWide = maxWidth >= 560.dp && maxWidth > maxHeight * 1.1f
        val header = @Composable {
            Header(
                state, onSaved = { showSaved = true }, onAll = { showAll = true }.takeIf { state.drafts.size > FEW_PROJECTS },
                onGuide = onGuide.takeIf { guide == GuideOffer.QUIET }
            )
            state.save?.let { SavingChip(it, onOpenSave, Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
        }
        val projects = @Composable { modifier: Modifier ->
            Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.drafts.isEmpty()) FirstVideo(Modifier.weight(1f), hasInvitation = guide != GuideOffer.QUIET)
                else {
                    Carousel(state.drafts, pager, Modifier.weight(1f), card)
                    PageDots(state.drafts.size, pager.currentPage)
                }
            }
        }
        val start = @Composable {
            UndoBar(undoName, onUndoDelete)
            AnimatedVisibility(guide != GuideOffer.QUIET) { GuideCard(isStarted = guide == GuideOffer.GO_ON, onGuide, onDeclineGuide) }
            StartButtons(state.isImporting, onImportGallery) { onStartRecord(AspectRatioPreset.PORTRAIT_9_16) }
        }
        if (isWide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            projects(Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp))
            Column(Modifier.weight(1f).fillMaxHeight().widthIn(max = 520.dp)) {
                header()
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Bottom) { start() }
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            header()
            projects(Modifier.fillMaxWidth().weight(1f))
            Column(Modifier.widthIn(max = 560.dp)) { start() }
        }
    }

    if (showSaved && state.recentExports.isNotEmpty()) SavedSheet({ showSaved = false }) {
        SavedVideos(state.recentExports, onWatch, onShare) { video, _ -> onDeleteExport(video.path) }
        UndoBar(undoName, onUndoDelete)
    }
    if (showAll && state.drafts.isNotEmpty()) SavedSheet({ showAll = false }) {
        AllProjects(state.drafts, card)
        UndoBar(undoName, onUndoDelete)
    }
    renaming?.let { draft ->
        RenameDialog(draft.title, { renaming = null }) { onRenameDraft(draft, it) }
    }
}

private const val FEW_PROJECTS = 3
private const val MANY_PROJECTS = 12
private const val NEXT_PICTURE_MS = 2600L

/** What can be done with a project from its card. */
private class CardActions(
    val open: (ProjectDraft) -> Unit, val rename: (ProjectDraft) -> Unit, val copy: (ProjectDraft) -> Unit, val delete: (ProjectDraft) -> Unit,
    val coverOf: suspend (EditorSnapshot) -> Bitmap?
)

@Composable
private fun Header(state: StudioUiState, onSaved: () -> Unit, onAll: (() -> Unit)?, onGuide: (() -> Unit)?) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 24.dp, end = 16.dp, top = 8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
    BrandMark(Modifier.size(28.dp))
    Text(
        stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
    )
    if (onGuide != null) GlassButton(Icons.Rounded.QuestionMark, stringResource(R.string.guide_again), onGuide, Modifier.testTag("guide_button"))
    if (onAll != null) GlassButton(Icons.Rounded.GridView, stringResource(R.string.home_all_projects), onAll, Modifier.testTag("all_projects_button"))
    state.recentExports.firstOrNull()?.let { SavedPill(it.path, isShort = onAll != null || LocalDensity.current.fontScale > 1.3f, onSaved) }
}

@Composable
private fun StartButtons(isImporting: Boolean, onImport: () -> Unit, onRecord: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            BigButton(
                stringResource(R.string.home_new_video), onImport, Modifier.fillMaxWidth().testTag("hero_new_project_button"),
                Icons.Rounded.Add, enabled = !isImporting, height = 72.dp
            )
            if (isImporting) CircularProgressIndicator(Modifier.size(32.dp), color = SoundAmber, strokeWidth = 3.dp)
        }
        val record = stringResource(R.string.home_record)
        Box(
            Modifier.size(72.dp).press(onClick = onRecord).background(Glass, RoundedCornerShape(26.dp))
                .border(1.dp, GlassEdge, RoundedCornerShape(26.dp)).semantics { contentDescription = record }.testTag("quick_shoot_tile"),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(42.dp).border(3.dp, Color.White, CircleShape).padding(7.dp).background(RecordRed, CircleShape))
        }
    }
    Text(
        stringResource(R.string.home_start_hint), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp)
    )
}

/** Offers the guided first video. It never comes back after the cross. */
@Composable
private fun GuideCard(isStarted: Boolean, onStart: () -> Unit, onDecline: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).press(onClick = onStart).background(Fill.Violet, shape)
            .border(1.dp, GlassEdge, shape).padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp).testTag("guide_card"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(48.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.TouchApp, null, tint = Ink, modifier = Modifier.size(28.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(if (isStarted) R.string.guide_go_on else R.string.guide_offer), style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(stringResource(R.string.guide_offer_detail), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        }
        GlassButton(Icons.Rounded.Close, stringResource(R.string.guide_decline), onDecline, Modifier.testTag("guide_decline"), fill = Color.Transparent)
    }
}

/** Shown for a moment after [deleted] went away. It takes its own room, so it never covers a button. */
@Composable
internal fun UndoBar(deleted: String?, onUndo: () -> Unit) = AnimatedVisibility(deleted != null) {
    // The words stay while the bar goes away.
    var name by remember { mutableStateOf(deleted.orEmpty()) }
    if (deleted != null) name = deleted
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).widthIn(max = 560.dp).fillMaxWidth().shadow(16.dp, shape).background(Color.White, shape)
            .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.deleted_name, name), style = MaterialTheme.typography.bodyLarge, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        BigButton(stringResource(R.string.undo), onUndo, Modifier.testTag("undo_delete"), Icons.AutoMirrored.Rounded.Undo, height = 48.dp)
    }
}

@Composable
internal fun RenameDialog(title: String, onClose: () -> Unit, onRename: (String) -> Unit) {
    var name by remember { mutableStateOf(title) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.rename_project)) },
        text = { OutlinedTextField(name, { name = it }, Modifier.testTag("rename_field"), singleLine = true, label = { Text(stringResource(R.string.project_name)) }) },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                onRename(name)
                onClose()
            }) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } }
    )
}

/** Every project in a grid. With many of them, words find one. */
@Composable
private fun AllProjects(drafts: List<ProjectDraft>, actions: CardActions) {
    var words by rememberSaveable { mutableStateOf("") }
    val found = drafts.filter { it.title.contains(words.trim(), ignoreCase = true) }
    SheetTitle(stringResource(R.string.home_all_projects))
    if (drafts.size > MANY_PROJECTS) OutlinedTextField(
        words, { words = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("project_search"), singleLine = true,
        shape = CircleShape, placeholder = { Text(stringResource(R.string.home_search)) }, leadingIcon = { Icon(Icons.Rounded.Search, null) }
    )
    if (found.isEmpty()) Text(
        stringResource(R.string.home_search_none), style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(32.dp)
    )
    LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.heightIn(max = 560.dp), contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(found, key = { it.id }) { draft ->
            val picture = rememberCover(draft, actions) ?: rememberPoster(draft.snapshot.clips.firstOrNull())
            Box(Modifier.aspectRatio(0.78f).press { actions.open(draft) }.clip(RoundedCornerShape(22.dp)).background(Fill.Violet)) {
                picture?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f))))
                ProjectMenu(draft, actions, Modifier.align(Alignment.TopEnd).padding(4.dp))
                Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Text(draft.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(MediaUtils.formatCompactDuration(draft.snapshot.totalDurationMs), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                    MiniTimeline(draft.snapshot, Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun ProjectMenu(draft: ProjectDraft, actions: CardActions, modifier: Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    val choose = { act: (ProjectDraft) -> Unit ->
        isOpen = false
        act(draft)
    }
    Box(modifier) {
        GlassButton(Icons.Rounded.MoreHoriz, stringResource(R.string.cd_more_for, draft.title), { isOpen = true }, Modifier.testTag("project_menu_${draft.id}"), fill = Smoke)
        DropdownMenu(isOpen, { isOpen = false }) {
            MenuItem(stringResource(R.string.home_rename), Icons.Rounded.DriveFileRenameOutline) { choose(actions.rename) }
            MenuItem(stringResource(R.string.home_copy), Icons.Rounded.ContentCopy) { choose(actions.copy) }
            MenuItem(stringResource(R.string.tool_delete), Icons.Rounded.DeleteOutline, DangerRed) { choose(actions.delete) }
        }
    }
}

/** The cover that the user made for a project, or null. */
@Composable
private fun rememberCover(draft: ProjectDraft, actions: CardActions): Bitmap? {
    var cover by remember(draft.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(draft.snapshot) { cover = actions.coverOf(draft.snapshot) }
    return cover
}

/** The cover, or else the pictures of the first clips, one after the other and slowly coming closer, while the project is in the middle. */
@Composable
private fun LivingPoster(project: EditorSnapshot, cover: Bitmap?, isLive: Boolean, modifier: Modifier) {
    val clips = remember(project.clips) { project.clips.distinctBy { it.path }.take(4) }
    var index by remember(clips) { mutableIntStateOf(0) }
    val clipPicture = rememberPoster(clips.getOrNull(index))
    val picture = cover ?: clipPicture
    LaunchedEffect(isLive, clips, cover == null) {
        while (isLive && cover == null && clips.size > 1) {
            delay(NEXT_PICTURE_MS)
            index = (index + 1) % clips.size
        }
        index = 0
    }
    val near by rememberInfiniteTransition(label = "poster").animateFloat(
        1f, 1.09f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse), label = "poster"
    )
    Crossfade(picture, modifier, tween(900), label = "poster") { shown ->
        if (shown != null) Image(
            shown.asImageBitmap(), null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val size = if (isLive) near else 1f
                scaleX = size
                scaleY = size
            }
        ) else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { BrandMark(Modifier.size(64.dp)) }
    }
}

/** A sharp picture from the start of [clip]. */
@Composable
internal fun rememberPoster(clip: MediaClip?): Bitmap? {
    val path = if (clip?.isFreezeFrame == true) clip.freezeImagePath else clip?.path
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) { picture = FilmstripCache.poster(path, clip?.isFreezeFrame == true) }
    return picture
}

@Composable
private fun SavedPill(path: String, isShort: Boolean, onClick: () -> Unit) {
    var picture by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) { picture = FilmstripCache.getRepresentativeThumbnail(path) }
    val name = stringResource(R.string.home_saved_videos)
    Row(
        Modifier.press(onClick = onClick).background(Glass, CircleShape).heightIn(min = 48.dp).padding(start = 6.dp, end = if (isShort) 6.dp else 16.dp)
            .semantics { contentDescription = name }.testTag("saved_videos_button"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Fill.Violet)) {
            picture?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(20.dp))
        }
        if (!isShort) Text(stringResource(R.string.label_export_complete), style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Carousel(drafts: List<ProjectDraft>, pager: PagerState, modifier: Modifier, actions: CardActions) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = minOf(maxWidth * 0.68f, (maxHeight - 24.dp) * 0.62f)
        HorizontalPager(
            pager, Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = (maxWidth - width) / 2),
            pageSize = PageSize.Fixed(width), pageSpacing = 14.dp, key = { drafts.getOrNull(it)?.id ?: it }
        ) { page ->
            // For a moment the pager can still know a project that was just deleted.
            val draft = drafts.getOrNull(page) ?: return@HorizontalPager
            Box(
                Modifier.fillMaxSize().padding(vertical = 12.dp).graphicsLayer {
                    val away = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                    scaleX = 1f - 0.13f * away
                    scaleY = 1f - 0.13f * away
                    alpha = 1f - 0.35f * away
                }
            ) { ProjectPoster(draft, isLive = page == pager.settledPage, actions) }
        }
    }
}

/** A project as a film poster, with its timeline drawn small at the bottom. */
@Composable
private fun ProjectPoster(draft: ProjectDraft, isLive: Boolean, actions: CardActions) {
    val shape = RoundedCornerShape(32.dp)
    Box(
        Modifier.fillMaxSize().press { actions.open(draft) }.shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black).clip(shape)
            .background(Fill.Violet).border(1.dp, GlassEdge, shape).testTag("draft_card_${draft.id}")
    ) {
        LivingPoster(draft.snapshot, rememberCover(draft, actions), isLive, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.25f), 0.25f to Color.Transparent, 0.35f to Color.Transparent, 0.65f to Color.Black.copy(alpha = 0.55f), 1f to Color.Black.copy(alpha = 0.88f))))
        ProjectMenu(draft, actions, Modifier.align(Alignment.TopEnd).padding(8.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(draft.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(
                    R.string.project_detail, MediaUtils.formatCompactDuration(draft.snapshot.totalDurationMs),
                    DateUtils.getRelativeTimeSpanString(draft.updatedAtMs, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS)
                        .toString().replaceFirstChar { it.lowercase() }
                ),
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f)
            )
            MiniTimeline(draft.snapshot, Modifier.padding(top = 10.dp))
            // Not a button of its own: the whole poster opens the project.
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().background(Color.White, CircleShape).padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Edit, null, tint = Ink, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.home_continue), style = MaterialTheme.typography.labelLarge, color = Ink, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, icon: ImageVector, ink: Color = TextPrimary, onClick: () -> Unit) =
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyLarge, color = ink) },
        leadingIcon = { Icon(icon, null, tint = ink) }, onClick = onClick
    )

@Composable
private fun PageDots(count: Int, current: Int) {
    // Long rows of dots say nothing, so there are never more than seven.
    val first = (current - 3).coerceIn(0, maxOf(0, count - 7))
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        if (count > 1) for (i in first until minOf(count, first + 7)) {
            val width by animateDpAsState(if (i == current) 20.dp else 6.dp, label = "dot")
            Box(Modifier.size(width, 6.dp).background(if (i == current) Color.White else Color.White.copy(alpha = 0.4f), CircleShape))
        }
    }
}

/** Before the first project: what the user is about to make, clip by clip. */
@Composable
private fun FirstVideo(modifier: Modifier, hasInvitation: Boolean) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(1100)) }
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Large text needs the room more than the drawing does.
        if (LocalDensity.current.fontScale < 1.3f) Canvas(Modifier.fillMaxWidth().widthIn(max = 420.dp).height(196.dp).scale(if (isRtl) -1f else 1f, 1f)) {
            val lane = 52.dp.toPx()
            val gap = 10.dp.toPx()
            val round = CornerRadius(16.dp.toPx())
            // Each piece slides in from the end, one lane after the other.
            fun piece(row: Int, from: Float, to: Float, fill: Brush) {
                val at = ((grow.value * 1.6f - row * 0.25f - from * 0.3f) / 0.8f).coerceIn(0f, 1f)
                val ease = 1f - (1f - at).pow(3)
                translate(left = size.width * (1f - ease) + size.width * from, top = 14.dp.toPx() + row * (lane + gap)) {
                    drawRoundRect(fill, size = Size(size.width * (to - from), lane), cornerRadius = round, alpha = ease)
                }
            }
            piece(0, 0f, 0.36f, Fill.Sky); piece(0, 0.38f, 0.72f, Fill.Sea); piece(0, 0.74f, 1f, Fill.Violet)
            piece(1, 0.14f, 0.52f, Fill.Rose); piece(1, 0.62f, 0.9f, Fill.Rose)
            piece(2, 0f, 0.86f, Fill.Amber)
            val x = size.width * (0.12f + 0.45f * grow.value)
            drawLine(Color.White, Offset(x, 7.dp.toPx()), Offset(x, size.height), 3.dp.toPx(), StrokeCap.Round)
            drawCircle(Color.White, 8.dp.toPx(), Offset(x, 8.dp.toPx()))
        }
        Text(stringResource(R.string.home_first), style = MaterialTheme.typography.displayMedium, color = TextPrimary, textAlign = TextAlign.Center)
        // The invitation below says enough.
        if (!hasInvitation) Text(stringResource(R.string.home_empty), style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedSheet(onClose: () -> Unit, content: @Composable () -> Unit) =
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = StudioDock) {
        Column(Modifier.navigationBarsPadding()) { content() }
    }

/** Videos that are finished. A tap plays one. */
@Composable
fun SavedVideos(videos: List<ExportedVideoItem>, onWatch: (String) -> Unit, onShare: (String) -> Unit, onDelete: (ExportedVideoItem, String) -> Unit) {
    SheetTitle(stringResource(R.string.home_saved_videos))
    LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.heightIn(max = 560.dp), contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(videos, key = { it.path }) { video ->
            val name = video.shownName()
            var picture by remember(video.path) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(video.path) { picture = FilmstripCache.getRepresentativeThumbnail(video.path) }
            Box(Modifier.aspectRatio(0.72f).press { onWatch(video.path) }.clip(RoundedCornerShape(22.dp)).background(Fill.Violet)) {
                picture?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f))))
                Icon(Icons.Rounded.PlayArrow, stringResource(R.string.play), tint = Color.White, modifier = Modifier.align(Alignment.Center).size(52.dp))
                Row(Modifier.align(Alignment.TopEnd).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    GlassButton(Icons.Rounded.Share, stringResource(R.string.action_share_video), { onShare(video.path) }, fill = Smoke)
                    GlassButton(Icons.Rounded.DeleteOutline, stringResource(R.string.tool_delete), { onDelete(video, name) }, fill = Smoke)
                }
                Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.video_detail, MediaUtils.formatCompactDuration(video.durationMs), MediaUtils.formatFileSize(video.fileSizeBytes)),
                        style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

/** Videos saved by the first versions were named after the time in milliseconds. */
@Composable
private fun ExportedVideoItem.shownName(): String =
    if (name.matches(Regex("trinity_\\d+"))) stringResource(R.string.video_unnamed) else name
