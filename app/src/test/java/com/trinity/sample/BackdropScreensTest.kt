package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.camera.BackdropLook
import com.trinity.sample.camera.BackdropStatus
import com.trinity.sample.camera.Backdrops
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.ui.screens.BackdropTools
import com.trinity.sample.ui.screens.CameraStage
import com.trinity.sample.ui.screens.FaceTools
import com.trinity.sample.ui.screens.LooksTab
import com.trinity.sample.ui.screens.LooksTray
import com.trinity.sample.ui.screens.RecordActions
import com.trinity.sample.ui.screens.RecordControls
import com.trinity.sample.ui.screens.RecordView
import com.trinity.sample.ui.screens.TellAboutBackdrop
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioUiState
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The choices of what is behind the person, over a photo in place of the camera. PNGs go to build/reports/visual_tests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi", shadows = [NoEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackdropScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val astronaut: Bitmap by lazy {
        val photo = BitmapFactory.decodeFile("src/androidTest/assets/faces/astronaut.png")
        Bitmap.createScaledBitmap(Bitmap.createBitmap(photo, 80, 0, 288, 512), 720, 1280, true)
    }
    private val small by lazy { Bitmap.createScaledBitmap(astronaut, 240, 426, true) }

    private val status = MutableStateFlow(BackdropStatus.PERSON)
    /** An ellipse is enough of a person to see that the choices show one. */
    private val tools = BackdropTools({ error("The camera is not on") }, status, { picture ->
        val cut = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.BitmapShader(picture, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP) }
        val w = picture.width.toFloat()
        val h = picture.height.toFloat()
        Canvas(cut).apply { drawOval(w * 0.3f, h * 0.03f, w * 0.8f, h * 0.4f, paint); drawOval(0f, h * 0.35f, w, h * 1.4f, paint) }
        cut
    }, { null })
    private val faces = FaceTools({ error("The camera is not on") }) { _, _, _, _ -> }
    private val actions = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(RecordActions::class.java)) { _, _, _ -> } as RecordActions

    private var look by mutableStateOf(LiveLook())

    private fun choose(backdrop: BackdropLook) { look = LiveLook(backdrop = backdrop) }

    @Composable
    private fun Camera(isRecording: Boolean = false, backdrops: BackdropTools? = tools, first: LooksTab = LooksTab.BACKDROP) = TrinityTheme {
        var open by remember { mutableStateOf(first) }
        Box(Modifier.fillMaxSize().background(StudioBackground)) {
            CameraStage(9f / 16f) { Image(astronaut.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            RecordControls(StudioUiState(), RecordView(isRecording = isRecording, activeMs = 3_200L, isTrayOpen = true, isLookOn = true), actions) {
                LooksTray(look, emptyList(), emptyList(), faces, small, isRecording, { look = it(look) }, {}, open, { open = it }, backdrops = backdrops)
            }
        }
    }

    private fun save(name: String) {
        compose.waitForIdle()
        // The places are painted on another thread.
        Thread.sleep(1200)
        compose.waitForIdle()
        val view = compose.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/reports/visual_tests").apply { mkdirs() }.resolve("backdrop_$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        assertTrue(file.length() > 1024L)
    }

    private fun scrollTo(id: String) = compose.onNodeWithTag("backdrop_choices").performScrollToNode(hasTestTag("backdrop_$id"))

    @Test
    fun `None is chosen at first and has no slider`() {
        compose.setContent { Camera() }
        compose.onNodeWithTag("backdrop_none").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("50%").assertDoesNotExist()
        compose.onNodeWithTag("backdrop_hint").assertDoesNotExist()
        save("none")
    }

    @Test
    fun `blur has one slider`() {
        compose.setContent { Camera() }
        compose.onNodeWithTag("backdrop_blur").performClick().assertIsSelected()
        compose.onNodeWithText("50%").assertIsDisplayed()
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(0.5f, 0f..1f))).performSemanticsAction(SemanticsActions.SetProgress) { it(0.8f) }
        assertEquals(BackdropLook.BLUR to 0.8f, look.backdrop.id to look.backdrop.blur)
        save("blur")
    }

    @Test
    fun `every place can be chosen and taken off again`() {
        compose.setContent { Camera() }
        for (place in Backdrops.all) {
            scrollTo(place.id)
            compose.onNodeWithTag("backdrop_${place.id}").performClick().assertIsSelected()
            assertEquals(place.id, look.backdrop.id)
        }
        scrollTo("none")
        compose.onNodeWithTag("backdrop_none").performClick()
        assertNull(look.backdrop.id)
    }

    @Test
    fun `the other looks stay when the background changes`() {
        look = LiveLook("kekou", 0.7f)
        compose.setContent { Camera() }
        compose.onNodeWithTag("backdrop_blur").performClick()
        assertEquals("kekou" to 0.7f, look.filterId to look.filterStrength)
    }

    @Test
    fun `the first tap on the photo opens the picker and changes nothing yet`() {
        compose.setContent { Camera() }
        compose.onNodeWithTag("backdrop_photo").performClick()
        compose.waitForIdle()
        assertTrue(shadowOf(compose.activity).nextStartedActivityForResult != null)
        assertNull(look.backdrop.id)
    }

    @Test
    fun `a photo that was used before comes back without the picker, and a second tap changes it`() {
        choose(BackdropLook(null, photo = "/nowhere/photo.jpg"))
        compose.setContent { Camera() }
        compose.onNodeWithTag("backdrop_photo").performClick()
        compose.waitForIdle()
        assertEquals(BackdropLook.PHOTO, look.backdrop.id)
        assertNull(shadowOf(compose.activity).nextStartedActivityForResult)
        compose.onNodeWithText("Change photo").performClick()
        compose.waitForIdle()
        assertTrue(shadowOf(compose.activity).nextStartedActivityForResult != null)
    }

    @Test
    fun `the picker never opens while recording`() {
        compose.setContent { Camera(isRecording = true) }
        compose.onNodeWithTag("backdrop_blur").assertIsDisplayed()
        compose.onNodeWithTag("backdrop_photo").assertDoesNotExist()
        choose(BackdropLook(BackdropLook.PHOTO, photo = "/nowhere/photo.jpg"))
        compose.waitForIdle()
        compose.onNodeWithTag("backdrop_photo").performClick()
        compose.waitForIdle()
        assertNull(shadowOf(compose.activity).nextStartedActivityForResult)
    }

    @Test
    fun `there is no tab without something to draw it`() {
        compose.setContent { Camera(backdrops = null, first = LooksTab.FILTERS) }
        compose.onNodeWithText("Background").assertDoesNotExist()
    }

    @Test
    fun `it says what is wrong, and nothing while the background is off`() {
        choose(BackdropLook("sunset"))
        status.value = BackdropStatus.NOBODY
        compose.setContent { Camera() }
        compose.onNodeWithText("Step into the picture").assertIsDisplayed()
        save("nobody")
        status.value = BackdropStatus.PHOTO_GONE
        compose.onNodeWithText("This photo cannot be opened. Choose another one.").assertIsDisplayed()
        status.value = BackdropStatus.NOT_ON_THIS_PHONE
        compose.onNodeWithText("The background cannot be changed on this phone").assertIsDisplayed()
        choose(BackdropLook())
        compose.waitForIdle()
        compose.onNodeWithTag("backdrop_hint").assertDoesNotExist()
    }

    @Test
    fun `it is said once that the room is not hidden, also with the choices closed`() {
        val said = mutableListOf<String>()
        compose.setContent { TellAboutBackdrop(tools) { said += it } }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), said)
        status.value = BackdropStatus.NOT_ON_THIS_PHONE
        compose.waitForIdle()
        assertEquals(listOf("The background cannot be changed on this phone"), said)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `a small phone`() {
        choose(BackdropLook("city"))
        compose.setContent { Camera() }
        compose.onNodeWithTag("backdrop_city").assertIsDisplayed().assertIsSelected()
        save("small")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `a small phone while recording`() {
        choose(BackdropLook(BackdropLook.BLUR))
        compose.setContent { Camera(isRecording = true) }
        compose.onNodeWithTag("record_shutter_button").assertIsDisplayed()
        compose.onNodeWithTag("backdrop_blur").assertIsDisplayed()
        save("recording_small")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `right to left with large text`() {
        choose(BackdropLook(BackdropLook.BLUR))
        status.value = BackdropStatus.NOBODY
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl, LocalDensity provides Density(LocalDensity.current.density, 1.6f)
            ) { Camera() }
        }
        compose.onNodeWithTag("looks_done").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("backdrop_blur").assertIsDisplayed()
        save("rtl_large")
    }
}
