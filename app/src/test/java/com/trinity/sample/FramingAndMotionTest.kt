package com.trinity.sample

import com.google.gson.Gson
import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.LoopPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.domain.engine.MotionMath
import com.trinity.sample.domain.engine.MotionPose
import com.trinity.sample.engine.FramingMath
import com.trinity.sample.engine.UvMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FramingAndMotionTest {
    private fun UvMap.at(u: Float, v: Float) = x(u, v) to y(u, v)

    private fun assertPlace(x: Float, y: Float, got: Pair<Float, Float>) {
        assertEquals(x, got.first, 1e-4f)
        assertEquals(y, got.second, 1e-4f)
    }

    @Test
    fun `without framing the whole picture is seen`() {
        val framed = FramingMath.frame(1920f, 1080f, Framing())
        assertEquals(1920f, framed.width)
        assertPlace(0.3f, 0.7f, framed.uv.at(0.3f, 0.7f))
    }

    @Test
    fun `a crop shows only its own part`() {
        val framed = FramingMath.frame(1000f, 500f, Framing(CropArea(0.25f, 0.5f, 0.75f, 1f)))
        assertEquals(500f, framed.width, 0.1f)
        assertEquals(250f, framed.height, 0.1f)
        assertPlace(0.25f, 0.5f, framed.uv.at(0f, 0f))
        assertPlace(0.75f, 1f, framed.uv.at(1f, 1f))
    }

    @Test
    fun `a quarter turn is clockwise and swaps the sides`() {
        val framed = FramingMath.frame(1000f, 500f, Framing(quarterTurns = 1))
        assertEquals(500f, framed.width, 0.1f)
        assertEquals(1000f, framed.height, 0.1f)
        // What was at the bottom left is now at the top left.
        assertPlace(0f, 1f, framed.uv.at(0f, 0f))
        assertPlace(0f, 0f, framed.uv.at(1f, 0f))
        // Four turns are none.
        assertPlace(0.2f, 0.9f, FramingMath.frame(1000f, 500f, Framing(quarterTurns = 4)).uv.at(0.2f, 0.9f))
    }

    @Test
    fun `mirroring turns around what is seen after a turn`() {
        assertPlace(0.8f, 0.3f, FramingMath.frame(100f, 100f, Framing(mirrorX = true)).uv.at(0.2f, 0.3f))
        assertPlace(0f, 0f, FramingMath.frame(100f, 50f, Framing(quarterTurns = 1, mirrorX = true)).uv.at(0f, 0f))
    }

    @Test
    fun `straightening never shows anything beside the picture`() {
        for (degrees in -45..45 step 5) for (crop in listOf(CropArea(), CropArea(0f, 0f, 0.4f, 0.3f), CropArea(0.5f, 0.2f, 1f, 1f))) {
            for (turns in 0..3) {
                val uv = FramingMath.frame(1080f, 1920f, Framing(crop, turns, degrees.toFloat())).uv
                for (u in listOf(0f, 1f)) for (v in listOf(0f, 1f)) {
                    val (x, y) = uv.at(u, v)
                    assertTrue("$degrees $crop $turns: $x $y", x in -1e-3f..1.001f && y in -1e-3f..1.001f)
                }
            }
        }
    }

    @Test
    fun `an item is in place between coming in and going away`() {
        val all = EnterPreset.entries.flatMap { a -> EnterPreset.entries.map { b -> Motion(a, 500L, b, 500L) } }
        all.forEach { assertEquals(it.toString(), MotionPose(), MotionMath.at(it, 1000.0, 2000.0)) }
        assertEquals(0f, MotionMath.at(Motion(enter = EnterPreset.FADE), 0.0, 2000.0).opacity)
        assertEquals(0f, MotionMath.at(Motion(leave = EnterPreset.FADE), 2000.0, 2000.0).opacity)
        assertEquals(0.5f, MotionMath.at(Motion(enter = EnterPreset.TYPE, enterMs = 400L), 200.0, 2000.0).reveal, 1e-3f)
    }

    @Test
    fun `movements share a short item`() {
        val motion = Motion(EnterPreset.FADE, 1000L, EnterPreset.FADE, 1000L)
        assertEquals(1f, MotionMath.at(motion, 200.0, 400.0).opacity, 1e-3f)
    }

    @Test
    fun `loops start and end in the same place`() {
        LoopPreset.entries.filter { it != LoopPreset.TURN }.forEach {
            val a = MotionMath.loop(it, 0f)
            val b = MotionMath.loop(it, 1f)
            assertEquals(it.name, a.scale, b.scale, 1e-3f)
            assertEquals(it.name, a.opacity, b.opacity, 1e-3f)
            assertEquals(it.name, a.rotationDeg, b.rotationDeg, 1e-2f)
        }
    }

    @Test
    fun `an item from an older project gets the usual value of every new field`() {
        val clip = Gson().fromJson("""{"id":"a","path":"/x.mp4","displayName":"x","durationMs":5000,"trimEndMs":5000}""", MediaClip::class.java)
        assertEquals(MediaClip(id = "a", path = "/x.mp4", displayName = "x", durationMs = 5000L), clip)
        val title = Gson().fromJson("""{"id":"t","text":"Hi"}""", TextOverlayItem::class.java)
        assertEquals(TextOverlayItem(id = "t", text = "Hi"), title)
    }
}
