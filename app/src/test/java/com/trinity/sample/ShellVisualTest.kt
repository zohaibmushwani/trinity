package com.trinity.sample

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.repository.SampleScenes.Scene
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.ui.screens.AddPanel
import com.trinity.sample.ui.screens.EditorPanel
import com.trinity.sample.ui.screens.SampleEditor
import com.trinity.sample.ui.screens.ToolMenu
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the frame of the editor in every shape of window. The pictures are looked at by a person. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShellVisualTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val clip = ItemRef(ItemKind.CLIP, "c2")
    private val sea = ShellSamples.picture(Scene.SEA)

    /** The first picture of a test run has to be read on the main thread. */
    @Before
    fun loadPictures() {
        BitmapFactory.decodeFile(ShellSamples.files[0].path)
    }

    private fun show(name: String, rtl: Boolean = false, text: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalDensity provides Density(LocalDensity.current.density, text), content = content
            )
        }
        // The timeline loads its pictures on another thread.
        Thread.sleep(600)
        rule.save("shell_$name")
    }

    @Test fun simple() = show("editor") { SampleEditor(ShellSamples.simple, frame = sea) }
    @Test fun everything() = show("editor_full_project") { SampleEditor(ShellSamples.project, frame = sea) }
    @Test fun clipSelected() = show("editor_clip") { SampleEditor(ShellSamples.project, clip, frame = sea) }
    @Test fun add() = show("add") { SampleEditor(ShellSamples.simple, panel = EditorPanel.ADD, frame = sea) { AddPanel(sea) {} } }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun small() = show("editor_small") { SampleEditor(ShellSamples.simple, clip, frame = sea) }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun smallAddLargeText() = show("add_small_large", text = 1.6f) { SampleEditor(ShellSamples.simple, panel = EditorPanel.ADD, frame = sea) { AddPanel(sea) {} } }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun smallAdd() = show("add_small") { SampleEditor(ShellSamples.simple, panel = EditorPanel.ADD, frame = sea) { AddPanel(sea) {} } }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun rightToLeftLargeText() = show("editor_rtl_large", rtl = true, text = 1.6f) { SampleEditor(ShellSamples.project, clip, frame = sea) }

    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun landscape() = show("editor_landscape") { SampleEditor(ShellSamples.project, clip, frame = sea) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tablet() = show("editor_tablet") { SampleEditor(ShellSamples.project, frame = sea) }

    @Test fun fullScreen() = show("full") { SampleEditor(ShellSamples.simple, frame = sea, isFull = true) }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun fullScreenRightToLeft() = show("full_rtl", rtl = true, text = 1.6f) { SampleEditor(ShellSamples.simple, frame = sea, isFull = true) }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun effectSelected() = show("editor_effect_small", rtl = true, text = 1.6f) {
        SampleEditor(ShellSamples.project, ItemRef(ItemKind.EFFECT, "e1"), menu = ToolMenu.ITEM, frame = sea)
    }

    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    fun fullScreenWide() = show("full_wide") {
        SampleEditor(ShellSamples.simple.copy(canvasConfig = CanvasConfig(AspectRatioPreset.LANDSCAPE_16_9)), frame = sea, isFull = true)
    }
}
