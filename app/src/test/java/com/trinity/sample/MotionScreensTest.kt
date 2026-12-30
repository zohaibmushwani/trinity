package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.LoopPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.repository.AssetCatalogRepository
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.domain.engine.MotionPart
import com.trinity.sample.domain.engine.OwnMoves
import com.trinity.sample.engine.LookPreview
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.TileMaker
import com.trinity.sample.ui.components.LocalTileMaker
import com.trinity.sample.ui.screens.AdjustPanel
import com.trinity.sample.ui.screens.EditorPanel
import com.trinity.sample.ui.screens.EffectsPanel
import com.trinity.sample.ui.screens.FiltersPanel
import com.trinity.sample.ui.screens.LookScope
import com.trinity.sample.ui.screens.MotionPanel
import com.trinity.sample.ui.screens.MovingItem
import com.trinity.sample.ui.screens.OwnMovesPanel
import com.trinity.sample.ui.screens.ReverseCard
import com.trinity.sample.ui.screens.SampleEditor
import com.trinity.sample.ui.screens.SpeedCurvePanel
import com.trinity.sample.ui.screens.SpeedPanel
import com.trinity.sample.ui.screens.TransitionPanel
import com.trinity.sample.ui.screens.paintSteps
import com.trinity.sample.ui.theme.TrinityTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the panels for speed, movement and looks to build/reports/visual_tests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MotionScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val selected = ItemRef(ItemKind.CLIP, "c2")
    private val clip = MediaClip(id = "c2", path = "", displayName = "Clip 2", durationMs = 9000L)

    private fun save(name: String) {
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(700)
        val view: View = rule.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/reports/visual_tests").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
    }

    @Composable
    private fun Hard(content: @Composable () -> Unit) = CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl, LocalDensity provides Density(LocalDensity.current.density, 1.6f), content = content
    )

    @Composable
    private fun Speed(start: MediaClip = clip) {
        var shown by remember { mutableStateOf(start) }
        SampleEditor(selection = selected, panel = EditorPanel.SPEED) {
            SpeedPanel(shown, { shown = shown.copy(speed = it, speedCurve = SpeedCurvePreset.NONE) }, { shown = shown.copy(keepPitch = it) })
        }
    }

    @Composable
    private fun Curve(start: MediaClip = clip) {
        var shown by remember { mutableStateOf(start) }
        SampleEditor(selection = selected, panel = EditorPanel.CURVE) {
            SpeedCurvePanel(
                shown, scene, { shown = shown.copy(speedCurve = it) },
                { shown = shown.copy(speedCurve = SpeedCurvePreset.CUSTOM, curvePoints = it) }, { shown = shown.copy(keepPitch = it) }
            )
        }
    }

    @Test
    fun speed() {
        rule.setContent { Speed(clip.copy(speed = 2f)) }
        save("motion_speed")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun speedSmallRightToLeftLargeText() {
        rule.setContent { Hard { Speed(clip.copy(speed = 100f, keepPitch = false)) } }
        save("motion_speed_hard")
    }

    @Test
    fun curveShapes() {
        rule.setContent { Curve(clip.copy(speedCurve = SpeedCurvePreset.HERO)) }
        save("motion_curve")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun curveSmall() {
        rule.setContent { Curve(clip.copy(speedCurve = SpeedCurvePreset.MONTAGE)) }
        rule.onNodeWithTag("curve_montage").performClick()
        save("motion_curve_graph_small")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("curve_reset").performScrollTo().performClick()
        rule.onNodeWithTag("curve_reset").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun curveHard() {
        val points = listOf(SpeedPoint(0f, 10f), SpeedPoint(0.4f, 0.1f), SpeedPoint(1f, 1f))
        rule.setContent { Hard { Curve(clip.copy(speedCurve = SpeedCurvePreset.CUSTOM, curvePoints = points)) } }
        save("motion_curve_graph_hard")
    }

    @Composable
    private fun Filters(id: String, forClip: Boolean, filters: List<FilterPreset>) {
        var chosen by remember { mutableStateOf(id) }
        SampleEditor(panel = EditorPanel.FILTERS) {
            FiltersPanel(
                filters, chosen, 0.8f, scene, { picture, filter -> LookPreview.render(rule.activity.assets, picture, filter) }, { chosen = it }, {},
                onAddOwn = {}, scope = { LookScope(forClip) {} }
            )
        }
    }

    private fun filters() = runBlocking { AssetCatalogRepository(rule.activity).loadFilters() }

    @Test
    fun filters_everyOneHasANameAGroupAndATable() {
        val all = filters()
        assertEquals(48, all.size)
        assertEquals(FilterPreset.NONE, all.first().id)
        all.drop(1).forEach { assertTrue(it.id, it.name.isNotBlank() && it.group != null && it.lutAssetPath != null) }
        assertEquals(all.size, all.map { it.name }.toSet().size)
    }

    @Test
    fun filterRow() {
        val all = filters()
        rule.setContent { Filters("jiaotang", false, all) }
        waitForPictures()
        save("motion_filters")
        rule.mainClock.autoAdvance = true
        openGroup(5)
        rule.waitForIdle()
        rule.onNodeWithTag("filter_add").assertIsDisplayed()
        openGroup(0)
        rule.waitForIdle()
        rule.onNodeWithTag("filter_card_original").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun filterRowHard() {
        val all = filters()
        rule.setContent { Hard { Filters("shankuju", true, all) } }
        waitForPictures()
        save("motion_filters_hard")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun colours() {
        rule.setContent {
            SampleEditor(panel = EditorPanel.ADJUST) {
                AdjustPanel(ColorAdjustments(brightness = 0.2f, shadows = 0.3f, tint = -0.2f), {}, {}, { LookScope(true) {} })
            }
        }
        save("motion_colours_small")
    }

    /** There is no OpenGL here, so the moving choices get a tint for each kind. */
    private object Tints : TileMaker {
        override suspend fun effect(type: GlEffectType, picture: Bitmap) = listOf(tinted(picture, type.ordinal * 12f))
        override suspend fun transition(kind: TransitionPreset, from: Bitmap, to: Bitmap) = List(TileMaker.TRANSITION_FRAMES) { tinted(if (it < 7) from else to, kind.ordinal * 18f) }

        private fun tinted(picture: Bitmap, hue: Float): Bitmap {
            val out = Bitmap.createScaledBitmap(picture, 144, 256, true).copy(Bitmap.Config.ARGB_8888, true)
            Canvas(out).drawColor(Color.HSVToColor(90, floatArrayOf(hue % 360, 0.7f, 1f)))
            return out
        }
    }

    @Composable
    private fun EffectChoices(start: GlEffectType?) = CompositionLocalProvider(LocalTileMaker provides Tints) {
        val all = remember { AssetCatalogRepository(rule.activity).effects() }
        fun segment(type: GlEffectType) = EffectSegment(preset = all.first { it.effectType == type }, startMs = 0, endMs = 2200)
        var here by remember { mutableStateOf(start?.let(::segment)) }
        SampleEditor(panel = EditorPanel.EFFECTS) {
            EffectsPanel(
                all, here, true, scene, { here = here?.copy(preset = it) ?: segment(it.effectType) }, { here = null }, { here = here?.copy(strength = it) }, {}
            )
        }
    }

    @Test
    fun effects() {
        rule.setContent { EffectChoices(GlEffectType.OLD_FILM) }
        waitForPictures()
        save("motion_effects")
        rule.mainClock.autoAdvance = true
        openGroup(5)
        rule.onNodeWithTag("effect_card_4").performClick()
        // Copies are either there or not.
        rule.onNodeWithTag("effects_clear").assertIsDisplayed()
        openGroup(0)
        rule.onNodeWithTag("effect_card_0").performClick()
        rule.onNodeWithTag("effect_card_0").assertIsSelected()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun effectsHard() {
        rule.setContent { Hard { EffectChoices(null) } }
        waitForPictures()
        save("motion_effects_hard")
    }

    @Composable
    private fun Transitions(start: TransitionPreset) = CompositionLocalProvider(LocalTileMaker provides Tints) {
        val other = remember { Bitmap.createScaledBitmap(scene, 540, 960, true).copy(Bitmap.Config.ARGB_8888, true).also { Canvas(it).drawColor(0xA0102030.toInt()) } }
        val clips = remember { listOf(clip.copy(id = "c1", transitionAfter = start), clip, clip.copy(id = "c3")) }
        var join by remember { mutableStateOf(Joins.of(clips).first()) }
        SampleEditor(panel = EditorPanel.TRANSITION) {
            TransitionPanel(join, scene, other, { join = join.copy(transition = it) }, { join = join.copy(halfMs = it / 2) }, {})
        }
    }

    @Test
    fun transitions() {
        rule.setContent { Transitions(TransitionPreset.HEART) }
        waitForPictures()
        save("motion_transitions")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("transition_heart").assertIsSelected()
        rule.onNodeWithTag("transition_everywhere").assertIsDisplayed()
        openGroup(0)
        rule.onNodeWithTag("transition_none").performClick()
        // A plain cut has nothing to repeat.
        rule.onNodeWithTag("transition_everywhere").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun transitionsHard() {
        rule.setContent { Hard { Transitions(TransitionPreset.WHIP_RIGHT) } }
        waitForPictures()
        save("motion_transitions_hard")
    }

    @Composable
    private fun Movements(start: Motion, first: MotionPart, isTitle: Boolean, at: Float = 0.3f) {
        var motion by remember { mutableStateOf(start) }
        var part by remember { mutableStateOf(first) }
        val item = remember {
            val title = TextOverlayItem(id = "t1", text = "Homemade chai", style = TextStylePreset.OUTLINE, colorHex = "#FFD54F")
            if (isTitle) MovingItem(paintSteps(Scene.text(title).picture as Picture.Text), scene.asImageBitmap()) else MovingItem(listOf(scene.asImageBitmap()), null)
        }
        SampleEditor(selection = if (isTitle) ItemRef(ItemKind.TEXT, "t1") else selected, panel = EditorPanel.MOTION) {
            MotionPanel(motion, part, { part = it }, item, isTitle, 3000L, { motion = it(motion) }, { motion = motion.copy(enterMs = it) }, remember { mutableStateOf(at) })
        }
    }

    @Test
    fun titleComesIn() {
        rule.setContent { Movements(Motion(enter = EnterPreset.SPIN), MotionPart.IN, isTitle = true) }
        save("motion_title_in")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("motion_type").performClick()
        rule.onNodeWithTag("motion_type").assertIsSelected()
    }

    @Test
    fun clipGoesAway_andHasNoTyping() {
        rule.setContent { Movements(Motion(leave = EnterPreset.SPIN), MotionPart.OUT, isTitle = false) }
        save("motion_clip_out")
        rule.onNodeWithTag("motion_drop").assertIsDisplayed()
        rule.onNodeWithTag("motion_type").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun titleAlwaysHard() {
        rule.setContent { Hard { Movements(Motion(loop = LoopPreset.SWING), MotionPart.LOOP, isTitle = true) } }
        save("motion_title_always_hard")
    }

    @Composable
    private fun Moments(start: MediaClip, at: Long) {
        var shown by remember { mutableStateOf(start) }
        var now by remember { mutableStateOf(at) }
        SampleEditor(selection = selected, panel = EditorPanel.ANIMATE) {
            OwnMovesPanel(shown, now, scene, { shown = OwnMoves.set(shown, now, it) }, { now = it }) { id -> shown = shown.copy(keyframes = shown.keyframes.filterNot { it.id == id }) }
        }
    }

    private val moved = clip.copy(keyframes = listOf(KeyframeItem(timeOffsetMs = 500), KeyframeItem(timeOffsetMs = 4000, scale = 1.6f), KeyframeItem(timeOffsetMs = 8000)))

    @Test
    fun ownMoves() {
        rule.setContent { Moments(moved, 4000) }
        save("motion_own_moves")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("2 of 3").assertIsDisplayed()
        rule.onNodeWithTag("moment_after").performClick()
        rule.onNodeWithText("3 of 3").assertIsDisplayed()
        rule.onNodeWithTag("moment_after").assertIsNotEnabled()
        rule.onNodeWithTag("moment").performClick()
        // The last one is gone, and this moment can be kept again.
        rule.onNodeWithTag("moment_before").performClick()
        rule.onNodeWithText("2 of 2").assertIsDisplayed()
        // A tap on the strip goes to another moment, and near a diamond right to it.
        rule.onNodeWithTag("moment_strip").performTouchInput { click(Offset(width * 0.7f, height / 2f)) }
        rule.onNodeWithText("Keep").assertIsDisplayed()
        rule.onNodeWithTag("moment_strip").performTouchInput {
            val edge = 18.dp.toPx()
            click(Offset(edge + (width - edge * 2) * 4000 / 9000 + 5.dp.toPx(), height / 2f))
        }
        rule.onNodeWithText("2 of 2").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun ownMovesHard() {
        rule.setContent { Hard { Moments(moved, 2000) } }
        save("motion_own_moves_hard")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun ownMovesStart() {
        rule.setContent { Moments(clip, 2000) }
        save("motion_own_moves_start")
        rule.onNodeWithTag("moment").performClick()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("1 of 1").assertIsDisplayed()
    }

    @Composable
    private fun Reversing() = SampleEditor(selection = selected, panel = null).also {
        Box(Modifier.fillMaxSize().background(ComposeColor.Black.copy(alpha = 0.6f)).padding(32.dp), contentAlignment = Alignment.Center) {
            TrinityTheme { ReverseCard(0.42f, scene) {} }
        }
    }

    @Test
    fun reversing() {
        rule.setContent { Reversing() }
        save("motion_reverse")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun reversingHard() {
        rule.setContent { Hard { Reversing() } }
        save("motion_reverse_hard")
        rule.onNodeWithTag("reverse_cancel").performScrollTo().assertIsDisplayed()
    }

    private fun openGroup(index: Int) {
        rule.onNodeWithTag("groups").performScrollToNode(hasTestTag("group_$index"))
        rule.onNodeWithTag("group_$index").performClick()
    }

    /** The small pictures are made in the background. */
    private fun waitForPictures() = repeat(8) {
        rule.waitForIdle()
        Thread.sleep(150)
    }

    companion object {
        /** A sunset over hills with a red kite: many colours and clear shapes. */
        val scene: Bitmap by lazy {
            val w = 540
            val h = 960
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 0f, 0f, 700f, intArrayOf(0xFF2A4B8D.toInt(), 0xFFE58A6B.toInt(), 0xFFFFD98A.toInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null
            paint.color = 0xFFFFF3C4.toInt()
            canvas.drawCircle(170f, 560f, 62f, paint)
            for ((top, colour) in listOf(620f to 0xFF7C5A7E.toInt(), 700f to 0xFF3F6B4F.toInt(), 800f to 0xFF1E3F33.toInt())) {
                paint.color = colour
                val hill = Path().apply {
                    moveTo(0f, top)
                    cubicTo(150f, top - 90f, 240f, top + 60f, 360f, top - 30f)
                    cubicTo(430f, top - 80f, 500f, top - 40f, 540f, top)
                    lineTo(540f, 960f); lineTo(0f, 960f); close()
                }
                canvas.drawPath(hill, paint)
            }
            paint.color = Color.rgb(226, 48, 66)
            canvas.drawPath(Path().apply { moveTo(350f, 180f); lineTo(430f, 280f); lineTo(350f, 420f); lineTo(275f, 280f); close() }, paint)
            paint.color = Color.rgb(255, 205, 60)
            canvas.drawPath(Path().apply { moveTo(350f, 180f); lineTo(430f, 280f); lineTo(350f, 280f); close() }, paint)
            bitmap
        }
    }
}
