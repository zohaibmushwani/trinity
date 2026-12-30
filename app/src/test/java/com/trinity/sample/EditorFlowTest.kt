package com.trinity.sample

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.domain.engine.FirstVideoGuide
import com.trinity.sample.domain.engine.GuideStore
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.ui.screens.EditorScreen
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.finishTitle
import com.trinity.sample.ui.viewmodel.startTitle
import com.trinity.sample.ui.viewmodel.typeTitle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a user does in the real editor where one part of it meets another. Only the C++ engine is left out. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xxhdpi", shadows = [NoEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditorFlowTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel by lazy { StudioViewModel(ApplicationProvider.getApplicationContext<Application>()) }
    private val project get() = viewModel.uiState.value.project

    @After
    fun close() = viewModel.player.close()

    private fun clip(id: String) = viewModel.addClip(MediaClip(id = id, path = "", durationMs = 5000L))

    @Composable
    private fun Editor() {
        val state by viewModel.uiState.collectAsState()
        EditorScreen(state, viewModel, {}, {}, {})
    }

    private fun open() {
        rule.setContent { TrinityTheme { Editor() } }
        rule.waitForIdle()
    }

    private fun tap(tag: String) {
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    private fun tool(name: String) {
        rule.onNodeWithTag("tool_$name").performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test
    fun androidMakesTheEditorWithWhatItKept() {
        // Made by its two arguments, and found by name only when the app runs.
        val made = ViewModelProvider(rule.activity)[StudioViewModel::class.java]
        assertTrue(made.uiState.value.clips.isEmpty())
        made.player.close()
    }

    @Test
    fun withoutAClipTheRowsSayWhatIsMissing() {
        open()
        for (lane in listOf("Add text", "Add sound")) {
            viewModel.clearToast()
            rule.onNodeWithText(lane).performClick()
            rule.waitForIdle()
            assertEquals("Add a clip first", viewModel.uiState.value.statusToast)
            rule.onAllNodesWithTag("panel_handle").assertCountEquals(0)
        }
        assertTrue(project.textOverlays.isEmpty())
    }

    @Test
    fun theCropScreenDoesNotComeBackByItself() {
        clip("a")
        viewModel.select(ItemRef(ItemKind.CLIP, "a"))
        open()
        tool("crop")
        rule.onNodeWithTag("crop_done").assertIsDisplayed()
        viewModel.select(null)
        rule.waitForIdle()
        viewModel.select(ItemRef(ItemKind.CLIP, "a"))
        rule.waitForIdle()
        rule.onAllNodesWithTag("crop_done").assertCountEquals(0)
    }

    @Test
    fun animateGoesToItsOwnClip() {
        clip("a")
        clip("b")
        open()
        viewModel.select(ItemRef(ItemKind.CLIP, "b"))
        rule.waitForIdle()
        assertEquals(0L, viewModel.player.positionMs.value)
        tool("animate")
        assertEquals(5000L, viewModel.player.positionMs.value)
        tap("moment")
        assertEquals(0L, project.clips.last().keyframes.single().timeOffsetMs)
        assertTrue(project.clips.first().keyframes.isEmpty())
    }

    @Test
    fun freezeWaitsUntilTheLineIsOnTheSelectedClip() {
        clip("a")
        clip("b")
        open()
        viewModel.select(ItemRef(ItemKind.CLIP, "b"))
        rule.waitForIdle()
        tool("freeze")
        assertEquals("Move the white line over this clip first", viewModel.uiState.value.statusToast)
        assertEquals(2, project.clips.size)
    }

    @Test
    fun aSelectedEffectOpensItsOwnChoices() {
        clip("a")
        viewModel.edit { it.copy(appliedEffects = listOf(EffectSegment("e", EffectPreset(1, "Shake", "", "", "#FFFFFF"), 3000, 4000))) }
        open()
        viewModel.select(ItemRef(ItemKind.EFFECT, "e"))
        rule.waitForIdle()
        tool("effects")
        assertEquals(3000L, viewModel.player.positionMs.value)
        rule.onNodeWithTag("panel_done").assertIsDisplayed()
        assertEquals(ItemRef(ItemKind.EFFECT, "e"), viewModel.uiState.value.selection)
    }

    @Test
    fun whatIsSeenAtTheEndCanBeTouched() {
        clip("a")
        viewModel.edit { it.copy(stickers = listOf(StickerOverlayItem("s", "🔥", "Fire", startMs = 2000, endMs = 5000))) }
        open()
        viewModel.player.seekTo(5000L)
        rule.waitForIdle()
        rule.onNodeWithTag("picture_s").performClick()
        assertEquals("s", viewModel.uiState.value.selection?.id)
    }

    @Test
    fun anEmptyCaptionLeavesWithItsPanel() {
        clip("a")
        open()
        tool("text")
        tap("tool_caption")
        tap("caption_add")
        assertEquals("", project.captions.single().text)
        tap("panel_done")
        assertTrue(project.captions.isEmpty())
        tap("undo_button")
        assertTrue("only the clip was there to undo", project.clips.isEmpty())
    }

    // --- The guided first video ---

    private class Memory(override var isOver: Boolean = false, override var projectId: String? = null) : GuideStore

    @Test
    fun aTitleCanBeTypedAgainWhileTheGuideIsFurtherOn() {
        viewModel.addClip(MediaClip(id = "a", path = "", durationMs = 9000L, trimStartMs = 500L))
        val id = viewModel.startTitle()
        viewModel.typeTitle(id, "Hello")
        viewModel.finishTitle(id)
        val guide = FirstVideoGuide(Memory()).apply { start(viewModel.uiState.value.activeDraftId) }
        rule.setContent {
            val state by viewModel.uiState.collectAsState()
            TrinityTheme { GuidedFirstVideo(state, viewModel, guide, TrinityRoutes.EDITOR) { Editor() } }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("guide_hint").assertIsDisplayed()
        viewModel.select(ItemRef(ItemKind.TEXT, id))
        rule.waitForIdle()
        tap("tool_edit_text")
        // Nothing lies over the words.
        rule.onAllNodesWithTag("guide_hint").assertCountEquals(0)
        rule.onNodeWithTag("title_field").performTextClearance()
        rule.mainClock.advanceTimeBy(3000)
        rule.waitForIdle()
        rule.onNodeWithTag("title_field").assertIsDisplayed()
        assertNotNull(viewModel.uiState.value.selection)
        rule.onNodeWithTag("title_field").performTextInput("Chai")
        tap("panel_done")
        rule.mainClock.advanceTimeBy(3000)
        rule.waitForIdle()
        assertEquals("Chai", project.textOverlays.single().text)
        rule.onNodeWithTag("guide_hint").assertIsDisplayed()
    }
}
