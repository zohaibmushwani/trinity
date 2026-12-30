package com.trinity.sample

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.camera.FaceEffects
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FaceStatus
import com.trinity.sample.data.repository.SampleScenes.Scene
import com.trinity.sample.ui.screens.FaceEffectsPanel
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.TrinityTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The tray with the face effects. Its pictures are looked at by a person. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FacePanelTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var look by mutableStateOf(FaceLook())
    private var status by mutableStateOf(FaceStatus.OFF)

    private fun show(rtl: Boolean = false, text: Float = 1f, isSmall: Boolean = false) {
        val picture = ShellSamples.picture(Scene.SEA).asImageBitmap()
        rule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalDensity provides Density(LocalDensity.current.density, text)
            ) {
                TrinityTheme {
                    Box(Modifier.fillMaxSize()) {
                        Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(StudioBackground.copy(alpha = 0.8f)).padding(vertical = 12.dp)) {
                            FaceEffectsPanel(look, status, { look = it }, isSmall = isSmall)
                        }
                    }
                }
            }
        }
        waitForPictures()
    }

    /** They are drawn on other threads. */
    private fun waitForPictures() = repeat(20) { Thread.sleep(100); rule.waitForIdle() }

    @Test
    fun choosing() {
        show()
        rule.onNodeWithTag("face_none").assertIsSelected()
        rule.save("face_panel")
        rule.onNodeWithTag("face_cat").performClick()
        assertEquals(FaceLook("cat"), look)
        for (effect in FaceEffects.all) rule.onNodeWithTag("face_choices").performScrollToNode(hasTestTag("face_${effect.id}"))
        waitForPictures()
        rule.save("face_panel_end")
    }

    @Test
    fun makeupAndBeautyGoWithASticker() {
        look = FaceLook("cat")
        show()
        rule.onNodeWithText("Makeup").performClick()
        rule.onNodeWithTag("face_none").assertIsSelected()
        rule.onNodeWithTag("makeup_strength").assertDoesNotExist()
        rule.onNodeWithTag("face_rose").performClick()
        rule.onNodeWithTag("makeup_strength").performSemanticsAction(SemanticsActions.SetProgress) { it(0.4f) }
        rule.onNodeWithText("40%").assertIsDisplayed()
        waitForPictures()
        rule.save("face_panel_makeup")
        rule.onNodeWithTag("face_choices").performScrollToNode(hasTestTag("face_evening"))
        waitForPictures()
        rule.save("face_panel_makeup_end")
        rule.onNodeWithText("Beauty").performClick()
        rule.onNodeWithTag("face_smooth").performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        rule.onNodeWithTag("face_bright").performSemanticsAction(SemanticsActions.SetProgress) { it(0.3f) }
        rule.save("face_panel_beauty")
        assertEquals("cat", look.effectId)
        assertEquals("rose", look.makeupId)
        assertEquals(0.4f, look.makeupStrength, 0.01f)
        assertEquals(0.5f, look.smooth, 0.01f)
        assertEquals(0.3f, look.bright, 0.01f)
        rule.onNodeWithText("Stickers").performClick()
        rule.onNodeWithTag("face_none").performClick()
        assertEquals("makeup stays", "rose", look.makeupId)
    }

    @Test
    fun theHint() {
        status = FaceStatus.NO_FACE
        show()
        rule.onNodeWithTag("face_hint").assertDoesNotExist()
        look = FaceLook("crown")
        rule.onNodeWithText("Show your face").assertIsDisplayed()
        status = FaceStatus.FACE
        rule.waitForIdle()
        rule.onNodeWithTag("face_hint").assertDoesNotExist()
        for (other in listOf(FaceLook(makeupId = "red"), FaceLook(bright = 0.5f), FaceLook(smooth = 0.5f))) {
            look = other
            status = FaceStatus.NO_FACE
            rule.onNodeWithText("Show your face").assertIsDisplayed()
        }
        look = FaceLook()
        rule.waitForIdle()
        rule.onNodeWithTag("face_hint").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun lowerWhileRecording() {
        look = FaceLook(makeupId = "peach")
        show(isSmall = true)
        rule.onNodeWithText("Makeup").performClick()
        waitForPictures()
        rule.save("face_panel_recording")
        rule.onNodeWithTag("makeup_strength").assertIsDisplayed()
        rule.onNodeWithText("Stickers").performClick()
        waitForPictures()
        rule.save("face_panel_recording_stickers")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun smallRightToLeftLargeText() {
        look = FaceLook("sunglasses", 0.65f)
        status = FaceStatus.NO_FACE
        show(rtl = true, text = 1.6f)
        rule.onNodeWithTag("face_sunglasses").assertIsDisplayed()
        rule.save("face_panel_small_rtl_large")
        rule.onNodeWithText("Beauty").performClick()
        rule.save("face_panel_small_rtl_large_beauty")
    }
}
