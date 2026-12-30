package com.trinity.sample

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.ui.screens.EditorScreen
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A user adds, changes and removes a title in the real editor. Only the C++ engine is left out. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xxhdpi", shadows = [NoEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TitleFlowTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var viewModel: StudioViewModel
    private val titles get() = viewModel.uiState.value.project.textOverlays

    @Before
    fun open() {
        viewModel = StudioViewModel(ApplicationProvider.getApplicationContext<Application>())
        viewModel.addClip(MediaClip(id = "c", path = "", durationMs = 20_000L))
        rule.setContent {
            val state by viewModel.uiState.collectAsState()
            TrinityTheme { EditorScreen(state, viewModel, {}, {}, {}) }
        }
    }

    @After
    fun close() = viewModel.player.close()

    private fun tap(tag: String) = rule.onNodeWithTag(tag).performClick()

    private fun addText() {
        rule.onNodeWithTag("tool_text").performScrollTo().performClick()
        tap("tool_add_text")
        rule.waitForIdle()
    }

    @Test
    fun addAndChangeATitle() {
        addText()
        rule.onNodeWithTag("title_field").assertIsDisplayed().assertIsFocused()
        assertEquals("", titles.single().text)
        rule.onNodeWithTag("title_field").performTextInput("Chai")
        rule.onNodeWithTag("title_field").performTextInput(" time")
        assertEquals("Chai time", titles.single().text)
        rule.onNodeWithTag("title_tab_font").performScrollTo().performClick()
        tap("font_anton")
        assertEquals("anton", titles.single().look!!.fontId)
        tap("undo_button")
        assertEquals("lexend", titles.single().look!!.fontId)
        tap("panel_done")
        rule.waitForIdle()
        rule.onAllNodesWithTag("title_field").assertCountEquals(0)
        // It stays chosen, and its first tool brings the panel back.
        tap("tool_edit_text")
        rule.onNodeWithTag("title_field").assertIsDisplayed()
        tap("panel_done")
        rule.waitForIdle()
        // Two taps on the video do too.
        val box = rule.onNodeWithTag("picture_${titles.single().id}")
        box.performTouchInput { down(center); up(); down(center); up() }
        rule.onNodeWithTag("title_field").assertIsDisplayed()
        // Undo of everything takes the title and its panel away.
        tap("undo_button")
        rule.waitForIdle()
        assertTrue(titles.isEmpty())
        rule.onAllNodesWithTag("title_field").assertCountEquals(0)
    }

    @Test
    fun aTitleWithoutWordsIsNotKept() {
        addText()
        tap("panel_done")
        rule.waitForIdle()
        assertTrue(titles.isEmpty())
        viewModel.undo()
        assertTrue("only the clip was there to undo", viewModel.uiState.value.clips.isEmpty())
    }

    @Test
    fun aTitleElsewhereIsShownWhileItIsEdited() {
        addText()
        rule.onNodeWithTag("title_field").performTextInput("Early")
        tap("panel_done")
        rule.waitForIdle()
        viewModel.player.seekTo(15_000L)
        rule.waitForIdle()
        tap("tool_edit_text")
        rule.waitForIdle()
        assertTrue("${viewModel.player.positionMs.value}", viewModel.player.positionMs.value in titles.single().let { it.startMs until it.endMs })
    }

    @Test
    fun aDrawnStickerHasItsColour() {
        rule.onNodeWithTag("tool_stickers").performScrollTo().performClick()
        rule.onNodeWithTag("stickers_shapes").performScrollTo().performClick()
        rule.onNodeWithTag("sticker_shape:arrow").performClick()
        assertEquals("shape:arrow", viewModel.uiState.value.project.stickers.single().glyph)
        rule.onNodeWithTag("stickers_faces").performScrollTo().performClick()
        rule.onNodeWithTag("sticker_😂").performClick()
        tap("panel_done")
        rule.waitForIdle()
        rule.onAllNodesWithTag("tool_sticker_colour").assertCountEquals(0)
        viewModel.select(ItemRef(ItemKind.STICKER, viewModel.uiState.value.project.stickers.first().id))
        rule.waitForIdle()
        tap("tool_sticker_colour")
        rule.onNodeWithTag("colour_#FF3B5C").performScrollTo().performClick()
        assertEquals("#FF3B5C", viewModel.uiState.value.project.stickers.first().colorHex)
    }
}
