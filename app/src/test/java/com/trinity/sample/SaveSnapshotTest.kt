package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.Cover
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.Platform
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.repository.ExportResult
import com.trinity.sample.engine.SavePart
import com.trinity.sample.engine.SaveState
import com.trinity.sample.engine.SavedVideo
import com.trinity.sample.ui.components.SafeAreaGuide
import com.trinity.sample.ui.components.SafeAreaGuides
import com.trinity.sample.ui.screens.CoverPage
import com.trinity.sample.ui.screens.ExportLayout
import com.trinity.sample.ui.screens.PartPage
import com.trinity.sample.ui.screens.PremiumPage
import com.trinity.sample.ui.screens.ProjectsScreen
import com.trinity.sample.ui.screens.SampleProject
import com.trinity.sample.ui.screens.SaveActions
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.SaveChoice
import com.trinity.sample.ui.viewmodel.StudioUiState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the save screen and its pages to app/build/reports/visual_tests/, and taps what matters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SaveSnapshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val idle = StudioUiState(activeDraftId = "a", projectTitle = "Making chai", project = SampleProject, exportProfile = Platform.TIKTOK.settings(ExportProfile()), saveChoice = SaveChoice(listOf(Platform.TIKTOK)))

    /** An evening street, drawn here so that no picture has to be shipped. */
    private val picture: Bitmap by lazy {
        Bitmap.createBitmap(540, 960, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 0f, 0f, 960f, intArrayOf(0xFF27305E.toInt(), 0xFFB5527A.toInt(), 0xFFF6A45C.toInt(), 0xFF3A2030.toInt()), floatArrayOf(0f, 0.45f, 0.68f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, 540f, 960f, paint)
            paint.shader = null
            paint.color = 0xFFFFE3A8.toInt()
            canvas.drawCircle(360f, 560f, 62f, paint)
            paint.color = 0xFF251628.toInt()
            listOf(0f to 470f, 90f to 540f, 190f to 610f, 400f to 640f, 470f to 520f).forEach { (x, y) -> canvas.drawRect(x, y, x + 88f, 960f, paint) }
            canvas.drawCircle(290f, 640f, 40f, paint)
            canvas.drawRoundRect(240f, 684f, 340f, 960f, 40f, 40f, paint)
        }
    }

    private fun snap(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File(File("build/reports/visual_tests").apply { mkdirs() }, "save_$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        assertTrue(file.length() > 1024L)
    }

    @Composable
    private fun Look(rtl: Boolean = false, text: Float = 1f, content: @Composable () -> Unit) = TrinityTheme {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalDensity provides Density(LocalDensity.current.density, text), content = content
        )
    }

    @Composable
    private fun Film() = Image(picture.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)

    private fun show(
        state: StudioUiState, rtl: Boolean = false, text: Float = 1f, choices: SaveActions = SaveActions(), can4k: Boolean = true,
        isHere: (Platform) -> Boolean = { true }, onSave: () -> Unit = {}, onStop: () -> Unit = {}, onShare: (String) -> Unit = {}
    ) = rule.setContent {
        Look(rtl, text) { ExportLayout(state, picture, {}, {}, onSave, onStop, {}, onShare, {}, choices, can4k, true, isHere) { Film() } }
    }

    private fun saving(progress: Float, left: Int?, video: Int = 1, videos: Int = 1) = SaveState.Working("a", "Making chai", progress, left, video, videos)

    private fun done(vararg places: Platform, warnings: List<String> = emptyList()) =
        SaveState.Done("a", "Making chai", listOf(SavedVideo(places.toList(), ExportResult("/x/chai.mp4", 18_400_000L, 18_000L, true, warnings))))

    @Test
    fun places() {
        var place: Platform? = null
        var saves = 0
        show(idle, choices = SaveActions(onPlace = { place = it }), onSave = { saves++ })
        snap("places")
        rule.onNodeWithTag("place_reels").performClick()
        assertEquals(Platform.REELS, place)
        rule.onNodeWithTag("start_export_button").performClick()
        assertEquals(1, saves)
    }

    @Test
    fun hints() {
        val wide = SampleProject.copy(canvasConfig = CanvasConfig(AspectRatioPreset.LANDSCAPE_16_9), clips = SampleProject.clips.map { it.copy(durationMs = 300_000L, trimEndMs = 300_000L) })
        var limit: Long? = null
        var shape: Platform? = null
        show(idle.copy(project = wide, saveChoice = SaveChoice(listOf(Platform.WHATSAPP))), choices = SaveActions(onPart = { limit = it }, onShape = { shape = it }))
        snap("hints")
        rule.onNodeWithTag("hint_part").performScrollTo().performClick()
        rule.onNodeWithTag("hint_shape").performScrollTo().performClick()
        assertEquals(90_000L, limit)
        assertEquals(Platform.WHATSAPP, shape)
    }

    @Test
    fun quality() {
        var asked = 0
        show(idle, choices = SaveActions(onPremium = { asked++ }))
        rule.onNodeWithTag("export_more").performScrollTo().performClick()
        rule.onNodeWithTag("hevc_switch").performScrollTo()
        snap("quality")
        rule.onNodeWithTag("export_res_4K").performScrollTo().performClick()
        rule.onNodeWithTag("several_switch").performScrollTo().performClick()
        assertEquals("4K and several places lead to the Premium page", 2, asked)
    }

    @Test
    fun fourKThatThePhoneCannotMakeIsNotOffered() {
        show(idle.copy(isPremium = true), can4k = false)
        rule.onNodeWithTag("export_more").performScrollTo().performClick()
        rule.onNodeWithTag("export_res_4K").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun severalPlaces() {
        show(idle.copy(isPremium = true, saveChoice = SaveChoice(listOf(Platform.TIKTOK, Platform.REELS, Platform.YOUTUBE), true)))
        snap("several")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun smallPhone() {
        show(idle)
        rule.onNodeWithTag("start_export_button").assertIsDisplayed()
        snap("small")
    }

    @Test
    fun largeText() {
        show(idle, text = 1.6f)
        snap("large_text")
        rule.onNodeWithTag("export_more").performScrollTo().performClick()
        rule.onNodeWithTag("export_res_4K").performScrollTo()
        snap("large_text_quality")
    }

    @Test
    fun rightToLeft() {
        show(idle.copy(saveChoice = SaveChoice(listOf(Platform.YOUTUBE), part = SavePart(1_000, 5_000))), rtl = true)
        snap("rtl")
    }

    @Test
    fun whileSaving() {
        var stops = 0
        show(idle.copy(save = saving(0.62f, 40, 2, 3)), onStop = { stops++ })
        snap("saving")
        rule.onNodeWithTag("keep_editing_button").assertIsDisplayed()
        rule.onNodeWithTag("cancel_export_button").performClick()
        assertEquals(1, stops)
    }

    @Test
    fun anotherProjectIsSaving() {
        show(idle.copy(save = SaveState.Working("other", "Holiday")))
        rule.onNodeWithText("Holiday", substring = true).assertExists()
        rule.onNodeWithTag("start_export_button").assertIsNotEnabled()
        snap("other_saving")
    }

    @Test
    fun saved() {
        var opened: Pair<String, Platform>? = null
        show(idle.copy(save = done(Platform.TIKTOK).copy(hasCover = true)), choices = SaveActions(onOpenIn = { path, place -> opened = path to place }))
        snap("done")
        rule.onNodeWithTag("open_in_tiktok").performClick()
        assertEquals("/x/chai.mp4" to Platform.TIKTOK, opened)
        rule.onNodeWithTag("share_video_button").assertIsDisplayed()
    }

    @Test
    fun savedButTheAppIsMissing() {
        var shared: String? = null
        show(idle.copy(save = done(Platform.TIKTOK, warnings = listOf("This phone cannot save 1080p here, so the video is 720p."))), isHere = { false }, onShare = { shared = it })
        snap("done_app_missing")
        rule.onNodeWithTag("open_in_tiktok").assertDoesNotExist()
        rule.onNodeWithTag("share_video_button").performClick()
        assertEquals("/x/chai.mp4", shared)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun savedForSeveralOnASmallPhone() {
        val videos = listOf(
            SavedVideo(listOf(Platform.TIKTOK, Platform.REELS), ExportResult("/x/1.mp4", 18_400_000L, 18_000L, true)),
            SavedVideo(listOf(Platform.YOUTUBE), ExportResult("/x/2.mp4", 18_400_000L, 18_000L, true))
        )
        show(idle.copy(save = SaveState.Done("a", "Making chai", videos)), text = 1.3f)
        snap("done_several_small")
    }

    @Test
    fun failed() {
        show(idle.copy(save = SaveState.Failed("a", "Making chai", "Not enough free space on the phone. Free up about 340 MB, or choose a smaller quality.")))
        snap("failed")
        rule.onNodeWithTag("retry_export_button").assertIsDisplayed()
    }

    @Composable
    private fun Part(part: SavePart?, onPart: (SavePart?) -> Unit = {}) =
        PartPage(SampleProject, picture, part, { 4_000L }, false, onPart, {}, {}, {}, {}) { Film() }

    @Test
    fun part() {
        var part: SavePart? = SavePart(2_000, 7_000)
        rule.setContent { Look { Part(part) { part = it } } }
        snap("part")
        rule.onNodeWithTag("part_strip").performTouchInput {
            // From the left handle to the far left end.
            val total = SampleProject.totalDurationMs
            val edge = 18f * density
            down(androidx.compose.ui.geometry.Offset(edge + (width - 2 * edge) * 2_000 / total, height / 2f))
            moveBy(androidx.compose.ui.geometry.Offset(-viewConfiguration.touchSlop * 2, 0f))
            moveTo(androidx.compose.ui.geometry.Offset(0f, height / 2f))
            up()
        }
        assertEquals(0L, part?.startMs)
        assertEquals(7_000L, part?.endMs)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun partOnASmallPhoneRightToLeft() {
        rule.setContent { Look(rtl = true) { Part(SavePart(2_000, 7_000)) } }
        snap("part_small_rtl")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun partOnASmallPhoneWithLargeText() {
        rule.setContent { Look(text = 1.6f) { Part(null) } }
        rule.onNodeWithTag("part_done").assertIsDisplayed()
        snap("part_small_large_text")
    }

    @Test
    fun cover() {
        var made: Cover? = null
        rule.setContent { Look { CoverPage(SampleProject, picture, Cover(3_000L, "How I make chai"), {}, { made = it }, {}) { Film() } } }
        snap("cover")
        rule.onNodeWithTag("cover_done").performClick()
        assertEquals("How I make chai", made?.text)
        assertEquals(3_000L, made?.atMs)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun coverOnASmallPhoneWithLargeText() {
        rule.setContent { Look(text = 1.6f) { CoverPage(SampleProject, picture, Cover(0L, "Chai"), {}, {}, {}) { Film() } } }
        rule.onNodeWithTag("cover_done").assertIsDisplayed()
        snap("cover_small_large_text")
    }

    @Test
    fun premium() {
        rule.setContent { Look { PremiumPage(picture, false, {}, {}) } }
        snap("premium")
    }

    @Test
    fun chipAtHome() {
        var opened = 0
        rule.setContent {
            Look {
                ProjectsScreen(
                    StudioUiState(drafts = listOf(ProjectDraft(id = "a", title = "Making chai", snapshot = SampleProject)), save = saving(0.4f, 60)),
                    {}, {}, {}, {}, {}, {}, {}, {}, onOpenSave = { opened++ }, coverOf = { picture }
                )
            }
        }
        snap("chip_home")
        rule.onNodeWithTag("saving_chip").performClick()
        assertEquals(1, opened)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun guide() {
        rule.setContent {
            Look {
                Box(Modifier.fillMaxSize()) {
                    Film()
                    SafeAreaGuide(Platform.TIKTOK)
                }
            }
        }
        snap("guide_tiktok")
    }

    @Test
    fun guidesAreSwitchedOnThePreview() {
        rule.setContent { Look { SafeAreaGuides(SampleProject, isChoosing = true) } }
        rule.onNodeWithTag("guide_button").performClick()
        rule.onNodeWithText("Shorts").performClick()
        rule.onNodeWithContentDescription("Shorts puts", substring = true).assertExists()
    }

    @Test
    fun wideVideosHaveNoGuides() {
        rule.setContent { Look { SafeAreaGuides(SampleProject.copy(canvasConfig = CanvasConfig(AspectRatioPreset.LANDSCAPE_16_9)), isChoosing = true) } }
        rule.onNodeWithTag("guide_button").assertDoesNotExist()
    }
}
