package com.trinity.sample

import android.Manifest
import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.camera.Recorded
import com.trinity.sample.camera.RecordingEnd
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FlashOption
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.RecordSpeed
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.repository.AssetCatalogRepository
import com.trinity.sample.engine.TileMaker
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.LocalTileMaker
import com.trinity.sample.ui.screens.CameraMarks
import com.trinity.sample.ui.screens.CameraNeed
import com.trinity.sample.ui.screens.CameraNeeded
import com.trinity.sample.ui.screens.CameraStage
import com.trinity.sample.ui.screens.CameraTouch
import com.trinity.sample.ui.screens.LooksTab
import com.trinity.sample.ui.screens.LooksTray
import com.trinity.sample.ui.screens.RecordActions
import com.trinity.sample.ui.screens.RecordControls
import com.trinity.sample.ui.screens.RecordScreen
import com.trinity.sample.ui.screens.RecordSettings
import com.trinity.sample.ui.screens.RecordView
import com.trinity.sample.ui.screens.SongSheet
import com.trinity.sample.ui.screens.cameraTouch
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addRecording
import com.trinity.sample.ui.viewmodel.changeLiveLook
import com.trinity.sample.ui.viewmodel.liveLook
import com.trinity.sample.ui.viewmodel.openDraft
import com.trinity.sample.ui.viewmodel.removeLastClip
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The record screen with a picture in place of the camera, and fingers on it. PNGs go to build/reports/visual_tests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi", shadows = [NoEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val flower: Bitmap by lazy {
        val board = BitmapFactory.decodeFile("../docs/design/screen-glow/screens-editing.jpg")
        Bitmap.createScaledBitmap(Bitmap.createBitmap(board, 680, 122, 150, 267), 720, 1280, true)
    }
    private val small by lazy { Bitmap.createScaledBitmap(flower, 240, 426, true) }
    private val catalog = AssetCatalogRepository(app)
    private val state by lazy { StudioUiState(filters = runBlocking { catalog.loadFilters() }, effects = catalog.effects()) }
    private val clips = EditorSnapshot(clips = listOf(MediaClip(id = "a", durationMs = 4000L), MediaClip(id = "b", durationMs = 7000L)))

    private val calls = mutableListOf<String>()
    private val actions = object : RecordActions {
        override fun back() { calls += "back" }
        override fun music() { calls += "music" }
        override fun flip() { calls += "flip" }
        override fun flash() { calls += "flash" }
        override fun timer() { calls += "timer" }
        override fun looks() { calls += "looks" }
        override fun mic() { calls += "mic" }
        override fun settings() { calls += "settings" }
        override fun speed(speed: RecordSpeed) { calls += speed.label }
        override fun import() { calls += "import" }
        override fun deleteLast() { calls += "delete" }
        override fun undoDelete() { calls += "undo" }
        override fun edit() { calls += "edit" }
        override fun shutter() { calls += "shutter" }
    }

    private object StillTiles : TileMaker {
        override suspend fun effect(type: GlEffectType, picture: Bitmap): List<Bitmap>? = null
        override suspend fun transition(kind: TransitionPreset, from: Bitmap, to: Bitmap): List<Bitmap>? = null
    }

    private var look by mutableStateOf(LiveLook())
    private var isDone = false

    @Composable
    private fun Camera(state: StudioUiState, view: RecordView, tab: LooksTab = LooksTab.FILTERS, comparing: Boolean = false, zoom: Float? = null) = TrinityTheme {
        var open by androidx.compose.runtime.remember { mutableStateOf(tab) }
        CompositionLocalProvider(LocalTileMaker provides StillTiles) {
            Box(Modifier.fillMaxSize().background(StudioBackground)) {
                CameraStage(9f / 16f) {
                    Image(flower.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    CameraMarks(state.showGridGuide, null, zoom, comparing, "")
                }
                RecordControls(state, view, actions) {
                    LooksTray(look, state.filters, state.effects, null, small, view.isRecording, { look = it(look) }, { isDone = true }, open, { open = it })
                }
            }
        }
    }

    private fun save(name: String) {
        compose.waitForIdle()
        // The pictures of the filters are made on another thread.
        Thread.sleep(700)
        compose.waitForIdle()
        val view = compose.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/reports/visual_tests").apply { mkdirs() }.resolve("camera_$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        assertTrue(file.length() > 1024L)
    }

    @Test
    fun `ready to record`() {
        compose.setContent { Camera(state.copy(project = clips), RecordView()) }
        compose.onNodeWithTag("looks_button").assertIsDisplayed().performClick()
        compose.onNodeWithTag("record_shutter_button").performClick()
        assertEquals(listOf("looks", "shutter"), calls)
        save("ready")
    }

    @Test
    fun `the filters are open`() {
        look = LiveLook("kekou", 0.7f)
        compose.setContent { Camera(state, RecordView(isTrayOpen = true, isLookOn = true)) }
        compose.onNodeWithTag("live_filter_kekou").assertIsSelected()
        compose.onNodeWithText("70%").assertIsDisplayed()
        // What is under the tray must not be there to be tapped by mistake.
        compose.onNodeWithTag("record_shutter_button").assertDoesNotExist()
        save("filters")
        compose.onNodeWithTag("looks_done").performClick()
        assertTrue(isDone)
    }

    @Test
    fun `None comes first and has no slider`() {
        compose.setContent { Camera(state, RecordView(isTrayOpen = true)) }
        compose.onNodeWithTag("live_filter_original").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("100%").assertDoesNotExist()
        compose.onNodeWithTag("live_filter_chulian").performClick()
        assertEquals("chulian", look.filterId)
        compose.onNodeWithTag("live_filter_original").performClick()
        assertFalse(look.hasFilter)
    }

    @Test
    fun `effects are chosen beside the filter`() {
        look = LiveLook("kekou")
        compose.setContent { Camera(state, RecordView(isTrayOpen = true, isLookOn = true)) }
        compose.onNodeWithText("Effects").performClick()
        compose.onNodeWithTag("live_effect_${GlEffectType.HEARTBEAT.ordinal}").performClick()
        assertEquals(GlEffectType.HEARTBEAT to "kekou", look.effect to look.filterId)
        save("effects")
    }

    @Test
    fun `there is no tab for faces without something to draw on them`() {
        compose.setContent { Camera(state, RecordView(isTrayOpen = true)) }
        compose.onNodeWithText("Faces").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `recording with the strip open on a small phone`() {
        look = LiveLook("kekou")
        compose.setContent { Camera(state.copy(project = clips), RecordView(isRecording = true, activeMs = 3_200L, isTrayOpen = true, isLookOn = true, isSilenced = true)) }
        compose.onNodeWithTag("record_shutter_button").assertIsDisplayed()
        compose.onNodeWithTag("live_filter_kekou").assertIsDisplayed()
        compose.onNodeWithTag("flip_camera_button").assertDoesNotExist()
        compose.onNodeWithTag("looks_button_recording").performClick()
        assertEquals(listOf("looks"), calls)
        save("recording_small")
    }

    @Test
    fun `recording is calm`() {
        compose.setContent { Camera(state.copy(project = clips), RecordView(isRecording = true, activeMs = 6_000L)) }
        for (tag in listOf("looks_button", "timer_button", "music_pill_button", "open_editor_button")) compose.onNodeWithTag(tag).assertDoesNotExist()
        save("recording")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `right to left with large text`() {
        look = LiveLook("kekou")
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl, LocalDensity provides Density(LocalDensity.current.density, 1.6f)
            ) { Camera(state, RecordView(isTrayOpen = true, isLookOn = true)) }
        }
        compose.onNodeWithTag("looks_done").assertHeightIsAtLeast(48.dp)
        save("rtl_large")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `the small phone before recording, without light and microphone`() {
        compose.setContent {
            Camera(state.copy(project = clips, flashOption = FlashOption.OFF), RecordView(hasLight = false, mayUseMic = false, canUndoDelete = true), zoom = 2.5f)
        }
        compose.onNodeWithTag("flash_button").assertDoesNotExist()
        compose.onNodeWithTag("mute_button").performScrollTo().performClick()
        compose.onNodeWithTag("undo_delete").performClick()
        assertEquals(listOf("mic", "undo"), calls)
        save("small")
    }

    @Test
    fun `a phone that cannot draw live has no looks`() {
        compose.setContent { Camera(state, RecordView(hasLooks = false)) }
        compose.onNodeWithTag("looks_button").assertDoesNotExist()
        compose.onNodeWithTag("record_shutter_button").assertIsDisplayed()
    }

    @Test
    fun `another app has the camera`() {
        compose.setContent {
            TrinityTheme {
                Box(Modifier.fillMaxSize().background(StudioBackground)) {
                    GlowBackdrop(null)
                    CameraNeeded(CameraNeed.BUSY, { calls += "help" }, {})
                    RecordControls(state, RecordView(canRecord = false), actions)
                }
            }
        }
        compose.onNodeWithTag("grant_camera_button").performClick()
        assertEquals(listOf("help"), calls)
        save("busy")
    }

    @Test
    fun `camera settings`() {
        var zoom = 0f
        compose.setContent {
            TrinityTheme { Box(Modifier.background(StudioBackground)) { RecordSettings(state, 2f, 0.5f..8f, {}, { zoom = it }, {}, {}) } }
        }
        compose.onNodeWithText("2×").assertIsDisplayed()
        save("settings")
    }

    @Test
    fun `with a song the microphone is calmly off`() {
        val project = clips.copy(sounds = listOf(SoundItem(title = "Morning tabla", path = "/s", sourceDurationMs = 60_000L)))
        compose.setContent { Camera(state.copy(project = project), RecordView(hasSong = true)) }
        compose.onNodeWithText("Muted").assertIsDisplayed()
        compose.onNodeWithText("Allow mic").assertDoesNotExist()
        compose.onNodeWithTag("music_pill_button").performClick()
        assertEquals(listOf("music"), calls)
        save("song_ready")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `the song and its microphone`() {
        compose.setContent {
            TrinityTheme {
                Box(Modifier.background(StudioBackground)) { SongSheet("Morning tabla", false, { calls += "mic" }, { calls += "change" }, { calls += "remove" }) }
            }
        }
        for (tag in listOf("song_mic", "song_change", "song_remove")) compose.onNodeWithTag(tag).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("mic", "change", "remove"), calls)
        save("song")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `the song right to left with large text`() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                TrinityTheme { Box(Modifier.background(StudioBackground)) { SongSheet("A song with a very long name that goes on", true, {}, {}, {}) } }
            }
        }
        compose.onNodeWithTag("song_remove").performScrollTo().assertIsDisplayed()
        save("song_rtl")
    }

    // --- Fingers ---

    private val touches = mutableListOf<String>()

    private fun touch() = compose.setContent {
        Box(
            Modifier.fillMaxSize().cameraTouch(object : CameraTouch {
                override fun tap(at: Offset) { touches += "tap" }
                override fun swipe(by: Int) { touches += "swipe $by" }
                override fun hold(isDown: Boolean) { touches += "hold $isDown" }
                override fun pinch(by: Float) { if (by > 1f) touches += "nearer" }
            }).testTag("touch")
        )
    }

    @Test
    fun `a tap focuses and a swipe changes the filter once`() {
        touch()
        val picture = compose.onNodeWithTag("touch")
        picture.performClick()
        picture.performTouchInput { swipeLeft() }
        picture.performTouchInput { swipeRight() }
        // Up and down belongs to nobody.
        picture.performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertEquals(listOf("tap", "swipe 1", "swipe -1"), touches)
    }

    @Test
    fun `holding compares until the finger leaves`() {
        touch()
        val picture = compose.onNodeWithTag("touch")
        picture.performTouchInput {
            down(center)
            advanceEventTime(800)
            move()
        }
        compose.mainClock.advanceTimeBy(800)
        picture.performTouchInput { moveBy(Offset(200f, 0f)) }
        assertEquals(listOf("hold true"), touches)
        picture.performTouchInput { up() }
        assertEquals(listOf("hold true", "hold false"), touches)
    }

    @Test
    fun `two fingers zoom and do nothing else`() {
        touch()
        compose.onNodeWithTag("touch").performTouchInput { pinch(center - Offset(50f, 0f), center - Offset(300f, 0f), center + Offset(50f, 0f), center + Offset(300f, 0f), 200) }
        compose.waitForIdle()
        assertEquals(setOf("nearer"), touches.toSet())
    }

    // --- The real screen, on a computer without a camera ---

    private val viewModel by lazy { StudioViewModel(app) }

    private fun openScreen() = compose.setContent { TrinityTheme { RecordScreen(viewModel, { calls += "hub" }, {}, {}) } }

    @Test
    fun `without permission it asks`() {
        openScreen()
        compose.onNodeWithTag("grant_camera_button").assertIsDisplayed()
        compose.onNodeWithTag("record_shutter_button").assertDoesNotExist()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(listOf("hub"), calls)
        viewModel.player.close()
    }

    @Test
    fun `without a camera it says so`() {
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        openScreen()
        compose.waitUntil(20_000) { runCatching { compose.onNodeWithTag("import_video_card_button").assertIsDisplayed() }.isSuccess }
        compose.onNodeWithTag("record_shutter_button").assertDoesNotExist()
        viewModel.player.close()
    }

    // --- What the view model does ---

    @Test
    fun `the look of the camera leaves the project alone`() {
        val before = viewModel.uiState.value.project
        viewModel.changeLiveLook { it.copy(filterId = "kekou", effect = GlEffectType.SNOW) }
        assertEquals("kekou", viewModel.liveLook.value.filterId)
        assertEquals(before, viewModel.uiState.value.project)
        assertFalse(viewModel.uiState.value.canUndo)
        // Another screen, or the same after the phone was turned, finds it again.
        val other = StudioViewModel(app)
        assertEquals("kekou", other.liveLook.value.filterId)
        viewModel.player.close()
        other.player.close()
    }

    @Test
    fun `the last clip goes and comes back`() {
        assertNull(viewModel.removeLastClip())
        viewModel.addClip(MediaClip(id = "a", durationMs = 1000L))
        viewModel.addClip(MediaClip(id = "b", durationMs = 1000L))
        val after = viewModel.removeLastClip()
        assertEquals(listOf("a"), after!!.clips.map { it.id })
        viewModel.undo()
        assertEquals(listOf("a", "b"), viewModel.uiState.value.clips.map { it.id })
        viewModel.player.close()
    }

    @Test
    fun `a recording that failed says why and adds nothing`() {
        val id = viewModel.openDraft()
        viewModel.addRecording(Recorded(null, RecordingEnd.TOO_SHORT, 1f), id)
        assertEquals(app.getString(R.string.camera_too_short), viewModel.uiState.value.statusToast)
        viewModel.addRecording(Recorded(null, RecordingEnd.STORAGE_FULL, 1f), id)
        assertEquals(app.getString(R.string.camera_storage_full), viewModel.uiState.value.statusToast)
        assertTrue(viewModel.uiState.value.clips.isEmpty())
        viewModel.player.close()
    }
}
