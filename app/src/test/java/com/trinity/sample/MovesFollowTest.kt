package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.FrameEdits
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.OwnMoves
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.TrimEdge
import com.trinity.sample.ui.screens.between
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Movement made by hand, when the clip under it gets another speed, other ends or another file. */
class MovesFollowTest {
    private val zoom = listOf(KeyframeItem("a", 0L), KeyframeItem("b", 8000L, scale = 2f, volume = 0.5f))
    private val clip = MediaClip(id = "c", path = "/c.mp4", durationMs = 10_000L, keyframes = zoom)
    private val ref = ItemRef(ItemKind.CLIP, "c")
    private val times = { it: MediaClip -> it.keyframes.map { k -> k.timeOffsetMs } }

    private fun trim(clip: MediaClip, edge: TrimEdge, ms: Long) = TimelineEditor.trim(EditorSnapshot(clips = listOf(clip)), ref, edge, ms).clips.single()

    @Test
    fun `at twice the speed the zoom still ends on the same picture`() {
        val fast = OwnMoves.follow(clip, clip.copy(speed = 2f))
        assertEquals(listOf(0L, 4000L), times(fast))
        assertEquals(2f, InterpolationEngine.poseOf(fast, fast.effectiveDurationMs).scale, 1e-4f)
        assertEquals(4000L, OwnMoves.after(fast, 0L))
        assertNull(OwnMoves.after(fast, 4000L))
    }

    @Test
    fun `a speed curve moves each moment to where its picture is`() {
        val curved = OwnMoves.follow(clip, clip.copy(speedCurve = SpeedCurvePreset.CUSTOM, curvePoints = listOf(SpeedPoint(0f, 4f), SpeedPoint(1f, 0.5f))))
        assertEquals(8000.0, ClipTimeMap.of(curved).toSourceMs(times(curved).last().toDouble()), 5.0)
        assertEquals(clip.keyframes, OwnMoves.follow(curved, clip).keyframes)
    }

    @Test
    fun `cutting off the start keeps the moments on their pictures and holds the look at the cut`() {
        val moved = clip.copy(keyframes = listOf(KeyframeItem("a", 1000L), KeyframeItem("b", 5000L, scale = 3f)))
        assertEquals(listOf(500L, 4500L), times(trim(moved, TrimEdge.START, 500L)))
        val cut = trim(moved, TrimEdge.START, 3000L)
        assertEquals(listOf(0L, 2000L), times(cut))
        assertEquals(InterpolationEngine.poseOf(moved, 3000L), InterpolationEngine.poseOf(cut, 0L))
        assertEquals(3f, InterpolationEngine.poseOf(cut, 2000L).scale, 0f)
        // Past the last moment only its look is left.
        val late = trim(moved, TrimEdge.START, 6000L)
        assertEquals(listOf(0L), times(late))
        assertEquals(3f, late.keyframes.single().scale, 0f)
    }

    @Test
    fun `cutting off the end holds the look there and the next moment is never outside`() {
        val cut = trim(clip, TrimEdge.END, -6000L)
        assertEquals(listOf(0L, 4000L), times(cut))
        assertEquals(InterpolationEngine.poseOf(clip, 4000L), InterpolationEngine.poseOf(cut, 4000L))
        // An older project can still have a moment after the end.
        val old = cut.copy(keyframes = zoom)
        assertNull(OwnMoves.after(old, 100L))
    }

    @Test
    fun `giving back what was cut off puts the moments back`() {
        val shorter = trim(clip.copy(keyframes = listOf(KeyframeItem("b", 5000L, scale = 2f))), TrimEdge.START, 2000L)
        assertEquals(listOf(3000L), times(shorter))
        assertEquals(listOf(5000L), times(trim(shorter, TrimEdge.START, -2000L)))
    }

    @Test
    fun `a trimmed fast clip counts in its own time`() {
        val fast = OwnMoves.follow(clip, clip.copy(speed = 2f))
        assertEquals(listOf(0L, 3000L), times(trim(fast, TrimEdge.START, 1000L)))
    }

    @Test
    fun `a photo that gets longer at its start moves its moments along`() {
        val photo = MediaClip(id = "c", path = "/p.jpg", durationMs = 3000L, isFreezeFrame = true, keyframes = listOf(KeyframeItem("a", 1000L), KeyframeItem("b", 2000L, scale = 2f)))
        assertEquals(listOf(2000L, 3000L), times(trim(photo, TrimEdge.START, -1000L)))
        assertEquals(listOf(1000L, 2000L), times(trim(photo, TrimEdge.END, 1000L)))
        assertEquals(listOf(0L, 500L), times(trim(photo, TrimEdge.START, 1500L)))
    }

    @Test
    fun `a clip without moments stays without`() {
        val plain = clip.copy(keyframes = emptyList())
        assertTrue(trim(plain, TrimEdge.START, 3000L).keyframes.isEmpty())
        assertTrue(OwnMoves.follow(plain, plain.copy(speed = 3f)).keyframes.isEmpty())
    }

    // --- Another file in its place ---

    private val old = clip.copy(speed = 2f, keepPitch = false, isMuted = true, volume = 0.4f, fadeInMs = 300L, fadeOutMs = 4000L)
    private fun replaced(new: MediaClip, before: MediaClip = old) = FrameEdits.replace(EditorSnapshot(clips = listOf(before)), "c", new).clips.single()

    @Test
    fun `a replaced video keeps movement, speed and sound settings`() {
        val got = replaced(MediaClip(id = "n", path = "/n.mp4", durationMs = 40_000L))
        assertEquals(old.keyframes, got.keyframes)
        assertEquals(old.copy(path = "/n.mp4", durationMs = 40_000L, trimEndMs = 40_000L), got)
    }

    @Test
    fun `what does not fit a shorter video is made to fit`() {
        val got = replaced(MediaClip(id = "n", path = "/n.mp4", durationMs = 6000L))
        assertEquals(3000L, got.effectiveDurationMs)
        assertEquals(listOf(0L, 3000L), times(got))
        assertEquals(3000L, got.fadeOutMs)
        // So short that it would be over before it is seen.
        val blink = replaced(MediaClip(id = "n", path = "/n.mp4", durationMs = 500L))
        assertEquals(1f, blink.speed, 0f)
        assertTrue(blink.isMuted)
    }

    @Test
    fun `a photo gets the movement but no speed or sound`() {
        val photo = MediaClip(id = "n", path = "/p.jpg", durationMs = 3000L, isFreezeFrame = true, isMuted = true)
        val got = replaced(photo, old.copy(speed = 1f))
        assertEquals(listOf(0L, 8000L), times(got))
        assertTrue(got.keyframes.all { it.volume == 1f })
        assertEquals(MediaClip().let { listOf(it.speed, it.volume, it.fadeInMs, it.fadeOutMs, it.keepPitch) }, got.let { listOf(it.speed, it.volume, it.fadeInMs, it.fadeOutMs, it.keepPitch) })
        // And a video in the place of a photo has its sound.
        assertFalse(replaced(MediaClip(id = "n", path = "/n.mp4", durationMs = 9000L), photo.copy(id = "c")).isMuted)
    }

    // --- The speed graph ---

    @Test
    fun `a point between two near ones stays where it is`() {
        val near = listOf(SpeedPoint(0f, 1f), SpeedPoint(0.014f, 2f), SpeedPoint(0.0986f, 1f), SpeedPoint(1f, 1f))
        assertEquals(0.014f, between(near, 1, 0.5f), 0f)
        val packed = listOf(SpeedPoint(0f, 1f), SpeedPoint(0.42f, 1f), SpeedPoint(0.47f, 1f), SpeedPoint(0.52f, 1f), SpeedPoint(1f, 1f))
        for (wanted in listOf(-1f, 0.46f, 0.47f, 2f)) assertEquals(0.47f, between(packed, 2, wanted), 1e-4f)
        assertEquals(0.3f, between(near, 2, 0.3f), 0f)
        assertEquals(0.95f, between(near, 2, 3f), 1e-4f)
    }
}
