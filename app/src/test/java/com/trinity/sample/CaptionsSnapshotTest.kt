package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.TrimEdge
import com.trinity.sample.ui.components.CaptionTouch
import com.trinity.sample.ui.components.PictureTouchLayer
import com.trinity.sample.ui.screens.CaptionCalls
import com.trinity.sample.ui.screens.CaptionsLayout
import com.trinity.sample.ui.screens.EditorPanel
import com.trinity.sample.ui.screens.SampleEditor
import com.trinity.sample.ui.screens.SampleProject
import com.trinity.sample.ui.screens.TapAlong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The captions panel on a small phone, drawn to build/reports/visual_tests/ and used as a user would. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CaptionsSnapshotTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val project = SampleProject.copy(
        captions = listOf(
            CaptionItem(id = "a", text = "Today we make chai at home", startMs = 5200, endMs = 8000),
            CaptionItem(id = "b", text = "پہلے پانی ابالیں", startMs = 8200, endMs = 11_000),
            CaptionItem(id = "c", text = "Then add the milk and let it rise slowly", startMs = 11_200, endMs = 15_000),
            CaptionItem(id = "d", text = "أضف الهيل", startMs = 15_500, endMs = 18_000)
        )
    )

    private val frame: Bitmap = Bitmap.createBitmap(270, 480, Bitmap.Config.ARGB_8888).also {
        val paint = Paint()
        paint.shader = LinearGradient(0f, 0f, 270f, 480f, intArrayOf(0xFFFFB36B.toInt(), 0xFF8E3B46.toInt(), 0xFF1F3A5F.toInt()), null, Shader.TileMode.CLAMP)
        Canvas(it).drawRect(0f, 0f, 270f, 480f, paint)
    }

    private val asked = mutableListOf<String>()
    private var tapped = emptyList<CaptionItem>()
    private val position = mutableLongStateOf(8600L)
    private val calls = object : CaptionCalls {
        override fun pause() = Unit
        override fun seek(ms: Long) { asked += "seek $ms" }
        override fun playFrom(ms: Long) { asked += "play $ms" }
        override fun add(): String = "a".also { asked += "add" }
        override fun type(id: String, text: String) { asked += "type $id $text" }
        override fun endTyping(id: String) = Unit
        override fun finish(id: String) = Unit
        override fun split(id: String, cursor: Int) { asked += "split $id $cursor" }
        override fun join(id: String) { asked += "join $id" }
        override fun delete(id: String) { asked += "delete $id" }
        override fun setEdge(id: String, edge: TrimEdge, toMs: Long) { asked += "$edge $id $toMs" }
        override fun importFile() { asked += "import" }
        override fun speak() { asked += "speak" }
        override fun save() { asked += "save" }
        override fun addTapped(lines: List<CaptionItem>) { tapped = lines }
        override fun setStyle(change: (CaptionStyle) -> CaptionStyle) { asked += change(CaptionStyle()).toString() }
        override fun dragStyle(key: String, change: (CaptionStyle) -> CaptionStyle) = Unit
    }

    private fun save(name: String) {
        composeRule.waitForIdle()
        val view = composeRule.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/reports/visual_tests").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
    }

    private fun show(rtl: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) = composeRule.setContent {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalDensity provides Density(LocalDensity.current.density, fontScale)
        ) { SampleEditor(project = project, panel = EditorPanel.CAPTION) { content() } }
    }

    private fun panel(selected: String? = null, tab: Int = 0) = @Composable {
        CaptionsLayout(project, position, frame, calls, selected, firstTab = tab)
    }

    @Test
    fun lines() {
        show(content = panel())
        composeRule.onNodeWithTag("caption_row_b").assertIsDisplayed()
        save("captions_lines")
        composeRule.onNodeWithTag("caption_row_c").performClick()
        assertEquals("seek 11200", asked.last())
    }

    @Test
    fun aChosenLine() {
        show(content = panel("b"))
        save("captions_chosen")
        composeRule.onNodeWithTag("caption_words").performTextReplacement("چائے")
        assertEquals("type b چائے", asked.last())
        composeRule.onNodeWithTag("caption_start_later").performClick()
        assertEquals("START b 8300", asked.last())
        composeRule.onNodeWithTag("caption_end_here").performScrollTo().performClick()
        assertEquals("END b 8600", asked.last())
        composeRule.onNodeWithTag("caption_split").performScrollTo().assertIsDisplayed()
        save("captions_chosen_tools")
    }

    @Test
    fun rightToLeftWithLargeText() {
        show(rtl = true, fontScale = 1.6f, content = panel("c"))
        save("captions_rtl_large")
    }

    @Test
    fun empty() {
        show { CaptionsLayout(project.copy(captions = emptyList()), position, frame, calls) }
        composeRule.onNodeWithTag("caption_add").performClick()
        assertEquals("add", asked.last())
        save("captions_empty")
    }

    @Test
    fun looks() {
        show(content = panel(tab = 1))
        composeRule.onNodeWithTag("caption_look_classic").assertIsDisplayed()
        save("captions_looks")
        composeRule.onNodeWithTag("caption_look_bold").performClick()
        assertTrue("isUpperCase=true" in asked.last())
        composeRule.onNodeWithTag("caption_word_light").performClick()
        assertTrue("wordHex=#FFD84D" in asked.last())
        composeRule.onNodeWithText("High").performScrollTo().performClick()
        assertTrue("positionY=0.14" in asked.last())
        save("captions_looks_lower")
    }

    @Test
    fun pasteThenTap() {
        show { TapAlong(position, 34_000, calls, onClose = { asked += "close" }) }
        composeRule.onNodeWithTag("tap_along_words").performTextReplacement("Boil the water\n\nAdd the tea leaves\nPour")
        save("captions_tap_paste")
        composeRule.onNodeWithTag("tap_along_start").performClick()
        assertEquals("play 8600", asked.last())
        composeRule.onNodeWithTag("tap_along_tap").performClick()
        position.longValue = 10_000
        composeRule.onNodeWithTag("tap_along_tap").performClick()
        position.longValue = 12_000
        composeRule.onNodeWithTag("tap_along_tap").performClick()
        save("captions_tapping")
        // The last tap is taken back, and the video goes back to hear it again.
        composeRule.onNodeWithTag("tap_along_undo").performClick()
        assertEquals("play 10000", asked.last())
        position.longValue = 13_000
        composeRule.onNodeWithTag("tap_along_tap").performClick()
        position.longValue = 15_000
        composeRule.onNodeWithTag("tap_along_tap").performClick()
        composeRule.waitForIdle()
        assertEquals("close", asked.last())
        assertEquals(listOf(8600L to 10_000L, 10_000L to 13_000L, 13_000L to 15_000L), tapped.map { it.startMs to it.endMs })
    }

    @Test
    fun tappingWithLargeText() {
        show(fontScale = 1.6f) {
            TapAlong(position, 34_000, calls, "Boil the water with a little ginger\nAdd the tea leaves", listOf(8000L)) {}
        }
        composeRule.onNodeWithTag("tap_along_tap").assertIsDisplayed()
        composeRule.onNodeWithTag("tap_along_done").assertIsDisplayed()
        save("captions_tapping_large")
    }

    @Test
    fun aTitleUnderTheCaptionIsTouchedFirst() {
        val title = SampleProject.textOverlays.first().copy(startMs = 5000, endMs = 9000, positionY = project.captionStyle.positionY)
        var selection by mutableStateOf<ItemRef?>(null)
        var placed = 0
        var captions = 0
        composeRule.setContent {
            PictureTouchLayer(
                project.copy(textOverlays = listOf(title)), selection, { position.value }, { selection = it }, {}, null, {}, { _, _ -> placed++ }, {}, {},
                caption = CaptionTouch({ captions++ }, { captions++ })
            )
        }
        val box = composeRule.onNodeWithTag("caption_on_picture")
        box.performClick()
        assertEquals(title.id, selection?.id)
        box.performTouchInput { swipe(center, center.copy(y = center.y - 300f)) }
        assertTrue(placed > 0)
        assertEquals(0, captions)
    }

    @Test
    fun theCaptionOnThePictureMovesAndOpens() {
        var moved = 0f
        var opened = 0
        var ended = 0
        composeRule.setContent {
            PictureTouchLayer(
                project.copy(textOverlays = emptyList()), null, { position.value }, {}, {}, null, {}, { _, _ -> }, { ended++ }, {},
                caption = CaptionTouch({ opened++ }, { moved += it })
            )
        }
        composeRule.onNodeWithTag("caption_on_picture").performClick()
        composeRule.onNodeWithTag("caption_on_picture").performTouchInput { swipe(center, center.copy(y = center.y - 300f)) }
        assertEquals(1, opened)
        assertEquals(1, ended)
        assertTrue(moved < -0.1f)
        // Between two lines there is nothing to touch.
        position.longValue = 8100
        composeRule.onNodeWithTag("caption_on_picture").assertDoesNotExist()
    }
}
