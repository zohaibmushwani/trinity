package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.LoopPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.MotionMath
import com.trinity.sample.domain.engine.MotionPart
import com.trinity.sample.domain.engine.MotionPose
import com.trinity.sample.domain.engine.Motions
import com.trinity.sample.domain.engine.TimelineEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadyMotionTest {
    private val both = Motion(enter = EnterPreset.POP, leave = EnterPreset.FADE, loop = LoopPreset.PULSE)
    private val project = EditorSnapshot(
        clips = listOf(MediaClip(id = "c", path = "/v.mp4", displayName = "c", durationMs = 8000, motion = both), MediaClip(id = "d", path = "/w.mp4", displayName = "d", durationMs = 4000)),
        textOverlays = listOf(TextOverlayItem(id = "t", text = "Hi", startMs = 0, endMs = 4000, motion = both)),
        stickers = listOf(StickerOverlayItem(id = "s", glyph = "*", endMs = 4000)),
        pipOverlays = listOf(PipOverlayItem(id = "p", path = "/p.jpg", endMs = 4000))
    )

    @Test
    fun `every kind that is seen can move, and only the one that was meant changes`() {
        for ((kind, id) in listOf(ItemKind.CLIP to "c", ItemKind.TEXT to "t", ItemKind.STICKER to "s", ItemKind.VIDEO_OVERLAY to "p")) {
            val ref = ItemRef(kind, id)
            val after = Motions.change(project, ref) { it.copy(enter = EnterPreset.SPIN) }
            assertEquals(EnterPreset.SPIN, Motions.of(after, ref)?.enter)
            assertEquals(project, Motions.change(after, ref) { Motions.of(project, ref)!! })
        }
    }

    @Test
    fun `sounds, effects and lost items have no movement`() {
        assertNull(Motions.of(project, ItemRef(ItemKind.SOUND, "c")))
        assertNull(Motions.of(project, ItemRef(ItemKind.CLIP, "gone")))
        assertSame(project, Motions.change(project, ItemRef(ItemKind.EFFECT, "c")) { it.copy(loop = LoopPreset.TURN) })
        assertEquals(project, Motions.change(project, ItemRef(ItemKind.TEXT, "gone")) { it.copy(loop = LoopPreset.TURN) })
    }

    @Test
    fun `nothing moves at a cut`() {
        for ((kind, id) in listOf(ItemKind.CLIP to "c", ItemKind.TEXT to "t")) {
            val cut = TimelineEditor.split(project, ItemRef(kind, id), 2000, "new")
            val first = Motions.of(cut, ItemRef(kind, id))!!
            val second = Motions.of(cut, ItemRef(kind, "new"))!!
            assertEquals(both.copy(leave = EnterPreset.NONE), first)
            assertEquals(both.copy(enter = EnterPreset.NONE), second)
        }
    }

    @Test
    fun `things go on in the direction of their name`() {
        assertTrue(MotionMath.pose(EnterPreset.SLIDE_LEFT, 0f).offsetX > 0.9f)
        assertTrue(MotionMath.leaving(EnterPreset.SLIDE_LEFT, 0f).offsetX < -0.9f)
        assertTrue(MotionMath.pose(EnterPreset.SLIDE_UP, 0f).offsetY > 0.9f)
        assertTrue(MotionMath.leaving(EnterPreset.SLIDE_UP, 0f).offsetY < -0.9f)
        assertTrue(MotionMath.pose(EnterPreset.DROP, 0f).offsetY < -0.9f)
        assertTrue(MotionMath.leaving(EnterPreset.DROP, 0f).offsetY > 0.9f)
    }

    @Test
    fun `every way out starts in place and ends out of sight`() {
        for (preset in EnterPreset.entries - EnterPreset.NONE) {
            assertEquals(preset.name, 0f, MotionMath.leaving(preset, 1f).let { it.offsetX + it.offsetY + it.rotationDeg }, 0f)
            assertEquals(preset.name, MotionPose(), MotionMath.pose(preset, 1f))
            val gone = MotionMath.leaving(preset, 0f)
            assertTrue(preset.name, gone.opacity <= 0f || gone.reveal <= 0f || maxOf(kotlin.math.abs(gone.offsetX), kotlin.math.abs(gone.offsetY)) >= 1f)
        }
    }

    @Test
    fun `the part that is played stays inside the item`() {
        val motion = Motion(enterMs = 1000, leaveMs = 700)
        assertEquals(2000L to 3500L, MotionPart.IN.playedSpan(motion, 2000, 9000))
        assertEquals(7800L to 9000L, MotionPart.OUT.playedSpan(motion, 2000, 9000))
        assertEquals(2000L to 5200L, MotionPart.LOOP.playedSpan(motion, 2000, 9000))
        for (part in MotionPart.entries) assertEquals(2000L to 2300L, part.playedSpan(motion, 2000, 2300))
        assertEquals(Motions.SHORTEST_MS, Motions.longestMs(50))
        assertEquals(Motions.LONGEST_MS, Motions.longestMs(60_000))
    }
}
