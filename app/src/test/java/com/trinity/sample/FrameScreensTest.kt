package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.ExifInterface
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Place
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.FrameEdits
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.engine.CropHandle
import com.trinity.sample.engine.MediaImages
import com.trinity.sample.ui.components.PictureTouchLayer
import com.trinity.sample.ui.screens.CanvasPanel
import com.trinity.sample.ui.screens.CropLayout
import com.trinity.sample.ui.screens.EditorPanel
import com.trinity.sample.ui.screens.SampleEditor
import com.trinity.sample.ui.screens.handleAt
import com.trinity.sample.ui.theme.TrinityTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The crop screen, the canvas panel, and fingers on the picture. PNGs go to build/reports/visual_tests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FrameScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** The flower of the design, 9:16. */
    private val flower: Bitmap by lazy {
        val board = BitmapFactory.decodeFile("../docs/design/screen-glow/screens-editing.jpg")
        Bitmap.createScaledBitmap(Bitmap.createBitmap(board, 680, 122, 150, 267), 1080, 1920, true)
    }
    private val wide: Bitmap by lazy { Bitmap.createBitmap(flower, 0, 500, 1080, 720) }

    private fun save(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/reports/visual_tests").apply { mkdirs() }.resolve("$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        assertTrue(file.length() > 1024L)
    }

    private var done: Framing? = null
    private var isCancelled = false

    @Composable
    private fun Crop(picture: Bitmap?, framing: Framing = Framing()) = TrinityTheme {
        CropLayout(picture, picture?.width ?: 1080, picture?.height ?: 720, framing, { isCancelled = true }) { done = it }
    }

    @Test
    fun cropScreen() {
        compose.setContent { Crop(flower) }
        compose.onNodeWithTag("crop_done").assertIsDisplayed()
        save("crop")
    }

    @Test
    fun cropTiltedAndMirrored() {
        compose.setContent { Crop(wide, Framing(CropArea(0.1f, 0.05f, 0.8f, 0.9f), straightenDeg = 14f, mirrorX = true)) }
        save("crop_tilted")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun cropOnSmallPhone() {
        compose.setContent { Crop(wide) }
        compose.onNodeWithTag("crop_shape_square").performClick()
        compose.onNodeWithTag("crop_reset").assertIsDisplayed()
        save("crop_small")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun cropRightToLeftWithLargeText() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                Crop(flower)
            }
        }
        save("crop_rtl_large")
    }

    @Test
    fun draggingTheCropShowsThirdsAndIsKept() {
        compose.setContent { Crop(flower) }
        compose.onNodeWithTag("crop_stage").performTouchInput {
            val picture = Rect(center, 0f)
            down(Offset(picture.center.x, picture.center.y + (height - 2 * 22.dp.toPx()) / 2))
            moveBy(Offset(0f, -200f))
            moveBy(Offset(0f, -200f))
        }
        save("crop_dragging")
        compose.onNodeWithTag("crop_stage").performTouchInput { up() }
        compose.onNodeWithTag("crop_done").performClick()
        val crop = done!!.crop
        assertEquals(0f, crop.left, 0f)
        assertEquals(0f, crop.top, 0f)
        assertEquals(1f, crop.right, 0f)
        assertTrue("$crop", crop.bottom in 0.5f..0.85f)
    }

    @Test
    fun buttonsOfTheCropScreen() {
        compose.setContent { Crop(wide) }
        compose.onNodeWithTag("crop_shape_tall").performClick()
        compose.onNodeWithTag("crop_turn").performClick()
        compose.onNodeWithTag("crop_mirror").performClick()
        compose.onNodeWithTag("crop_done").performClick()
        val framing = done!!
        assertEquals(1, framing.quarterTurns)
        assertTrue(framing.mirrorX && !framing.mirrorY)
        // A tall crop that was turned lies on its side.
        assertEquals(16f / 9, framing.crop.width * wide.height / (framing.crop.height * wide.width), 1e-2f)
        compose.onNodeWithTag("crop_reset").performClick()
        compose.onNodeWithTag("crop_done").performClick()
        assertTrue(done!!.isDefault)
    }

    @Test
    fun cancelReportsNothing() {
        val before = Framing(CropArea(0.2f, 0.2f, 0.6f, 0.6f), 2)
        compose.setContent { Crop(wide, before) }
        compose.onNodeWithTag("crop_turn").performClick()
        compose.onNodeWithTag("crop_cancel").performClick()
        assertTrue(isCancelled)
        assertNull(done)
    }

    @Test
    fun aFingerTakesTheNearestPartOfTheFrame() {
        val frame = Rect(100f, 100f, 500f, 900f)
        assertEquals(CropHandle.LEFT_TOP, handleAt(frame, Offset(90f, 120f), 60f))
        assertEquals(CropHandle.RIGHT, handleAt(frame, Offset(520f, 500f), 60f))
        assertEquals(CropHandle.INSIDE, handleAt(frame, Offset(300f, 500f), 60f))
        assertNull(handleAt(frame, Offset(20f, 500f), 60f))
        // A small frame can still be moved by its middle.
        assertEquals(CropHandle.INSIDE, handleAt(Rect(0f, 0f, 90f, 90f), Offset(45f, 45f), 60f))
    }

    // --- Canvas panel ---

    @Test
    fun canvasPanelWithBackgrounds() {
        val config = CanvasConfig(AspectRatioPreset.SQUARE_1_1, CanvasScaleMode.FIT, backgroundColorHex = "#FF9A6B", gradientEndHex = "#D9486E")
        compose.setContent {
            SampleEditor(panel = EditorPanel.SHAPE) { CanvasPanel(config, flower, {}, {}, {}, { _, _ -> }, {}) }
        }
        save("canvas_backgrounds")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun canvasPanelRightToLeft() {
        val config = CanvasConfig(AspectRatioPreset.PORTRAIT_9_16, CanvasScaleMode.FIT)
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SampleEditor(panel = EditorPanel.SHAPE) { CanvasPanel(config, wide, {}, {}, {}, { _, _ -> }, {}) }
            }
        }
        compose.onNodeWithTag("background_photo").performScrollTo()
        save("canvas_backgrounds_rtl")
    }

    // --- Fingers on the picture ---

    private val clipRef = ItemRef(ItemKind.CLIP, "c")
    private val stickerRef = ItemRef(ItemKind.STICKER, "s")
    private var project by mutableStateOf(
        EditorSnapshot(
            clips = listOf(MediaClip(id = "c", durationMs = 5000L, width = 1080, height = 1920)),
            stickers = listOf(StickerOverlayItem("s", "🔥", "Fire", positionY = 0.2f))
        )
    )
    private var selection by mutableStateOf<ItemRef?>(null)
    private var taps = 0
    private var starts = 0
    private var ends = 0

    private fun showStage() = compose.setContent {
        TrinityTheme {
            Box(Modifier.size(270.dp, 480.dp).testTag("stage")) {
                Image(flower.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                PictureTouchLayer(
                    project, selection, { 1000L }, { selection = it }, { taps++ }, null, { starts++ },
                    { item, pose -> project = FrameEdits.place(project, item, pose) }, { ends++ },
                    { project = FrameEdits.place(project, it, com.trinity.sample.domain.engine.PicturePose()) }, Modifier
                )
            }
        }
    }

    private fun stage() = compose.onNodeWithTag("stage")
    private val place: Place get() = project.clips[0].place

    @Test
    fun draggingTheSelectedClipMovesItAndTheChipPutsItBack() {
        selection = clipRef
        showStage()
        compose.onNodeWithTag("reset_place").assertDoesNotExist()
        stage().performTouchInput {
            down(Offset(centerX, height * 0.7f))
            repeat(6) { moveBy(Offset(30f, 45f)) }
            up()
        }
        assertTrue("$place", place.offsetX > 0.15f && place.offsetY > 0.1f)
        assertEquals(1f, place.scale, 1e-3f)
        assertEquals(1, starts)
        assertEquals(1, ends)
        save("touch_clip_moved")
        compose.onNodeWithTag("reset_place").assertIsDisplayed().performClick()
        assertEquals(Place(), place)
        compose.onNodeWithTag("reset_place").assertDoesNotExist()
    }

    @Test
    fun twoFingersResizeAndTurnTheClip() {
        selection = clipRef
        showStage()
        stage().performTouchInput {
            pinch(center + Offset(-100f, 0f), center + Offset(-200f, 0f), center + Offset(100f, 0f), center + Offset(200f, 0f))
        }
        assertTrue("$place", place.scale in 1.6f..2.2f)
        assertEquals(0f, place.rotationDeg, 0f)
        assertEquals(0f, place.offsetX, 0.02f)
        assertEquals(1, ends)
        project = project.copy(clips = project.clips.map { it.copy(place = Place()) })
        compose.waitForIdle()
        stage().performTouchInput {
            // The second finger goes a quarter around the first.
            down(0, center)
            down(1, center + Offset(200f, 0f))
            for (i in 1..10) {
                val angle = Math.toRadians(8.8 * i)
                moveTo(1, center + Offset((200 * Math.cos(angle)).toFloat(), (200 * Math.sin(angle)).toFloat()))
            }
        }
        save("touch_clip_turned")
        assertEquals(90f, place.rotationDeg, 0f)
        stage().performTouchInput { up(0); up(1) }
    }

    @Test
    fun aClipThatIsNotSelectedStaysWhereItIs() {
        showStage()
        stage().performTouchInput {
            down(Offset(centerX, height * 0.7f))
            repeat(2) { moveBy(Offset(150f, 0f)) }
            up()
        }
        assertEquals(Place(), place)
        assertEquals(0, starts)
        assertEquals(0, taps)
    }

    @Test
    fun tapsChooseWhatIsUnderTheFinger() {
        showStage()
        compose.onNodeWithTag("picture_s").performTouchInput { click() }
        assertEquals(stickerRef, selection)
        stage().performTouchInput { click(Offset(centerX, height * 0.7f)) }
        assertEquals(1, taps)
        assertEquals(stickerRef, selection)
    }

    @Test
    fun aStickerHoldsInTheMiddleAndTurnsByItsDot() {
        project = project.copy(stickers = project.stickers.map { it.copy(positionX = 0.3f) })
        showStage()
        val from = compose.onNodeWithTag("picture_s")
        from.performTouchInput {
            down(center)
            // The first steps are lost until the finger has clearly moved.
            repeat(5) { moveBy(Offset(41f, 0f)) }
        }
        compose.waitForIdle()
        assertEquals(stickerRef, selection)
        assertEquals("${project.stickers}", 0.5f, project.stickers[0].positionX, 0f)
        save("touch_sticker_middle")
        from.performTouchInput { up() }
        compose.onNodeWithTag("resize_handle").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(20f, 20f)) }
            up()
        }
        assertTrue("${project.stickers}", project.stickers[0].scale > 1.2f)
        assertEquals(0f, project.stickers[0].rotationDeg, 0f)
        assertEquals(2, ends)
    }

    @Test
    fun twoFingersAnywhereChangeTheSelectedSticker() {
        selection = stickerRef
        showStage()
        stage().performTouchInput {
            val low = Offset(centerX, height * 0.8f)
            pinch(low + Offset(-60f, 0f), low + Offset(-90f, 0f), low + Offset(60f, 0f), low + Offset(90f, 0f))
        }
        assertTrue("${project.stickers}", project.stickers[0].scale > 1.2f)
        assertEquals(Place(), place)
    }

    // --- Photos ---

    @Test
    fun aPhotoOnItsSideComesInUpright() {
        val file = File.createTempFile("photo", ".jpg")
        Bitmap.createBitmap(wide, 0, 0, 300, 200).let { b -> file.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
        assertEquals(300 to 200, MediaImages.size(file.path))
        for ((note, size) in listOf(ExifInterface.ORIENTATION_ROTATE_90 to (200 to 300), ExifInterface.ORIENTATION_ROTATE_180 to (300 to 200), ExifInterface.ORIENTATION_TRANSPOSE to (200 to 300))) {
            ExifInterface(file.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, note.toString()) }.saveAttributes()
            assertEquals(size, MediaImages.size(file.path))
            val loaded = MediaImages.load(file.path, 2048)!!
            assertEquals(size, loaded.width to loaded.height)
        }
        val clip = MediaUtils.photoClip(file.path, "IMG")!!
        assertEquals(200, clip.width)
        assertTrue(clip.isFreezeFrame && clip.freezeImagePath == file.path)
        assertEquals(3000L, clip.effectiveDurationMs)
        file.writeText("not a picture")
        assertNull(MediaUtils.photoClip(file.path, "IMG"))
        file.delete()
    }

    @Test
    fun aPhotoHasNoSpeedOrSoundTools() {
        val still = MediaClip(id = "p", path = "", durationMs = 3000L, isFreezeFrame = true)
        compose.setContent { SampleEditor(EditorSnapshot(clips = listOf(still)), ItemRef(ItemKind.CLIP, "p")) }
        compose.onNodeWithTag("tool_crop").assertIsDisplayed()
        for (tool in listOf("speed", "volume", "freeze", "reverse", "take_sound")) compose.onNodeWithTag("tool_$tool")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not available now"))
    }
}
