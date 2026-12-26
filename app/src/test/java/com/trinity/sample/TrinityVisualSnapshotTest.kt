package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.ui.components.MultiTrackTimeline
import com.trinity.sample.ui.screens.AdjustPanel
import com.trinity.sample.ui.screens.CanvasPanel
import com.trinity.sample.ui.screens.EditClipPanel
import com.trinity.sample.ui.screens.EffectsPanel
import com.trinity.sample.ui.screens.FiltersPanel
import com.trinity.sample.ui.screens.ProjectsScreen
import com.trinity.sample.ui.theme.Obsidian
import com.trinity.sample.ui.theme.StudioSurfaceHigh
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
                    onDeleteExport = {}
                )
            }
        }
        saveRootPng("screen_projects_hub")
    }

    @Test
    fun renderTimelineAndProToolPanels() {
        val clip1 = MediaClip(id = "c1", path = "", displayName = "Intro", durationMs = 4200L, speedCurve = SpeedCurvePreset.HERO)
        val clip2 = MediaClip(id = "c2", path = "", displayName = "Street", durationMs = 5800L)
        val filters = listOf(
            FilterPreset("original", "Original", "", null, null),
            FilterPreset("baixue", "Snow", "baixue", null, "filter/baixue/snow/snow.png"),
            FilterPreset("chengshi", "Urban", "chengshi", null, "filter/chengshi/lut_149/lut_149.png")
        )
        val effects = listOf(
            EffectPreset(1, "Flash", "FlashWhite", "effect/flashWhite", "#23BDB1", Color(0xFF23BDB1), GlEffectType.FLASH_WHITE),
            EffectPreset(2, "Glitch", "SkinNeedling", "effect/skinNeedling", "#FF3B5C", Color(0xFFFF3B5C), GlEffectType.GLITCH),
            EffectPreset(3, "70s", "70s", "effect/70s", "#FFB84D", Color(0xFFFFB84D), GlEffectType.VINTAGE_70S)
        )
        val music = MusicTrack(title = "Trinity Beat", artist = "Sample", path = "", durationMs = 15000L)
        val peaks = List(60) { i -> (0.25f + 0.7f * kotlin.math.abs(kotlin.math.sin(i * 0.45))).toFloat() }

        composeRule.setContent {
            TrinityTheme {
                Column(modifier = Modifier.background(Obsidian).padding(12.dp)) {
                    MultiTrackTimeline(
                        clips = listOf(clip1, clip2),
                        selectedClipIndex = 0,
                        effects = emptyList(),
                        textOverlays = emptyList(),
                        captions = emptyList(),
                        stickers = emptyList(),
                        pipOverlays = emptyList(),
                        selectedMusic = music,
                        bgmPeaks = peaks,
                        voiceovers = emptyList(),
                        beatMarkersMs = listOf(1800L, 4200L, 6800L),
                        playheadMs = 2400L,
                        totalDurationMs = 10000L,
                        onSelectClip = {},
                        onSeekMs = {},
                        onBeatMarkerClick = {}
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(color = StudioSurfaceHigh) {
                        Column {
                            EditClipPanel(
                                clip = clip1, clipCount = 2, selectedClipIndex = 0,
                                onSplit = {}, onFreezeFrame = {}, onDuplicate = {},
                                onMoveLeft = {}, onMoveRight = {}, onToggleMute = {},
                                onReplaceClip = {}, onDeleteClip = {},
                                onSetSpeed = {}, onSetSpeedCurve = {}, onSetTransition = {}
                            )
                            CanvasPanel(
                                config = CanvasConfig(AspectRatioPreset.PORTRAIT_9_16, CanvasScaleMode.BLUR_BG),
                                onSetAspectRatio = {}, onSetScaleMode = {}, onSetBlurIntensity = {}, onSetBackground = { _, _ -> }
                            )
                            FiltersPanel(filters, "chengshi", 0.8f, {}, {})
                            EffectsPanel(effects, 1, {}, {}, {})
                            AdjustPanel(ColorAdjustments(contrast = 1.15f, saturation = 1.2f), {}, {})
                        }
                    }
                }
            }
        }
        saveRootPng("screen_editor_timeline_and_panels")
    }
}
