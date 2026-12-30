package com.trinity.sample

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.domain.engine.EditHistory
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.ui.components.Lane
import com.trinity.sample.ui.components.Timeline
import com.trinity.sample.ui.components.TimelineActions
import com.trinity.sample.ui.components.TimelineState
import com.trinity.sample.ui.theme.TrinityTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Fingers on the real timeline. One dp is one pixel here, and one second is 24 dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TimelineTouchTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /** The first native picture call must come from this thread, or the test machine stops. */
    @Before
    fun loadPictures() {
        BitmapFactory.decodeFile(ShellSamples.files[0].path)
    }

    /** Holds the finger still at [x], [y] of the timeline until the item is picked up. */
    private fun hold(x: Float, y: Float) {
        rule.onNodeWithTag("timeline").performTouchInput { down(Offset(x, y)) }
        rule.mainClock.advanceTimeBy(700)
    }

    private fun clip(id: String, ms: Long) = MediaClip(id = id, path = "/$id.mp4", displayName = id, durationMs = ms)

    /** Keeps the project as the editor does. */
    private inner class Editor(start: EditorSnapshot) : TimelineActions {
        var project by mutableStateOf(start)
        var selection by mutableStateOf<ItemRef?>(null)
        val position = mutableLongStateOf(0L)
        val history = EditHistory<EditorSnapshot>()
        val seeks = mutableListOf<Long>()
        var snaps = 0
        var adds = 0
        private var base = start
        val state = TimelineState(this)

        override fun seekTo(ms: Long) {
            seeks += ms
            position.longValue = ms.coerceIn(0L, project.totalDurationMs)
        }
        override fun select(item: ItemRef?) { selection = item }
        override fun startDrag() { base = project }
        override fun drag(change: (EditorSnapshot) -> EditorSnapshot) { project = change(base) }
        /** A clip that was still on its way, as the view model takes it in. */
        fun arrive(clip: MediaClip) {
            base = base.copy(clips = base.clips + clip)
            project = project.copy(clips = project.clips + clip)
        }
        override fun endDrag() { if (project != base) history.record(base) }
        override fun onSnap() { snaps++ }
        override fun add(lane: Lane) = Unit
        override fun openAdd() { adds++ }
        override fun openJoin(clipId: String) = Unit
        override fun muteClips(muted: Boolean) { project = TimelineEditor.muteClips(project, muted) }

        fun show(rtl: Boolean = false) = rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                TrinityTheme {
                    Box(Modifier.width(400.dp).height(330.dp)) { Timeline(project, selection, { position.longValue }, state, this@Editor, { emptyList() }) }
                }
            }
        }
    }

    private fun clipRef(id: String) = ItemRef(ItemKind.CLIP, id)

    @Test
    fun `trimming shows the picture at the edge and comes back, as one undo step`() {
        val editor = Editor(EditorSnapshot(clips = listOf(clip("a", 5000), clip("b", 5000)))).apply {
            selection = clipRef("a")
            position.longValue = 1000L
            show()
        }
        rule.onNodeWithTag("trim_end").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-6f, 0f)) }
        }
        assertTrue(editor.project.clips[0].effectiveDurationMs < 4000)
        assertEquals("the preview is at the edge", editor.project.clips[0].effectiveDurationMs - 1, editor.position.longValue)
        rule.onNodeWithTag("trim_end").performTouchInput { up() }
        assertEquals(1000L, editor.position.longValue)
        assertEquals(5000L, editor.history.undo(editor.project)!!.clips[0].effectiveDurationMs)
        assertFalse(editor.history.canUndo)
    }

    @Test
    fun `a trimmed edge sticks to a beat`() {
        val editor = Editor(EditorSnapshot(clips = listOf(clip("a", 5000)), beatMarkersMs = listOf(3000))).apply {
            selection = clipRef("a")
            show()
        }
        // 47 of the 48 pixels to the beat, after the part that starts a drag.
        rule.onNodeWithTag("trim_end").performTouchInput {
            down(center)
            moveBy(Offset(-viewConfiguration.touchSlop - 0.1f, 0f))
            repeat(9) { moveBy(Offset(-5f, 0f)) }
        }
        assertEquals(3000L, editor.project.clips[0].effectiveDurationMs)
        assertEquals(3000L, editor.state.snapMs)
        assertEquals(1, editor.snaps)
        rule.onNodeWithTag("trim_end").performTouchInput { up() }
        assertEquals(null, editor.state.snapMs)
    }

    @Test
    fun `holding a handle at the edge of the screen goes on by itself and stops at the end of the source`() {
        val editor = Editor(EditorSnapshot(clips = listOf(clip("a", 60_000).copy(trimEndMs = 5000)))).apply {
            selection = clipRef("a")
            show()
        }
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("trim_end").performTouchInput { down(center); moveBy(Offset(30f, 0f)); moveBy(Offset(46f, 0f)) }
        rule.mainClock.advanceTimeBy(500)
        val early = editor.project.clips[0].effectiveDurationMs
        rule.mainClock.advanceTimeBy(1000)
        val later = editor.project.clips[0].effectiveDurationMs
        assertTrue("$early then $later", early > 8000 && later > early + 5000)
        rule.mainClock.advanceTimeBy(8000)
        assertEquals(60_000L, editor.project.clips[0].effectiveDurationMs)
        rule.onNodeWithTag("trim_end").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        assertEquals(0L, editor.position.longValue)
    }

    @Test
    fun `a clip can be carried past many others`() {
        val editor = Editor(EditorSnapshot(clips = List(60) { clip("c$it", 2000) })).apply { show() }
        rule.mainClock.autoAdvance = false
        hold(220f, 60f)
        rule.onNodeWithTag("timeline").performTouchInput { moveTo(Offset(300f, 60f)); moveTo(Offset(395f, 60f)) }
        rule.mainClock.advanceTimeBy(9000)
        rule.onNodeWithTag("timeline").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals("c0", editor.project.clips.last().id)
        assertEquals("the playhead goes with the clip", 118_000L, editor.position.longValue)
        assertEquals("c0", editor.history.undo(editor.project)!!.clips.first().id)
    }

    @Test
    fun `a clip that arrives while another one is trimmed or carried stays`() {
        val editor = Editor(EditorSnapshot(clips = listOf(clip("a", 5000), clip("b", 5000)))).apply {
            selection = clipRef("a")
            show()
        }
        rule.onNodeWithTag("trim_end").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(-6f, 0f)) }
        }
        rule.runOnIdle { editor.arrive(clip("c", 2000)) }
        rule.onNodeWithTag("trim_end").performTouchInput {
            repeat(5) { moveBy(Offset(-6f, 0f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(listOf("a", "b", "c"), editor.project.clips.map { it.id })
        assertTrue(editor.project.clips[0].effectiveDurationMs < 4000)

        rule.mainClock.autoAdvance = false
        hold(220f, 60f)
        rule.onNodeWithTag("timeline").performTouchInput { moveTo(Offset(300f, 60f)) }
        editor.arrive(clip("d", 2000))
        rule.onNodeWithTag("timeline").performTouchInput { moveTo(Offset(395f, 60f)) }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithTag("timeline").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c", "d"), editor.project.clips.map { it.id }.toSet())
        assertEquals("it was carried", "b", editor.project.clips.first().id)
    }

    @Test
    fun `an overlay dragged down a row goes behind the other one`() {
        fun overlay(id: String) = PipOverlayItem(id = id, path = "/$id.jpg", displayName = id, startMs = 0, endMs = 4000)
        val editor = Editor(EditorSnapshot(clips = listOf(clip("a", 9000)), pipOverlays = listOf(overlay("back"), overlay("front")))).apply { show() }
        // The row of the one in front is right below the clips.
        hold(230f, 30f + 62f + 24f)
        rule.onNodeWithTag("timeline").performTouchInput {
            repeat(12) { moveBy(Offset(0f, 5f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(listOf("front", "back"), editor.project.pipOverlays.map { it.id })
        assertEquals("time did not change", 0L, editor.project.pipOverlays[0].startMs)
    }

    @Test
    fun `an item that opens a new row stays under the finger`() {
        val editor = Editor(
            EditorSnapshot(
                clips = listOf(clip("a", 20_000)),
                textOverlays = listOf(TextOverlayItem(id = "one", text = "One", startMs = 0, endMs = 2000), TextOverlayItem(id = "two", text = "Two", startMs = 3000, endMs = 5000))
            )
        ).apply { show() }
        hold(296f, 30f + 62f + 2f + 24f)
        rule.onNodeWithTag("timeline").performTouchInput {
            repeat(12) { moveBy(Offset(-5f, 0f)) }
        }
        rule.waitForIdle()
        assertTrue("still held", editor.state.isDragging)
        assertTrue(editor.project.textOverlays[1].startMs < 2000)
        rule.onNodeWithTag("timeline").performTouchInput { up() }
        assertTrue(editor.history.canUndo)
    }

    @Test
    fun `only what is near the screen is laid out in a long project, and zoom reaches single beats`() {
        val total = 30 * 60_000L
        val editor = Editor(
            EditorSnapshot(
                clips = List(60) { clip("c$it", total / 60) },
                textOverlays = List(400) { TextOverlayItem(id = "t$it", text = "Line $it", startMs = it * 4500L, endMs = it * 4500L + 4000) },
                sounds = listOf(SoundItem(id = "song", path = "/s", title = "Song", sourceDurationMs = total, trimEndMs = total)),
                beatMarkersMs = List(3600) { it * 500L }
            )
        ).apply {
            position.longValue = total / 2
            show()
        }
        assertTrue(rule.onAllNodes(hasTestTagPrefix("item_")).fetchSemanticsNodes().size < 20)
        rule.onAllNodesWithTag("item_c0").assertCountEquals(0)
        rule.runOnIdle { editor.state.zoomBy(100f) }
        rule.waitForIdle()
        assertEquals(120f, editor.state.pxPerSecond)
        rule.onNodeWithTag("item_song").assertIsDisplayed()
        rule.runOnIdle { editor.position.longValue = total }
        rule.onNodeWithTag("item_c59").assertIsDisplayed()
    }

    @Test
    fun `two taps on the ruler show everything and two more go back`() {
        val editor = Editor(EditorSnapshot(clips = List(60) { clip("c$it", 30_000) })).apply { show() }
        rule.onNodeWithTag("timeline").performTouchInput { doubleClick(Offset(260f, 14f)) }
        rule.waitForIdle()
        assertTrue(editor.state.isOverview)
        rule.onNodeWithTag("item_c0").assertExists()
        rule.onNodeWithTag("item_c59").assertExists()
        rule.onNodeWithTag("timeline_fit").performClick()
        rule.waitForIdle()
        assertFalse(editor.state.isOverview)
        rule.onAllNodesWithTag("item_c59").assertCountEquals(0)
    }

    @Test
    fun `a clip of a third of a second can be tapped`() {
        val editor = Editor(EditorSnapshot(clips = listOf(clip("long", 5000), clip("tiny", 300)))).apply {
            position.longValue = 5150L
            show()
        }
        rule.onNodeWithTag("item_tiny").performClick()
        assertEquals("tiny", editor.selection?.id)
    }

    @Test
    fun `a tap on a movement point goes there, also right to left`() {
        val pinned = clip("a", 8000).copy(keyframes = listOf(KeyframeItem(timeOffsetMs = 0), KeyframeItem(timeOffsetMs = 4000)))
        val editor = Editor(EditorSnapshot(clips = listOf(pinned))).apply {
            selection = clipRef("a")
            show(rtl = true)
        }
        // 4 s are 96 dp to the left of the playhead in the middle.
        rule.onNodeWithTag("timeline").performTouchInput { down(Offset(200f - 96f, 80f)); up() }
        rule.waitForIdle()
        assertEquals(4000L, editor.position.longValue)
    }

    @Test
    fun `the head of the video lane turns all clip sound off and on`() {
        val editor = Editor(EditorSnapshot(clips = listOf(clip("a", 4000), clip("b", 4000)))).apply { show() }
        rule.onNodeWithTag("lane_mute").performClick()
        assertTrue(editor.project.clips.all { it.isMuted })
        rule.onNodeWithTag("lane_mute").performClick()
        assertTrue(editor.project.clips.none { it.isMuted })
        rule.onNodeWithContentDescription("Add").assertExists()
        rule.onNodeWithTag("timeline_add_clip").performClick()
        assertEquals(1, editor.adds)
    }
}

private fun hasTestTagPrefix(start: String) = SemanticsMatcher("tag starts with $start") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(start) == true }
