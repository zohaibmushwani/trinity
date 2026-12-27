package com.trinity.sample

import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.domain.engine.InterpolationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedCurveAndKeyframeTest {

    @Test
    fun speedCurve_evaluatesAndClampsBoundaries() {
        assertEquals(1.5f, InterpolationEngine.evaluateSpeedCurve(SpeedCurvePreset.NONE, 0.5f, 1.5f), 0.001f)
        val heroStart = InterpolationEngine.evaluateSpeedCurve(SpeedCurvePreset.HERO, -0.2f)
        val heroMid = InterpolationEngine.evaluateSpeedCurve(SpeedCurvePreset.HERO, 0.5f)
        val heroEnd = InterpolationEngine.evaluateSpeedCurve(SpeedCurvePreset.HERO, 1.4f)
        assertEquals(2.0f, heroStart, 0.01f)
        assertTrue("Hero climax should be slow motion", heroMid < 0.6f)
        assertEquals(1.8f, heroEnd, 0.01f)
    }

    @Test
    fun keyframes_handlesEmptySingleUnsortedAndLerp() {
        val empty = InterpolationEngine.evaluateKeyframes(emptyList(), 500L)
        assertEquals(1.0f, empty.scale, 0.001f)
        assertEquals(1.0f, empty.opacity, 0.001f)

        val single = listOf(KeyframeItem(timeOffsetMs = 1000L, scale = 1.6f, rotationDeg = 15f))
        assertEquals(1.6f, InterpolationEngine.evaluateKeyframes(single, 0L).scale, 0.001f)
        assertEquals(15f, InterpolationEngine.evaluateKeyframes(single, 5000L).rotationDeg, 0.001f)

        // Intentionally unsorted pins
        val unsorted = listOf(
            KeyframeItem(timeOffsetMs = 2000L, scale = 2.0f, offsetX = 0.2f, opacity = 0.5f),
            KeyframeItem(timeOffsetMs = 0L, scale = 1.0f, offsetX = 0.0f, opacity = 1.0f)
        )
        val mid = InterpolationEngine.evaluateKeyframes(unsorted, 1000L)
        assertEquals(1.5f, mid.scale, 0.02f)
        assertEquals(0.1f, mid.offsetX, 0.02f)
        assertEquals(0.75f, mid.opacity, 0.02f)
    }

    @Test
    fun canvasFitTransform_fillAndFitWorkAcrossOrientations() {
        // Landscape video (16:9) inside portrait canvas (9:16)
        val fill = InterpolationEngine.computeCanvasFitTransform(1920, 1080, 1080, 1920, CanvasScaleMode.FILL)
        assertTrue("FILL should crop width (>1) when video is wider than canvas", fill.scaleX > 3.0f)
        assertEquals(1.0f, fill.scaleY, 0.001f)

        val fit = InterpolationEngine.computeCanvasFitTransform(1920, 1080, 1080, 1920, CanvasScaleMode.FIT)
        assertEquals(1.0f, fit.scaleX, 0.001f)
        assertTrue("FIT should shrink height (<1) when video is wider than canvas", fit.scaleY < 0.35f)

        // Portrait video (9:16) inside square canvas (1:1)
        val blurFg = InterpolationEngine.computeCanvasFitTransform(1080, 1920, 1080, 1080, CanvasScaleMode.BLUR_BG)
        assertTrue("BLUR_BG foreground should preserve full portrait height", blurFg.scaleX < 0.6f)
        assertEquals(1.0f, blurFg.scaleY, 0.001f)
    }

    @Test
    fun beatMarkerSnapping_snapsOnlyWithinThreshold() {
        val beats = listOf(1000L, 2200L, 3500L)
        assertEquals(2200L, InterpolationEngine.snapToNearestBeat(2110L, beats, thresholdMs = 160L))
        assertEquals(1500L, InterpolationEngine.snapToNearestBeat(1500L, beats, thresholdMs = 160L))
        assertEquals(1234L, InterpolationEngine.snapToNearestBeat(1234L, emptyList(), thresholdMs = 160L))
    }

    @Test
    fun `the user's own curve sets the length and survives a split`() {
        val clip = MediaClip(
            id = "a", path = "/a", displayName = "a", durationMs = 10_000,
            speedCurve = SpeedCurvePreset.CUSTOM, curvePoints = listOf(SpeedPoint(0f, 2f), SpeedPoint(1f, 2f))
        )
        assertEquals(5_000L, clip.effectiveDurationMs)
        val project = EditorSnapshot(clips = listOf(clip))
        val halves = TimelineEditor.split(project, ItemRef(ItemKind.CLIP, "a"), 2_000L, "b").clips
        assertEquals(listOf(2_000L, 3_000L), halves.map { it.effectiveDurationMs })
    }
}
