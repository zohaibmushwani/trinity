package com.trinity.sample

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.trinity.sample.ui.components.StudioToastBanner
import com.trinity.sample.ui.components.shareVideo
import com.trinity.sample.ui.components.watchVideo
import com.trinity.sample.ui.screens.EditorScreen
import com.trinity.sample.ui.screens.ExportScreen
import com.trinity.sample.ui.screens.MusicScreen
import com.trinity.sample.ui.screens.ProjectsScreen
import com.trinity.sample.ui.screens.RecordScreen
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay

object TrinityRoutes {
    const val PROJECTS = "projects"
    const val RECORD = "record"
    const val EDITOR = "editor"
    const val MUSIC = "music"
    const val EXPORT = "export"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The studio is dark on every phone, so the clock and the battery are always white.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            TrinityTheme {
                val navController = rememberNavController()
                val viewModel: StudioViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                val galleryImportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        viewModel.startNewProject()
                        viewModel.importVideoUri(uri) { ok ->
                            if (ok) navController.navigate(TrinityRoutes.EDITOR)
                        }
                    }
                }

                LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
                    viewModel.player.pause()
                    viewModel.saveNow()
                }

                LaunchedEffect(state.statusToast) {
                    if (state.statusToast != null) {
                        delay(2200L)
                        viewModel.clearToast()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = TrinityRoutes.PROJECTS
                    ) {
                        composable(TrinityRoutes.PROJECTS) {
                            ProjectsScreen(
                                state = state,
                                onStartRecord = { ratio ->
                                    viewModel.startNewProject(ratio)
                                    navController.navigate(TrinityRoutes.RECORD)
                                },
                                onImportGallery = {
                                    galleryImportLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onOpenDraft = { draft ->
                                    viewModel.loadDraft(draft)
                                    navController.navigate(TrinityRoutes.EDITOR)
                                },
                                onDuplicateDraft = viewModel::duplicateDraft,
                                onDeleteDraft = viewModel::deleteDraft,
                                onWatch = { path -> watchVideo(this@MainActivity, path) },
                                onShare = { path -> shareVideo(this@MainActivity, path) },
                                onDeleteExport = viewModel::deleteExport
                            )
                        }
                        composable(TrinityRoutes.RECORD) {
                            RecordScreen(
                                viewModel = viewModel,
                                onBackToHub = { navController.popBackStack() },
                                onOpenEditor = { navController.navigate(TrinityRoutes.EDITOR) },
                                onOpenMusic = { navController.navigate(TrinityRoutes.MUSIC) }
                            )
                        }
                        composable(TrinityRoutes.EDITOR) {
                            EditorScreen(
                                state = state,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenMusicPicker = { navController.navigate(TrinityRoutes.MUSIC) },
                                onOpenExport = { navController.navigate(TrinityRoutes.EXPORT) }
                            )
                        }
                        composable(TrinityRoutes.MUSIC) {
                            MusicScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(TrinityRoutes.EXPORT) {
                            ExportScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onNewProject = {
                                    navController.popBackStack(TrinityRoutes.PROJECTS, inclusive = false)
                                }
                            )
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
