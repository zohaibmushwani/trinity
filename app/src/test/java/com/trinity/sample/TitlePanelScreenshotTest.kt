package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Insets
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TitleStyle
import com.trinity.sample.data.repository.TitleStyles
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Scene
import com.trinity.sample.ui.components.PictureTouchLayer
import com.trinity.sample.ui.screens.EditorLayout
import com.trinity.sample.ui.screens.EditorPanel
import com.trinity.sample.ui.screens.SampleProject
import com.trinity.sample.ui.screens.StickerPanel
import com.trinity.sample.ui.screens.TitleActions
import com.trinity.sample.ui.screens.TitleHint
import com.trinity.sample.ui.screens.TitlePanel
import com.trinity.sample.ui.screens.ToolMenu
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The title and sticker panels in the editor, on a real picture. The PNGs are for looking at. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TitlePanelScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val frame: Bitmap = BitmapFactory.decodeFile("../docs/design/screen-glow/screens-editing.jpg").let { Bitmap.createBitmap(it, 677, 116, 156, 280) }
        .let { Bitmap.createScaledBitmap(it, 624, 1120, true) }

    private fun title(text: String, style: TitleStyle = TitleStyles.ready.first { it.id == "sunset" }) =
        TextOverlayItem(id = "t", text = text, colorHex = style.colorHex, look = style.look, positionY = 0.5f, startMs = 0L, endMs = 20_000L)

    private var item by mutableStateOf(title("Homemade chai"))
    private var own by mutableStateOf(emptyList<TitleStyle>())
    private var isDone = false
    private var gestures = 0

    private val actions = object : TitleActions {
        override fun textNow() = item.text
        override fun type(text: String) { item = item.copy(text = text) }
        override fun change(isDragging: Boolean, change: (TextOverlayItem) -> TextOverlayItem) { item = change(item) }
        override fun endGesture() { gestures++ }
        override fun saveStyle(style: TitleStyle) { own = listOf(style.copy(id = "own${own.size}")) + own }
        override fun removeStyle(id: String) { own = own.filterNot { it.id == id } }
        override fun addFont(file: android.net.Uri) = Unit
        override fun done() { isDone = true }
    }

    @Composable
    private fun Editor(panel: EditorPanel?, content: @Composable () -> Unit) = TrinityTheme {
        val project = SampleProject.copy(textOverlays = listOf(item))
        val position = remember { mutableLongStateOf(3000L) }
        EditorLayout(
            state = StudioUiState(project = project, selection = ItemRef(ItemKind.TEXT, "t"), projectTitle = "Making chai", canUndo = true),
            position = position, isPlaying = false, picture = frame, panel = panel, onOpenPanel = {}, onBack = {}, onSave = {}, onRename = {}, onPlayPause = {}, onUndo = {}, onRedo = {},
            menu = ToolMenu.ITEM, onCloseMenu = {}, onTool = {},
            preview = {
                Image(frame.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (item.text.isBlank()) TitleHint(item) else Drawn()
                PictureTouchLayer(project, ItemRef(ItemKind.TEXT, "t"), { 3000L }, {}, {}, null, {}, { _, _ -> }, {}, {}, onDoubleTap = { doubleTaps++ })
            },
            timeline = {}, panelContent = { content() }
        )
    }

    private var doubleTaps = 0

    @Composable
    private fun Drawn() = androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val bitmap = OverlayPainter.paint(Scene.text(item).picture as Picture.Text, w, h)
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            drawImage(bitmap.asImageBitmap(), Offset(item.positionX * w - bitmap.width / 2f, item.positionY * h - bitmap.height / 2f))
        }
    }

    private fun show(panel: EditorPanel? = EditorPanel.TEXT, rtl: Boolean = false, large: Boolean = false, content: @Composable () -> Unit = { TitlePanel(item, frame, own, actions) }) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalDensity provides if (large) Density(density.density, 1.6f) else density
            ) { Editor(panel, content) }
        }
    }

    /** What Android tells the app when the keyboard opens or closes. */
    private fun keyboard(heightDp: Int) {
        rule.runOnUiThread {
            val px = (heightDp * rule.activity.resources.displayMetrics.density).toInt()
            val insets = WindowInsets.Builder().setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, px)).setVisible(WindowInsets.Type.ime(), px > 0).build()
            rule.activity.window.decorView.dispatchApplyWindowInsets(insets)
        }
        rule.waitForIdle()
    }

    private fun tab(name: String) = rule.onNodeWithTag("title_tab_$name").performScrollTo().performClick()

    private fun save(name: String) {
        // Tiles are drawn away from the main thread.
        repeat(8) {
            Thread.sleep(60)
            rule.waitForIdle()
        }
        val view = rule.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/reports/visual_tests").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
    }

    @Test
    fun typing() {
        item = title("", TitleStyles.First)
        show()
        keyboard(270)
        save("title_empty")
        rule.onNodeWithTag("title_field").performTextReplacement("Homemade\nchai ☕")
        assertEquals("Homemade\nchai ☕", item.text)
        rule.onNodeWithTag("title_field").assertIsDisplayed()
        rule.onNodeWithTag("title_tab_styles").assertIsDisplayed()
        rule.onNodeWithTag("panel_done").assertIsDisplayed()
        assertTrue("the video is hidden", rule.onNodeWithTag("picture_t").fetchSemanticsNode().boundsInRoot.height > 40)
        save("title_typing")
        // Undo changes the words from outside.
        rule.runOnUiThread { item = item.copy(text = "Other") }
        rule.waitForIdle()
        rule.onNodeWithTag("title_field").performTextReplacement("Other words")
        assertEquals("Other words", item.text)
        rule.onNodeWithTag("panel_done").performClick()
        assertTrue(isDone)
    }

    @Test
    fun styles() {
        show()
        save("title_styles")
        rule.onNodeWithTag("style_save").performClick()
        rule.onNodeWithTag("style_fire").performClick()
        assertEquals(TitleStyles.ready.first { it.id == "fire" }.look, item.look)
        assertEquals("sunset look is kept", 1, own.size)
        save("title_styles_own")
    }

    @Test
    fun fonts() {
        item = title("آج کا سفر", TitleStyles.ready.first { it.id == "headline" })
        show(rtl = true)
        tab("font")
        save("title_fonts_rtl")
        rule.onNodeWithTag("font_anton").performClick()
        assertEquals("anton", item.look!!.fontId)
        assertEquals("the rest of the look stays", "#000000", item.look!!.edgeHex)
    }

    @Test
    fun colours() {
        show()
        tab("colour")
        rule.onNodeWithTag("colour_own").performClick()
        save("title_colour")
        rule.onNodeWithTag("colour_hue").performScrollTo().performTouchInput { down(center); moveBy(Offset(width / 4f, 0f)); up() }
        assertTrue(item.colorHex, item.colorHex != "#FFD36E" && Regex("#[0-9A-F]{6}").matches(item.colorHex))
        assertEquals(1, gestures)
        rule.onNodeWithTag("colour_square").performScrollTo().performTouchInput { down(topRight + Offset(-1f, 60f)); up() }
        val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(android.graphics.Color.parseColor(item.colorHex), it) }
        assertTrue("${hsv.toList()}", hsv[1] > 0.95f && hsv[2] > 0.7f)
        rule.onNodeWithTag("colour_square").performTouchInput { down(bottomCenter + Offset(0f, -1f)); up() }
        assertEquals("#000000", item.colorHex.replace(Regex("0[0-4]"), "00"))
    }

    @Test
    fun otherTabs() {
        show()
        for (name in listOf("edge", "light", "back", "layout")) {
            tab(name)
            save("title_$name")
        }
    }

    @Test
    fun largeTextAndRightToLeft() {
        item = title("یہ میری پہلی ویڈیو ہے", TitleStyles.ready.first { it.id == "tag" })
        show(rtl = true, large = true)
        save("title_large_rtl_styles")
        tab("back")
        save("title_large_rtl_back")
        keyboard(250)
        save("title_large_rtl_typing")
    }

    @Test
    fun itemTools() {
        show(panel = null)
        rule.onNodeWithTag("tool_edit_text").assertIsDisplayed()
        save("title_tools")
        rule.onNodeWithTag("picture_t").performClick()
        android.os.SystemClock.sleep(1000) // so that the next tap is not the second of two
        assertEquals(0, doubleTaps)
        rule.onNodeWithTag("picture_t").performTouchInput { down(center); up(); down(center); up() }
        assertEquals(1, doubleTaps)
    }

    @Test
    fun stickers() {
        val added = mutableListOf<Triple<String, String, String>>()
        show(EditorPanel.STICKERS) { StickerPanel({ a, b, c -> added += Triple(a, b, c) }, {}) }
        save("stickers_faces")
        rule.onNodeWithTag("stickers_shapes").performScrollTo().performClick()
        save("stickers_shapes")
        rule.onNodeWithTag("stickers_food").performScrollTo().performClick()
        save("stickers_food")
    }

    @Test
    fun stickersLargeRightToLeft() {
        show(EditorPanel.STICKERS, rtl = true, large = true) { StickerPanel({ _, _, _ -> }, {}, startTab = 8) }
        save("stickers_large_rtl")
    }
}
