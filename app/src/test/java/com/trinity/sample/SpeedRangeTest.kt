package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.SpeedLimits
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.TrimEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedRangeTest {
    private fun clip(ms: Long, speed: Float) = MediaClip(id = "a", path = "/a", durationMs = ms, speed = speed)
    private val ref = ItemRef(ItemKind.CLIP, "a")

    @Test
    fun `a clip plays from ten times slower to a hundred times faster`() {
        assertEquals(100_000L, clip(10_000, 0.1f).effectiveDurationMs)
        assertEquals(600L, clip(60_000, 100f).effectiveDurationMs)
        // Beyond the ends, and nonsense.
        assertEquals(600L, clip(60_000, 5000f).effectiveDurationMs)
        assertEquals(100_000L, clip(10_000, 0.001f).effectiveDurationMs)
        for (bad in listOf(0f, -2f, Float.NaN, Float.POSITIVE_INFINITY)) assertEquals(10_000L, clip(10_000, bad).effectiveDurationMs)
    }

    @Test
    fun `a clip never gets too short to see, and its pictures still fill it`() {
        for (ms in listOf(100L, 101L, 333L, 5_000L, 9_999L)) {
            val fast = clip(ms, 100f)
            assertEquals(100L, fast.effectiveDurationMs)
            val map = ClipTimeMap.of(fast)
            assertEquals(100.0, map.timelineMs, 0.01)
            assertEquals(ms.toDouble(), map.toSourceMs(100.0), 0.1)
        }
        val curve = clip(150, 1f).copy(speedCurve = SpeedCurvePreset.CUSTOM, curvePoints = listOf(SpeedPoint(0f, 10f), SpeedPoint(1f, 10f)))
        assertEquals(100L, curve.effectiveDurationMs)
        assertEquals(100.0, ClipTimeMap.of(curve).timelineMs, 0.01)
    }

    @Test
    fun `points of a curve go from a tenth to ten`() {
        val wild = clip(10_000, 1f).copy(speedCurve = SpeedCurvePreset.CUSTOM, curvePoints = listOf(SpeedPoint(0f, 80f), SpeedPoint(1f, 0.01f)))
        assertEquals(listOf(10f, 0.1f), wild.speedPoints.map { it.second })
        // Length is linear in slowness: halfway between 0.1 and 10.
        assertEquals(50_500L, wild.effectiveDurationMs)
    }

    @Test
    fun `a cut at any speed keeps the length and the pictures`() {
        for (speed in listOf(0.1f, 0.35f, 3.4f, 27f, 100f)) {
            val whole = clip(120_000, speed)
            val at = whole.effectiveDurationMs / 3
            val halves = TimelineEditor.split(EditorSnapshot(clips = listOf(whole)), ref, at, "b").clips
            assertEquals(2, halves.size)
            assertEquals(whole.effectiveDurationMs.toDouble(), halves.sumOf { it.effectiveDurationMs }.toDouble(), 1.0)
            assertEquals(halves[0].trimEndMs, halves[1].trimStartMs)
            // One step of the file, a millisecond, is ten on the timeline at the slowest speed.
            assertEquals(at.toDouble(), halves[0].effectiveDurationMs.toDouble(), maxOf(1.0, 1 / speed.toDouble()))
        }
    }

    @Test
    fun `an edge stays under the finger at any speed`() {
        for (speed in listOf(0.1f, 1f, 10f, 100f)) {
            val whole = clip(600_000, speed)
            val before = whole.effectiveDurationMs
            for (edge in TrimEdge.entries) {
                val delta = if (edge == TrimEdge.END) -700L else 700L
                val after = TimelineEditor.trim(EditorSnapshot(clips = listOf(whole)), ref, edge, delta).clips.single()
                assertEquals(before - 700.0, after.effectiveDurationMs.toDouble(), maxOf(1.0, 1 / speed.toDouble()))
            }
        }
    }

    @Test
    fun `a very short fast clip does not grow when it is trimmed`() {
        val short = clip(10_000, 100f).copy(trimStartMs = 4_000, trimEndMs = 9_000)
        for (edge in TrimEdge.entries) {
            val inward = if (edge == TrimEdge.END) -50L else 50L
            val after = TimelineEditor.trim(EditorSnapshot(clips = listOf(short)), ref, edge, inward).clips.single()
            assertEquals(4_000L to 9_000L, after.trimStartMs to after.trimEndMs)
        }
    }

    @Test
    fun `the ruler covers everything and is easy near normal speed`() {
        assertEquals(0.1f, SpeedLimits.atShare(0f), 0f)
        assertEquals(100f, SpeedLimits.atShare(1f), 0f)
        assertEquals(1f, SpeedLimits.atShare(SpeedLimits.shareOf(1f)), 0f)
        assertTrue(SpeedLimits.shareOf(4f) - SpeedLimits.shareOf(0.25f) > 0.55f)
        var last = 0f
        for (i in 0..200) {
            val speed = SpeedLimits.atShare(i / 200f)
            assertTrue(speed >= last)
            assertEquals(speed, SpeedLimits.round(SpeedLimits.atShare(SpeedLimits.shareOf(speed))), 0.0001f)
            last = speed
        }
        assertEquals(0.1f, SpeedLimits.atShare(-1f), 0f)
        assertEquals(100f, SpeedLimits.atShare(7f), 0f)
    }

    @Test
    fun `older projects keep their length`() {
        assertEquals(2_500L, clip(10_000, 4f).effectiveDurationMs)
        assertEquals(40_000L, clip(10_000, 0.25f).effectiveDurationMs)
    }
}
