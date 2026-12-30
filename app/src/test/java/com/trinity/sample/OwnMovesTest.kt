package com.trinity.sample

import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Place
import com.trinity.sample.domain.engine.EvaluatedKeyframe
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.OwnMoves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OwnMovesTest {
    private val clip = MediaClip(id = "c", path = "/v.mp4", displayName = "c", durationMs = 6000)

    @Test
    fun `the first moment starts from the place of the clip`() {
        val placed = clip.copy(place = Place(scale = 1.8f, offsetX = 0.3f))
        val kept = OwnMoves.set(placed, 1000, InterpolationEngine.poseOf(placed, 1000))
        assertEquals(1.8f, InterpolationEngine.poseOf(kept, 5000).scale, 0f)
        assertEquals(0.3f, InterpolationEngine.poseOf(kept, 0).offsetX, 0f)
    }

    @Test
    fun `a change close to a moment changes that moment`() {
        val one = OwnMoves.set(clip, 1000, EvaluatedKeyframe(scale = 2f))
        val same = OwnMoves.set(one, 1090, EvaluatedKeyframe(scale = 3f))
        assertEquals(1000L, same.keyframes.single().timeOffsetMs)
        assertEquals(3f, same.keyframes.single().scale, 0f)
        assertEquals(2, OwnMoves.set(one, 1200, EvaluatedKeyframe()).keyframes.size)
    }

    @Test
    fun `the closest of two moments is meant`() {
        val two = OwnMoves.set(OwnMoves.set(clip, 1000, EvaluatedKeyframe()), 1150, EvaluatedKeyframe(scale = 2f))
        assertEquals(2f, OwnMoves.near(two, 1100)!!.scale, 0f)
    }

    @Test
    fun `volume moves too and values stay in reach`() {
        val quiet = OwnMoves.set(OwnMoves.set(clip, 0, EvaluatedKeyframe(volume = 1f)), 2000, EvaluatedKeyframe(volume = -3f, scale = 99f, offsetX = -7f))
        assertEquals(0.5f, InterpolationEngine.poseOf(quiet, 1000).volume, 0.01f)
        val last = quiet.keyframes.last()
        assertEquals(listOf(0f, 5f, -1f), listOf(last.volume, last.scale, last.offsetX))
    }

    @Test
    fun `the buttons go from moment to moment`() {
        val three = listOf(500L, 2000L, 5000L).fold(clip) { c, at -> OwnMoves.set(c, at, EvaluatedKeyframe()) }
        assertEquals(500L to 5000L, OwnMoves.before(three, 2000) to OwnMoves.after(three, 2000))
        // The picture shown can be a little beside the moment.
        assertEquals(500L to 5000L, OwnMoves.before(three, 2030) to OwnMoves.after(three, 1970))
        assertEquals(2000L to 5000L, OwnMoves.before(three, 3000) to OwnMoves.after(three, 3000))
        assertNull(OwnMoves.before(three, 500))
        assertNull(OwnMoves.after(three, 5000))
        assertNull(OwnMoves.after(clip, 0))
    }

    @Test
    fun `a moment after the end is put at the end`() {
        assertEquals(6000L, OwnMoves.set(clip, 9000, EvaluatedKeyframe()).keyframes.single().timeOffsetMs)
    }
}
