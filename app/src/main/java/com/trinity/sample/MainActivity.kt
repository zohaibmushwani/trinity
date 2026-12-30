package com.trinity.sample

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.trinity.sample.domain.engine.FirstVideoGuide
import com.trinity.sample.domain.engine.GuideStep
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.engine.SaveService
import com.trinity.sample.engine.SaveState
import com.trinity.sample.ui.components.LocalSpotlight
import com.trinity.sample.ui.components.SpotlightTargets
import com.trinity.sample.ui.components.StudioToastBanner
import com.trinity.sample.ui.components.shareVideo
import com.trinity.sample.ui.components.watchVideo
import com.trinity.sample.ui.screens.EditorScreen
import com.trinity.sample.ui.screens.ExportScreen
import com.trinity.sample.ui.screens.GuideOffer
import com.trinity.sample.ui.screens.GuideOverlay
import com.trinity.sample.ui.screens.GuidePlace
import com.trinity.sample.ui.screens.MusicScreen
import com.trinity.sample.ui.screens.ProjectsScreen
import com.trinity.sample.ui.screens.RecordScreen
import com.trinity.sample.ui.screens.rememberBackdropTools
import com.trinity.sample.ui.screens.rememberFaceTools
import com.trinity.sample.ui.screens.SavedGuide
import com.trinity.sample.ui.screens.addSamples
import com.trinity.sample.ui.screens.copyDraft
import com.trinity.sample.ui.screens.discardDraft
import com.trinity.sample.ui.screens.discardVideo
import com.trinity.sample.ui.screens.renameDraft
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.coverPicture
import com.trinity.sample.ui.viewmodel.importMedia
import com.trinity.sample.ui.viewmodel.openSaving
import kotlinx.coroutines.delay

object TrinityRoutes {
    const val PROJECTS = "projects"
    const val RECORD = "record"
    const val EDITOR = "editor"
    const val MUSIC = "music"
    const val EXPORT = "export"
    /** The save screen for the running or last save, whichever project it is of. */
    const val SAVING = "saving"
}

class MainActivity : ComponentActivity() {
    /** Above 0 after a tap on the notification about saving. */
    private val openSave = mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(SaveService.EXTRA_OPEN_SAVE, false)) openSave.intValue++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.getBooleanExtra(SaveService.EXTRA_OPEN_SAVE, false)) openSave.intValue++
        // The studio is dark on every phone, so the clock and the battery are always white.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            TrinityTheme {
                val navController = rememberNavController()
                val viewModel: StudioViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                val removed by viewModel.bin.hidden.collectAsStateWithLifecycle()
                val lastRemoved by viewModel.bin.last.collectAsStateWithLifecycle()
                val savedGuide = remember { SavedGuide(applicationContext) }
                val guide = remember { FirstVideoGuide(savedGuide) }
                val route = navController.currentBackStackEntryAsState().value?.destination?.route

                val galleryImportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickMultipleVisualMedia(MAX_PICKED)
                ) { uris ->
                    if (uris.isNotEmpty()) {
                        viewModel.startNewProject()
                        viewModel.importMedia(uris) { ok ->
                            if (ok) navController.navigate(TrinityRoutes.EDITOR)
                        }
                    }
                }

                // A tap on the notification opens the running save or its result.
                LaunchedEffect(openSave.intValue, state.save != null) {
                    if (openSave.intValue > 0 && state.save != null) {
                        openSave.intValue = 0
                        navController.navigate(TrinityRoutes.SAVING) { launchSingleTop = true }
                    }
                }

                LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
                    viewModel.voice.stop()
                    viewModel.player.pause()
                    viewModel.saveNow()
                }

                LaunchedEffect(state.statusToast) {
                    if (state.statusToast != null) {
                        delay(2200L)
                        viewModel.clearToast()
                    }
                }

                GuidedFirstVideo(state, viewModel, guide, route) {
                    NavHost(
                        navController = navController,
                        startDestination = TrinityRoutes.PROJECTS
                    ) {
                        composable(TrinityRoutes.PROJECTS) {
                            val drafts = state.drafts.filterNot { it.id in removed }
                            val begun = drafts.find { it.id == guide.projectId }
                            ProjectsScreen(
                                state = state.copy(drafts = drafts, recentExports = state.recentExports.filterNot { it.path in removed }),
                                onStartRecord = { ratio ->
                                    viewModel.startNewProject(ratio)
                                    navController.navigate(TrinityRoutes.RECORD)
                                },
                                onImportGallery = {
                                    galleryImportLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo, isOrderedSelection = true)
                                    )
                                },
                                onOpenDraft = { draft ->
                                    viewModel.loadDraft(draft)
                                    navController.navigate(TrinityRoutes.EDITOR)
                                },
                                onDuplicateDraft = { id -> drafts.find { it.id == id }?.let(viewModel::copyDraft) },
                                onDeleteDraft = viewModel::discardDraft,
                                onWatch = { path -> watchVideo(this@MainActivity, path) },
                                onShare = { path -> shareVideo(this@MainActivity, path) },
                                onDeleteExport = { path -> viewModel.discardVideo(path, state.recentExports.find { it.path == path }?.name.orEmpty()) },
                                onRenameDraft = viewModel::renameDraft,
                                undoName = lastRemoved?.name,
                                onUndoDelete = viewModel.bin::undo,
                                guide = when {
                                    begun != null -> GuideOffer.GO_ON
                                    guide.isOffered && drafts.isEmpty() -> GuideOffer.FIRST
                                    else -> GuideOffer.QUIET
                                },
                                onGuide = {
                                    if (begun != null) viewModel.loadDraft(begun) else {
                                        viewModel.startNewProject()
                                        guide.start(viewModel.uiState.value.activeDraftId)
                                    }
                                    navController.navigate(TrinityRoutes.EDITOR)
                                },
                                onDeclineGuide = guide::end,
                                onOpenSave = { navController.navigate(TrinityRoutes.SAVING) },
                                coverOf = viewModel::coverPicture
                            )
                        }
                        composable(TrinityRoutes.RECORD) {
                            RecordScreen(
                                viewModel = viewModel,
                                onBackToHub = { navController.popBackStack() },
                                onOpenEditor = { navController.navigate(TrinityRoutes.EDITOR) },
                                onOpenMusic = { navController.navigate(TrinityRoutes.MUSIC) },
                                faceTools = rememberFaceTools(),
                                backdropTools = rememberBackdropTools()
                            )
                        }
                        composable(TrinityRoutes.EDITOR) {
                            EditorScreen(
                                state = state,
                                viewModel = viewModel,
                                onBack = {
                                    viewModel.saveNow()
                                    navController.popBackStack()
                                },
                                onOpenMusicPicker = { navController.navigate(TrinityRoutes.MUSIC) },
                                onOpenExport = {
                                    viewModel.openSaving()
                                    navController.navigate(TrinityRoutes.EXPORT)
                                }
                            )
                        }
                        composable(TrinityRoutes.MUSIC) {
                            MusicScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        listOf(TrinityRoutes.EXPORT, TrinityRoutes.SAVING).forEach { route ->
                            composable(route) {
                                ExportScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onNewProject = {
                                        navController.popBackStack(TrinityRoutes.PROJECTS, inclusive = false)
                                    },
                                    isWatching = route == TrinityRoutes.SAVING
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = state.statusToast != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 68.dp)
                    ) {
                        state.statusToast?.let { msg ->
                            StudioToastBanner(message = msg)
                        }
                    }
                }
            }
        }
    }
}

private const val MAX_PICKED = 30

/** Puts the guided first video over [content] while it is being made. */
@Composable
internal fun GuidedFirstVideo(
    state: StudioUiState, viewModel: StudioViewModel, guide: FirstVideoGuide, route: String?, content: @Composable BoxScope.() -> Unit
) {
    val targets = remember { SpotlightTargets() }
    var isDone by rememberSaveable { mutableStateOf(false) }
    val next = guide.step(state.activeDraftId, state.project, (state.save as? SaveState.Done)?.projectId == guide.projectId && guide.projectId != null)
    var step by remember { mutableStateOf(next) }
    // The first letter already makes a title, and clearing an old one takes it away, but the user is still typing.
    val isWriting = targets.find(listOf("panel_text", "panel_caption")) != null
    LaunchedEffect(next, state.project, isWriting) {
        if (isWriting) return@LaunchedEffect
        // Not in the middle of a movement of the finger.
        if (step != null && next != null && step != next) delay(700L)
        step = next
        if (next == GuideStep.DONE) {
            isDone = true
            guide.end()
        }
    }
    val place = when (route) {
        TrinityRoutes.EDITOR -> GuidePlace.EDITOR
        TrinityRoutes.MUSIC -> GuidePlace.MUSIC
        TrinityRoutes.EXPORT -> GuidePlace.SAVE
        else -> null
    }
    // Android can build the screen again, such as for another text size. What the user has open then stays open.
    var prepared by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(step, route) {
        if (route == null || step == null || prepared == "$step $route") return@LaunchedEffect
        prepared = "$step $route"
        if (place != GuidePlace.EDITOR) return@LaunchedEffect
        when (step) {
            // The handles are there at once, with the first one in the middle of the screen.
            GuideStep.TRIM -> viewModel.uiState.value.clips.firstOrNull()?.let {
                viewModel.player.seekTo(0L)
                viewModel.select(ItemRef(ItemKind.CLIP, it.id))
            }
            GuideStep.WORDS, GuideStep.MUSIC, GuideStep.SAVE -> viewModel.select(null)
            else -> Unit
        }
    }
    val shown = if (isDone) GuideStep.DONE else step?.takeIf { it != GuideStep.DONE }
    CompositionLocalProvider(LocalSpotlight provides targets.takeIf { shown != null }) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (shown != null && place != null && (!isWriting || step == GuideStep.WORDS && next == GuideStep.WORDS) && !state.isImporting && state.save !is SaveState.Working) {
                GuideOverlay(shown, place, targets, viewModel::addSamples) {
                    isDone = false
                    guide.end()
                }
            }
        }
    }
}
