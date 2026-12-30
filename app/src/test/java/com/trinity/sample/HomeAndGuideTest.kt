package com.trinity.sample

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.repository.SampleScenes.Scene
import com.trinity.sample.domain.engine.GuideStep
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.ui.components.LocalSpotlight
import com.trinity.sample.ui.components.SpotlightTargets
import com.trinity.sample.ui.screens.EditorPanel
import com.trinity.sample.ui.screens.GuideOffer
import com.trinity.sample.ui.screens.GuideOverlay
import com.trinity.sample.ui.screens.GuidePlace
import com.trinity.sample.ui.screens.ProjectsScreen
import com.trinity.sample.ui.screens.SampleEditor
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The home screen and the guided first video: what they do, and pictures of them to look at. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeAndGuideTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun loadPictures() {
        android.graphics.BitmapFactory.decodeFile(ShellSamples.files[0].path)
    }

    private val events = mutableListOf<String>()

    private fun draft(i: Int, title: String = "Holiday $i") = ProjectDraft(
        id = "d$i", title = title,
        snapshot = ShellSamples.simple.copy(clips = ShellSamples.simple.clips.let { it.drop(i % 3) + it.take(i % 3) })
    )

    private fun content(rtl: Boolean = false, text: Float = 1f, body: @Composable () -> Unit) = rule.setContent {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr, LocalDensity provides Density(LocalDensity.current.density, text)
        ) { TrinityTheme { body() } }
    }

    private fun home(drafts: List<ProjectDraft>, guide: GuideOffer = GuideOffer.QUIET, undoName: String? = null, rtl: Boolean = false, text: Float = 1f) =
        content(rtl, text) {
            ProjectsScreen(
                StudioUiState(drafts = drafts), {}, {}, { events += "open ${it.id}" }, { events += "copy $it" }, { events += "delete $it" }, {}, {}, {},
                onRenameDraft = { d, name -> events += "rename ${d.id} $name" }, undoName = undoName, onUndoDelete = { events += "undo" },
                guide = guide, onGuide = { events += "guide" }, onDeclineGuide = { events += "decline" }
            )
        }

    private fun picture(name: String) {
        Thread.sleep(500)
        rule.waitForIdle()
        rule.save("shell_$name")
    }

    @Test
    fun `one tap goes on with the last project`() {
        home(listOf(draft(1, "By the sea"), draft(2), draft(3), draft(4)))
        picture("home")
        rule.onNodeWithTag("draft_card_d1").performClick()
        assertEquals(listOf("open d1"), events)
    }

    /** Renaming is not touched here: a text field in a dialog never comes to rest on the test machine. */
    @Test
    fun `a project is copied and deleted from its menu, and deleting can be undone`() {
        home(listOf(draft(1)), undoName = "Old trip")
        rule.onNodeWithTag("project_menu_d1").performClick()
        rule.onNodeWithText("Rename").assertIsDisplayed()
        rule.onNodeWithText("Make a copy").performClick()
        rule.onNodeWithTag("project_menu_d1").performClick()
        rule.onNodeWithText("Delete").performClick()
        picture("home_undo")
        rule.onNodeWithTag("undo_delete").performClick()
        assertEquals(listOf("copy d1", "delete d1", "undo"), events)
    }

    @Test
    fun `search is there only with many projects`() {
        var drafts by mutableStateOf(List(12) { draft(it) })
        content { ProjectsScreen(StudioUiState(drafts = drafts), {}, {}, { events += it.id }, {}, {}, {}, {}, {}) }
        rule.onNodeWithTag("all_projects_button").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithTag("project_search").assertCountEquals(0)
        rule.runOnIdle { drafts = drafts + draft(12, "Wedding") }
        rule.onNodeWithTag("project_search").performTextInput("wedd")
        rule.waitForIdle()
        picture("home_search")
        rule.onNodeWithTag("project_menu_d12").assertIsDisplayed()
        rule.onNodeWithTag("project_search").performTextReplacement("nothing like this")
        rule.onNodeWithText("No project has that name").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `the first start invites and can be declined`() {
        home(emptyList(), GuideOffer.FIRST)
        picture("home_first_small")
        rule.onNodeWithTag("guide_card").performClick()
        rule.onNodeWithTag("guide_decline").performClick()
        assertEquals(listOf("guide", "decline"), events)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun homeRightToLeftLargeText() {
        home(listOf(draft(1), draft(2)), rtl = true, text = 1.6f)
        picture("home_rtl_large")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun firstLargeText() {
        home(emptyList(), GuideOffer.FIRST, text = 1.6f)
        picture("home_first_large")
        rule.onNodeWithTag("hero_new_project_button").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun homeLandscape() {
        home(listOf(draft(1), draft(2)))
        picture("home_landscape")
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun homeTablet() {
        home(listOf(draft(1), draft(2), draft(3)))
        picture("home_tablet")
    }

    @Composable
    private fun Guided(step: GuideStep, project: EditorSnapshot, selection: ItemRef? = null, panel: EditorPanel? = null) {
        val targets = remember { SpotlightTargets() }
        CompositionLocalProvider(LocalSpotlight provides targets) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                SampleEditor(project, selection, panel, frame = ShellSamples.picture(Scene.SEA), positionMs = 0L)
                GuideOverlay(step, GuidePlace.EDITOR, targets, { events += "samples" }, { events += "skip" })
            }
        }
    }

    @Test
    fun `the first step offers pictures of our own and can be skipped`() {
        content { Guided(GuideStep.PICK, EditorSnapshot()) }
        picture("guide_pick")
        rule.onNodeWithTag("guide_samples").performClick()
        rule.onNodeWithTag("guide_skip").performClick()
        assertEquals(listOf("samples", "skip"), events)
    }

    @Test
    fun guideTrim() {
        content { Guided(GuideStep.TRIM, ShellSamples.simple, ItemRef(ItemKind.CLIP, "c1")) }
        picture("guide_trim")
        rule.onNodeWithTag("trim_start").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun guideWordsRightToLeftLargeText() {
        content(rtl = true, text = 1.6f) { Guided(GuideStep.WORDS, ShellSamples.simple) }
        picture("guide_words_rtl_large")
        // The tool was outside the screen with such large letters.
        rule.onNodeWithTag("tool_text").assertIsDisplayed()
        rule.onNodeWithTag("guide_skip").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun guideMusicLandscape() {
        content { Guided(GuideStep.MUSIC, ShellSamples.simple) }
        picture("guide_music_landscape")
        rule.onNodeWithTag("guide_skip").assertIsDisplayed()
    }

    @Test
    fun guidePanelAndEnd() {
        var step by mutableStateOf(GuideStep.WORDS)
        content { Guided(step, ShellSamples.simple, panel = EditorPanel.TEXT) }
        rule.onNodeWithText("Type something, then tap the tick.").assertIsDisplayed()
        rule.runOnIdle { step = GuideStep.DONE }
        picture("guide_done")
        rule.onNodeWithTag("guide_done").performClick()
        assertTrue("skip" in events)
    }
}
