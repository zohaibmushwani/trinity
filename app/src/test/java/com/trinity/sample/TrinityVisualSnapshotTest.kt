package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.ui.screens.CanvasPanel
import com.trinity.sample.ui.screens.EditorPanel
import com.trinity.sample.ui.screens.ExportLayout
import com.trinity.sample.ui.screens.MusicLayout
import com.trinity.sample.ui.screens.ProjectsScreen
import com.trinity.sample.ui.screens.SampleEditor
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Native Robolectric Compose UI visual snapshot tests.
 * Renders real Jetpack Compose screens & pro editor panels at phone resolution and writes PNGs
 * to app/build/reports/visual_tests/ so layout, contrast, spacing, and clipping can be inspected.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrinityVisualSnapshotTest {

    private val clip = ItemRef(ItemKind.CLIP, "c2")

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun saveRootPng(name: String) {
        composeRule.waitForIdle()
        val outDir = File("build/reports/visual_tests").apply { mkdirs() }
        val outFile = File(outDir, "$name.png")
        val view: View = composeRule.activity.window.decorView.rootView
        val w = view.width.coerceAtLeast(1080)
        val h = view.height.coerceAtLeast(1920)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.layout(0, 0, w, h)
        view.draw(canvas)
        outFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bitmap.recycle()
        assertTrue("Expected visual snapshot $name.png to exist and be non-empty", outFile.exists() && outFile.length() > 1024L)
    }

    @Test
    fun renderProjectsHubScreen() {
        val sampleDraft = ProjectDraft(
            id = "d1",
            title = "City Night Reel",
            snapshot = EditorSnapshot(
                clips = listOf(MediaClip(path = "", displayName = "Shot 1", durationMs = 6400L)),
                canvasConfig = CanvasConfig(AspectRatioPreset.PORTRAIT_9_16, CanvasScaleMode.BLUR_BG)
            )
        )
        composeRule.setContent {
            TrinityTheme {
                ProjectsScreen(
                    state = StudioUiState(drafts = listOf(sampleDraft)),
                    onStartRecord = {},
                    onImportGallery = {},
                    onOpenDraft = {},
                    onDuplicateDraft = {},
                    onDeleteDraft = {},
                    onWatch = {},
                    onShare = {},
                    onDeleteExport = {}
                )
            }
        }
        saveRootPng("screen_projects_hub")
    }

    @Test
    fun renderEditor() {
        composeRule.setContent { SampleEditor() }
        saveRootPng("screen_editor")
    }

    @Test
    fun renderEditorWithClipSelected() {
        composeRule.setContent { SampleEditor(selection = clip) }
        composeRule.onNodeWithTag("trim_start").assertExists()
        composeRule.onNodeWithTag("trim_end").assertExists()
        composeRule.onNodeWithTag("tool_split").assertIsDisplayed()
        saveRootPng("screen_editor_clip")
    }

    @Test
    fun renderEditorRightToLeft() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { SampleEditor(selection = clip) }
        }
        saveRootPng("screen_editor_rtl")
    }

    @Test
    fun renderEditorWithLargeText() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) { SampleEditor() }
        }
        saveRootPng("screen_editor_large_text")
    }

    @Test
    fun renderShapePanel() {
        composeRule.setContent {
            SampleEditor(panel = EditorPanel.SHAPE) { _, _ -> CanvasPanel(CanvasConfig(), null, {}, {}, {}, { _, _ -> }) }
        }
        composeRule.onNodeWithTag("panel_done").assertIsDisplayed()
        saveRootPng("screen_editor_shape")
    }

    @Test
    fun renderSaveScreen() {
        composeRule.setContent {
            TrinityTheme {
                ExportLayout(StudioUiState(projectTitle = "Making chai"), null, {}, {}, {}, {}, {}, {}, {}, {})
            }
        }
        composeRule.onNodeWithTag("start_export_button").assertIsDisplayed()
        saveRootPng("screen_save")
    }

    @Test
    fun renderMusicScreen() {
        val song = MusicTrack(id = "m", title = "Morning tabla", artist = "", path = "", durationMs = 62_000L)
        composeRule.setContent {
            TrinityTheme {
                MusicLayout(listOf(song), "m", true, 9_000L, List(300) { it % 7 / 7f }, 0L..30_000L, {}, {}, {}, {}, { _, _ -> })
            }
        }
        composeRule.onNodeWithTag("use_track_m").assertIsDisplayed()
        saveRootPng("screen_music")
    }
}
