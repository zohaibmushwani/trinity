package com.trinity.sample

import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.Framing
import com.trinity.sample.engine.CropBox
import com.trinity.sample.engine.CropHandle
import com.trinity.sample.engine.CropStage
import com.trinity.sample.engine.FramingMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropStageTest {
    private val full = CropStage(1000f, 500f)

    private fun assertBox(left: Float, top: Float, right: Float, bottom: Float, got: CropBox) {
        val text = got.toString()
        assertEquals(text, left, got.left, 0.1f)
        assertEquals(text, top, got.top, 0.1f)
        assertEquals(text, right, got.right, 0.1f)
        assertEquals(text, bottom, got.bottom, 0.1f)
    }

    /** Which share of the source the user sees at a place on the stage, from what the stage shows. */
    private fun CropStage.sourceAt(x: Float, y: Float): Pair<Float, Float> {
        val angle = -seenTilt * PI.toFloat() / 180f
        val flatX = (cos(angle) * x - sin(angle) * y) * (if (mirrorX) -1 else 1)
        val flatY = (sin(angle) * x + cos(angle) * y) * (if (mirrorY) -1 else 1)
        val u = flatX / width + 0.5f
        val v = flatY / height + 0.5f
        return when (quarterTurns) {
            1 -> v to 1 - u
            2 -> 1 - u to 1 - v
            3 -> 1 - v to u
            else -> u to v
        }
    }

    private val everyStage = buildList {
        for (start in listOf(full, CropStage(400f, 900f))) for (turns in 0..3) for (mirrorX in listOf(false, true)) for (mirrorY in listOf(false, true)) {
            for (tilt in listOf(-45f, -12f, 0f, 7f, 45f)) {
                var stage = start
                repeat(turns) { stage = stage.turned() }
                if (mirrorX) stage = stage.mirroredSideways()
                if (mirrorY) stage = stage.mirroredUpsideDown()
                stage = stage.tilted(tilt)
                add(stage)
                add(stage.dragged(CropHandle.LEFT_TOP, 150f, 90f))
                add(stage.dragged(CropHandle.RIGHT, -220f, 0f).dragged(CropHandle.INSIDE, 500f, 40f))
                add(stage.shaped(1f).dragged(CropHandle.RIGHT_BOTTOM, -90f, -90f, 1f).dragged(CropHandle.INSIDE, -70f, 60f))
            }
        }
    }

    @Test
    fun `the video shows exactly what is inside the frame`() {
        everyStage.forEach { stage ->
            val box = stage.box
            val uv = FramingMath.frame(stage.sourceWidth, stage.sourceHeight, stage.framing).uv
            for (u in listOf(0f, 0.3f, 1f)) for (v in listOf(0f, 0.8f, 1f)) {
                val (x, y) = stage.sourceAt(box.left + u * box.width, box.top + v * box.height)
                assertEquals("$stage", x, uv.x(u, v), 2e-3f)
                assertEquals("$stage", y, uv.y(u, v), 2e-3f)
            }
        }
    }

    @Test
    fun `a saved framing opens as it was left`() {
        everyStage.forEach { stage ->
            val again = CropStage.of(stage.sourceWidth, stage.sourceHeight, stage.framing)
            val a = stage.box
            assertEquals("$stage", a.left, again.box.left, 0.6f)
            assertEquals("$stage", a.bottom, again.box.bottom, 0.6f)
            assertEquals("$stage", stage.seenTilt, again.seenTilt, 0f)
        }
    }

    @Test
    fun `opening and closing without a change leaves a clip as it was`() {
        assertTrue(CropStage.of(1920f, 1080f, Framing()).framing.isDefault)
    }

    @Test
    fun `corners and edges move only their own sides`() {
        assertBox(-400f, -200f, 500f, 250f, full.dragged(CropHandle.LEFT_TOP, 100f, 50f).box)
        assertBox(-500f, -250f, 500f, 100f, full.dragged(CropHandle.BOTTOM, 77f, -150f).box)
        assertBox(-500f, -250f, 200f, 250f, full.dragged(CropHandle.RIGHT, -300f, 33f).box)
    }

    @Test
    fun `the frame stays inside however far the finger goes`() {
        for (start in everyStage) for (handle in CropHandle.entries) for (ratio in listOf(null, start.box.let { it.width / it.height })) {
            for ((dx, dy) in listOf(9000f to 9000f, -9000f to -9000f, 9000f to -5f, 3f to -9000f)) {
                val moved = start.dragged(handle, dx, dy, ratio, 40f)
                assertTrue("$start $handle $dx $dy", moved.holds(moved.box, 0.5f))
                assertTrue(moved.box.width > 0 && moved.box.height > 0)
            }
        }
    }

    @Test
    fun `the frame never gets smaller than allowed and does not turn over`() {
        assertBox(460f, 210f, 500f, 250f, full.dragged(CropHandle.LEFT_TOP, 5000f, 5000f, shortest = 40f).box)
        val locked = full.shaped(16f / 9).dragged(CropHandle.RIGHT_BOTTOM, -5000f, -5000f, 16f / 9, 40f).box
        assertEquals(40f, locked.height, 0.1f)
        assertEquals(16f / 9, locked.width / locked.height, 1e-3f)
    }

    @Test
    fun `dragging along an edge of the picture keeps sliding`() {
        val part = full.dragged(CropHandle.RIGHT_BOTTOM, -600f, -300f)
        assertBox(-450f, -250f, -50f, -50f, part.dragged(CropHandle.INSIDE, 50f, -400f).box)
        // The right edge follows the finger although the bottom has no room.
        assertBox(-500f, -250f, 0f, 250f, full.dragged(CropHandle.RIGHT, -600f, 0f).dragged(CropHandle.RIGHT_BOTTOM, 100f, 80f).box)
    }

    @Test
    fun `a locked shape keeps its sides in proportion`() {
        for (ratio in listOf(9f / 16, 1f, 16f / 9)) for (handle in CropHandle.entries) {
            val box = full.shaped(ratio).dragged(handle, -63f, 41f, ratio, 30f).box
            assertEquals("$handle", ratio, box.width / box.height, 1e-2f)
        }
    }

    @Test
    fun `a shape is as large as possible and stays where the user was looking`() {
        assertBox(-250f, -250f, 250f, 250f, full.shaped(1f).box)
        val right = full.dragged(CropHandle.LEFT, 700f, 0f).shaped(1f).box
        assertBox(0f, -250f, 500f, 250f, right)
        assertEquals(1f, full.tilted(20f).shaped(1f).box.let { it.width / it.height }, 1e-3f)
    }

    @Test
    fun `tilting back gives the frame its size again`() {
        val tilted = full.tilted(30f)
        assertTrue(tilted.box.width < 700f)
        assertBox(-500f, -250f, 500f, 250f, tilted.tilted(0f).box)
        assertTrue(tilted.tilted(0f).framing.isDefault)
        // Also after closing and opening again.
        assertBox(-500f, -250f, 500f, 250f, CropStage.of(1000f, 500f, tilted.framing).tilted(0f).box)
    }

    @Test
    fun `a quarter turn keeps the same content, and four are none`() {
        val part = full.dragged(CropHandle.RIGHT_BOTTOM, -600f, -300f)
        val turned = part.turned()
        // The top left of the picture is now at the top right.
        assertBox(50f, -500f, 250f, -100f, turned.box)
        assertEquals(CropArea(0.6f, 0f, 1f, 0.4f), turned.framing.crop)
        everyStage.forEach { assertEquals(it, it.turned().turned().turned().turned()) }
    }

    @Test
    fun `tilt and turns go clockwise for the user, also in a mirrored picture`() {
        for (stage in listOf(full, full.mirroredSideways(), full.mirroredUpsideDown(), full.turned())) {
            assertEquals(10f, stage.tilted(10f).seenTilt, 0f)
        }
        assertEquals(-10f, full.tilted(10f).mirroredSideways().seenTilt, 0f)
        assertEquals(45f, full.tilted(500f).seenTilt, 0f)
    }

    @Test
    fun `a map and its inverse meet`() {
        val uv = FramingMath.frame(1000f, 500f, Framing(CropArea(0.1f, 0.2f, 0.7f, 0.9f), 3, 12f, true)).uv
        val back = uv.inverse()
        assertEquals(0.3f, back.x(uv.x(0.3f, 0.8f), uv.y(0.3f, 0.8f)), 1e-4f)
        assertEquals(0.8f, back.y(uv.x(0.3f, 0.8f), uv.y(0.3f, 0.8f)), 1e-4f)
    }
}
