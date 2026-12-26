package com.trinity.sample

import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.domain.engine.DefaultTimelineMathEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineMathEngineTest {

    private val engine = DefaultTimelineMathEngine(minSegmentDurationMs = 300L)

    private fun sampleClip(
        id: String = "c1",
        name: String = "Clip 1",
        durationMs: Long = 5000L,
        trimStartMs: Long = 0L,
        trimEndMs: Long = durationMs,
        speed: Float = 1.0f
    ) = MediaClip(
        id = id,
        path = "/tmp/$id.mp4",
        displayName = name,
        durationMs = durationMs,
        trimStartMs = trimStartMs,
        trimEndMs = trimEndMs,
        speed = speed
    )

    @Test
    fun `totalDurationMs handles empty list and variable speeds`() {
        assertEquals(0L, engine.totalDurationMs(emptyList()))
        val clips = listOf(
            sampleClip(id = "a", durationMs = 4000L, speed = 2.0f), // 2000ms effective
            sampleClip(id = "b", durationMs = 3000L, speed = 0.5f)  // 6000ms effective
        )
        assertEquals(8000L, engine.totalDurationMs(clips))
    }

    @Test
    fun `locatePlayhead clamps negative and oversized timestamps`() {
        val clips = listOf(
            sampleClip(id = "a", durationMs = 4000L),
            sampleClip(id = "b", durationMs = 6000L)
        )
        assertNull(engine.locatePlayhead(emptyList(), 500L))

        val negative = engine.locatePlayhead(clips, -500L)
        assertEquals(0, negative?.clipIndex)
        assertEquals(0L, negative?.localPositionMs)

        val pastEnd = engine.locatePlayhead(clips, 99_999L)
        assertEquals(1, pastEnd?.clipIndex)
        assertEquals(6000L, pastEnd?.localPositionMs)

        val middleSecond = engine.locatePlayhead(clips, 5500L)
        assertEquals(1, middleSecond?.clipIndex)
        assertEquals(1500L, middleSecond?.localPositionMs)
    }

    @Test
    fun `splitClipAt succeeds in middle and rejects near edges`() {
        val clips = listOf(sampleClip(id = "a", durationMs = 4000L))

        assertNull(engine.splitClipAt(emptyList(), 1000L))
        assertNull(engine.splitClipAt(clips, 100L))   // < 300ms from start
        assertNull(engine.splitClipAt(clips, 3850L))  // < 300ms from end

        val split = engine.splitClipAt(clips, 1500L)
        assertNotNull(split)
        assertEquals(2, split!!.size)
        assertEquals(1500L, split[0].effectiveDurationMs)
        assertEquals(2500L, split[1].effectiveDurationMs)
        assertNotEquals(split[0].id, split[1].id)
    }

    @Test
    fun `trimClip clamps negative inverted and oversized bounds`() {
        val clip = sampleClip(durationMs = 5000L)
        val clampedNeg = engine.trimClip(clip, -200L, 100L)
        assertEquals(0L, clampedNeg.trimStartMs)
        assertTrue(clampedNeg.trimEndMs >= 300L)

        val inverted = engine.trimClip(clip, 4000L, 1000L)
        assertTrue(inverted.trimEndMs - inverted.trimStartMs >= 300L)
        assertTrue(inverted.trimEndMs <= 5000L)

        val oversized = engine.trimClip(clip, 1000L, 99_000L)
        assertEquals(1000L, oversized.trimStartMs)
        assertEquals(5000L, oversized.trimEndMs)
    }

    @Test
    fun `moveClip and duplicateClip stay safe on boundary indices`() {
        val clips = listOf(sampleClip(id = "a"), sampleClip(id = "b"), sampleClip(id = "c"))
        assertEquals(clips, engine.moveClip(clips, -1, 1))
        assertEquals(clips, engine.moveClip(clips, 0, 99))

        val moved = engine.moveClip(clips, 0, 2)
        assertEquals(listOf("b", "c", "a"), moved.map { it.id })

        val duplicated = engine.duplicateClip(clips, 1)
        assertEquals(4, duplicated.size)
        assertNotEquals(duplicated[1].id, duplicated[2].id)
        assertEquals(clips, engine.duplicateClip(clips, 10))
    }

    @Test
    fun `active overlays filter strictly by playhead window`() {
        val fx = EffectSegment(
            preset = EffectPreset(1, "Flash", "Flash", "effect/flashWhite", "#FFFFFF"),
            startMs = 1000L,
            endMs = 3000L
        )
        assertTrue(engine.activeEffectsAt(listOf(fx), 500L).isEmpty())
        assertEquals(1, engine.activeEffectsAt(listOf(fx), 2000L).size)
        assertTrue(engine.activeEffectsAt(listOf(fx), 3500L).isEmpty())

        val title = TextOverlayItem(text = "Hello", startMs = 2000L, endMs = 4500L)
        assertTrue(engine.activeTextOverlaysAt(listOf(title), 1000L).isEmpty())
        assertEquals(1, engine.activeTextOverlaysAt(listOf(title), 2500L).size)
    }

    @Test
    fun `export profile estimates realistic positive file size`() {
        val profile = ExportProfile(videoBitRateKbps = 2000, audioBitRateKbps = 128)
        assertEquals(0L, profile.estimateFileSizeBytes(0L))
        assertEquals(0L, profile.estimateFileSizeBytes(-1000L))
        val tenSecBytes = profile.estimateFileSizeBytes(10_000L)
        assertTrue("Expected > 2MB for 10s at 2.128Mbps", tenSecBytes > 2_000_000L)
    }
}
