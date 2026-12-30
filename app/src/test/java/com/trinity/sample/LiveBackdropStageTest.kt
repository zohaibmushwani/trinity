package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.opengl.GLES20
import com.trinity.sample.camera.BackdropLook
import com.trinity.sample.camera.BackdropStatus
import com.trinity.sample.camera.LiveBackdropStage
import com.trinity.sample.camera.PersonFinder
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Runs the real stage with its shaders on this computer. The room is green and blue, the person is red, and the finder is a
 * stand-in that takes everything red for a person and needs its time for it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [HostGles20::class, HostGles30::class, HostGlUtils::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveBackdropStageTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var texture = 0
    private var target = 0
    private var framebuffer = 0
    private var time = 1L
    @Volatile private var searches = 0
    @Volatile private var searchMs = 0L
    private var stage = LiveBackdropStage { finder }

    @Before
    fun begin() = assumeTrue("needs g++ and Mesa", HostGl.begin())

    @After
    fun end() = stage.close()

    private val finder = object : PersonFinder {
        override fun find(picture: ByteBuffer, timeNs: Long, mask: ByteBuffer) {
            Thread.sleep(searchMs)
            for (i in 0 until PersonFinder.PIXELS) {
                val red = picture.get(i * 4).toInt() and 0xFF
                val green = picture.get(i * 4 + 1).toInt() and 0xFF
                mask.put(i, ((red - green) * 2).coerceIn(0, 255).toByte())
            }
            searches++
        }

        override fun close() = Unit
    }

    /** A room with someone whose head is at [x], in widths. Null for an empty room. */
    private fun scene(x: Float?, w: Int = 360, h: Int = 640): Bitmap {
        val picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture).apply { drawColor(ROOM) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 8) canvas.drawRect(w * i / 8f, 0f, w * (i + 0.5f) / 8f, h.toFloat(), paint.apply { color = Color.rgb(20, 130, 60) })
        paint.color = PERSON
        if (x != null) {
            canvas.drawCircle(x * w, h * 0.35f, w * 0.17f, paint)
            canvas.drawRoundRect(RectF(x * w - w * 0.3f, h * 0.55f, x * w + w * 0.3f, h * 1.2f), 60f, 60f, paint)
        }
        return picture
    }

    private fun frame(picture: Bitmap, look: BackdropLook, isMirrored: Boolean = false): Boolean {
        upload(picture)
        time += 33_000_000L
        val isDrawn = stage.draw(texture, picture.width, picture.height, time, isMirrored, look, framebuffer)
        assertEquals(0, HostGl.error())
        assertEquals(0, HostGl.GetIntegerv(GLES20.GL_CURRENT_PROGRAM))
        assertEquals(0, HostGl.GetIntegerv(GLES20.GL_TEXTURE_BINDING_2D))
        assertEquals(GLES20.GL_TEXTURE0, HostGl.GetIntegerv(GLES20.GL_ACTIVE_TEXTURE))
        assertEquals(framebuffer, HostGl.GetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING))
        return isDrawn
    }

    /** Goes on with [picture] until the finder has seen it and nothing changes any more. */
    private fun settle(picture: Bitmap, look: BackdropLook, isMirrored: Boolean = false): Bitmap {
        val giveUp = System.nanoTime() + 20_000_000_000L
        while (!frame(picture, look, isMirrored) && System.nanoTime() < giveUp) Thread.sleep(5)
        repeat(14) { frame(picture, look, isMirrored); Thread.sleep(8) }
        return shown(picture.width, picture.height)
    }

    private fun shown(w: Int, h: Int): Bitmap {
        val pixels = ByteBuffer.allocateDirect(w * h * 4)
        HostGl.ReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        return flipped(rgbaBitmap(w, h, pixels))
    }

    private fun flipped(bitmap: Bitmap) = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { setScale(1f, -1f) }, false)

    private fun upload(picture: Bitmap) {
        if (target != 0) HostGl.DeleteTextures(2, intArrayOf(texture, target))
        val ids = IntArray(2)
        HostGl.GenTextures(2, ids)
        texture = ids[0]
        target = ids[1]
        for (id in ids) {
            HostGl.BindTexture(GLES20.GL_TEXTURE_2D, id)
            HostGl.TexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, picture.width, picture.height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, if (id == texture) flipped(picture).rgba() else null)
            HostGl.TexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            HostGl.TexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            HostGl.TexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }
        if (framebuffer == 0) framebuffer = IntArray(1).also { HostGl.GenFramebuffers(1, it) }[0]
        HostGl.BindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        HostGl.FramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, target, 0)
    }

    private fun difference(a: Int, b: Int) = (0..2).maxOf { abs((a shr it * 8 and 0xFF) - (b shr it * 8 and 0xFF)) }

    private fun Bitmap.at(x: Float, y: Float) = getPixel((x * width).toInt(), (y * height).toInt())

    private fun assertNear(what: String, wanted: Int, got: Int, most: Int = 14) =
        assertTrue("$what is ${Integer.toHexString(got)} and not ${Integer.toHexString(wanted)}", difference(wanted, got) <= most)

    /** The red that is too much or too little against a white backdrop, in percent of the picture. */
    private fun wrong(picture: Bitmap, x: Float): Float {
        val truth = scene(x)
        var count = 0
        for (py in 0 until 640 step 2) for (px in 0 until 360 step 2) {
            val isPerson = difference(truth.getPixel(px, py), PERSON) < 30
            val isSeen = difference(picture.getPixel(px, py), PERSON) < 90
            if (isPerson != isSeen) count++
        }
        return count * 100f / (320 * 180)
    }

    @Test
    fun thePersonStandsInAnotherRoom() {
        for (id in listOf("white", "ocean", "sunset")) {
            val shown = settle(scene(0.5f), BackdropLook(id))
            shown.write("backdrop_drawn_$id")
            assertEquals(BackdropStatus.PERSON, stage.status.value)
            assertNear("the face", PERSON, shown.at(0.5f, 0.35f), 3)
            assertNear("the body", PERSON, shown.at(0.5f, 0.8f), 3)
        }
        val white = settle(scene(0.5f), BackdropLook("white"))
        assertNear("the corner", Color.WHITE, white.at(0.03f, 0.03f))
        assertNear("beside the head", Color.rgb(246, 246, 248), white.at(0.25f, 0.35f))
        // No green is left at the edge, on no row.
        for (y in 0 until 640 step 5) for (x in 0 until 360) {
            val p = white.getPixel(x, y)
            assertTrue("green at $x $y: ${Integer.toHexString(p)}", Color.green(p) - Color.red(p) < 25)
        }
        assertTrue("edge ${wrong(white, 0.5f)}", wrong(white, 0.5f) < 0.7f)
    }

    @Test
    fun theEdgeFollowsWhoMovesAlthoughTheFinderIsLate() {
        searchMs = 25
        settle(scene(0.3f), BackdropLook("white"))
        var worst = 0f
        var sum = 0f
        for (i in 1..24) {
            // Half the width in a second, and the finder needs more than one picture for each search.
            val x = 0.3f + 0.0165f * i
            frame(scene(x), BackdropLook("white"))
            val now = wrong(shown(360, 640), x)
            worst = maxOf(worst, now)
            sum += now
            if (i == 20) shown(360, 640).write("backdrop_drawn_moving")
        }
        assertTrue("on average ${sum / 24}, at worst $worst percent", sum / 24 < 1.2f && worst < 2.5f)
    }

    @Test
    fun theBlurKeepsThePersonsColourOutOfTheRoom() {
        // A plain room, so that every red next to the person would come from them.
        val plain = scene(0.5f).also { p -> for (y in 0 until 640) for (x in 0 until 360) if (difference(p.getPixel(x, y), PERSON) > 60) p.setPixel(x, y, ROOM) }
        val shown = settle(plain, BackdropLook(BackdropLook.BLUR, 1f))
        shown.write("backdrop_drawn_blur")
        for (x in listOf(0.05f, 0.2f, 0.29f, 0.71f, 0.9f)) assertNear("the room at $x", ROOM, shown.at(x, 0.35f), 12)
        assertNear("the face", PERSON, shown.at(0.5f, 0.35f), 3)
    }

    @Test
    fun moreBlurIsSofter() {
        fun contrast(picture: Bitmap): Int = (0 until 100).map { Color.green(picture.getPixel(it, 40)) }.let { it.max() - it.min() }
        val plain = contrast(scene(0.5f))
        val little = contrast(settle(scene(0.5f), BackdropLook(BackdropLook.BLUR, 0f)))
        val some = contrast(settle(scene(0.5f), BackdropLook(BackdropLook.BLUR, 0.5f)))
        val most = contrast(settle(scene(0.5f), BackdropLook(BackdropLook.BLUR, 1f)))
        assertTrue("$plain $little $some $most", plain >= little && little > some && some >= most && most < plain * 0.7f)
    }

    @Test
    fun anEmptyRoomStaysHidden() {
        val shown = settle(scene(null), BackdropLook("peach"))
        repeat(30) { frame(scene(null), BackdropLook("peach")) }
        assertEquals(BackdropStatus.NOBODY, stage.status.value)
        for (y in 0 until 640 step 9) for (x in 0 until 360 step 9) assertTrue(Color.red(shown.getPixel(x, y)) > 200)
        // And whoever comes back is there again.
        val back = settle(scene(0.5f), BackdropLook("peach"))
        assertNear("the face", PERSON, back.at(0.5f, 0.35f), 3)
        assertEquals(BackdropStatus.PERSON, stage.status.value)
    }

    @Test
    fun theRoomDoesNotFlashUpWhenTheCameraIsTurnedRound() {
        settle(scene(0.5f), BackdropLook("white"))
        searchMs = 60
        for (i in 0 until 8) {
            assertTrue(frame(scene(0.4f), BackdropLook("white"), isMirrored = true))
            val shown = shown(360, 640)
            for (x in listOf(0.02f, 0.9f)) assertNear("picture $i at $x", Color.WHITE, shown.at(x, 0.1f))
        }
        // After a pause and with another size too.
        time += 5_000_000_000L
        assertTrue(frame(scene(null, 640, 360), BackdropLook("white")))
        assertNear("wide", Color.WHITE, shown(640, 360).at(0.5f, 0.1f))
    }

    @Test
    fun aPhotoCanBeReadInTheMirror() {
        val file = File(folder.root, "photo.png")
        Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            for (y in 0 until 200) for (x in 0 until 200) setPixel(x, y, if (x < 100) Color.WHITE else Color.BLUE)
        }.let { picture -> file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val look = BackdropLook(BackdropLook.PHOTO, photo = file.path)
        val plain = settle(scene(0.5f), look)
        assertNear("left", Color.WHITE, plain.at(0.05f, 0.1f))
        assertNear("right", Color.BLUE, plain.at(0.95f, 0.1f))
        // The front camera is shown mirrored afterwards, so here it is the wrong way round.
        val mirrored = settle(scene(0.5f), look, isMirrored = true)
        assertNear("left", Color.BLUE, mirrored.at(0.05f, 0.1f))
        // It was deleted in the meantime.
        file.delete()
        val gone = settle(scene(0.5f), BackdropLook(BackdropLook.PHOTO, photo = file.path + "x"))
        assertEquals(BackdropStatus.PHOTO_GONE, stage.status.value)
        assertNear("the face", PERSON, gone.at(0.5f, 0.35f), 3)
        // Not the room as it is.
        assertTrue(abs(Color.green(gone.getPixel(11, 40)) - Color.green(gone.getPixel(33, 40))) < 55)
    }

    @Test
    fun aFinderThatDoesNotLoadIsNoFault() {
        stage = LiveBackdropStage { throw UnsatisfiedLinkError("no library") }
        for (i in 0 until 20) {
            assertFalse(frame(scene(0.5f), BackdropLook("white")))
            Thread.sleep(5)
        }
        assertEquals(BackdropStatus.NOT_ON_THIS_PHONE, stage.status.value)
        // It is not tried again and again, and the word stays true.
        stage.rest()
        assertFalse(frame(scene(0.5f), BackdropLook("white")))
        assertEquals(BackdropStatus.NOT_ON_THIS_PHONE, stage.status.value)
    }

    @Test
    fun aFinderThatFailsLaterIsNoFault() {
        stage = LiveBackdropStage {
            object : PersonFinder {
                override fun find(picture: ByteBuffer, timeNs: Long, mask: ByteBuffer) = if (++searches > 5) throw IllegalStateException("lost") else finder.find(picture, timeNs, mask)
                override fun close() = Unit
            }
        }
        val giveUp = System.nanoTime() + 10_000_000_000L
        while (stage.status.value != BackdropStatus.NOT_ON_THIS_PHONE && System.nanoTime() < giveUp) {
            frame(scene(0.5f), BackdropLook("white"))
            Thread.sleep(3)
        }
        assertEquals(BackdropStatus.NOT_ON_THIS_PHONE, stage.status.value)
        assertFalse(frame(scene(0.5f), BackdropLook("white")))
    }

    @Test
    fun nothingChosenIsNoWork() {
        assertFalse(frame(scene(0.5f), BackdropLook()))
        assertEquals(BackdropStatus.OFF, stage.status.value)
        settle(scene(0.5f), BackdropLook("white"))
        stage.rest()
        assertEquals(BackdropStatus.OFF, stage.status.value)
        val before = searches
        repeat(10) { assertFalse(frame(scene(0.5f), BackdropLook())); Thread.sleep(3) }
        assertTrue(searches <= before + 1)
        assertNear("on again", Color.WHITE, settle(scene(0.5f), BackdropLook("white")).at(0.03f, 0.03f))
    }

    @Test
    fun changingEverythingWhileItRuns() {
        val looks = listOf(BackdropLook("white"), BackdropLook("blur", 0.3f), BackdropLook("neon"), BackdropLook("from a later version"), BackdropLook(), BackdropLook("photo", photo = "/gone.jpg"), BackdropLook("photo"))
        for (i in 0 until 84) {
            val look = looks[i / 3 % looks.size]
            if (!look.isOn) stage.rest()
            val isWide = i / 10 % 2 == 1
            frame(scene(0.3f + 0.4f * (i % 9) / 9, if (isWide) 640 else 360, if (isWide) 360 else 640), look, i / 13 % 2 == 1)
            Thread.sleep(2)
        }
    }

    private companion object {
        val ROOM = Color.rgb(30, 60, 170)
        val PERSON = Color.rgb(215, 50, 45)
    }
}
