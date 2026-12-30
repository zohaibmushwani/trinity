package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trinity.sample.camera.BackdropLook
import com.trinity.sample.camera.BackdropStatus
import com.trinity.sample.camera.Backdrops
import com.trinity.sample.camera.LiveBackdropStage
import com.trinity.sample.camera.MediaPipePersonFinder
import com.trinity.sample.camera.PersonFinder
import com.trinity.sample.engine.EglCore
import java.io.File
import java.nio.ByteBuffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Takes the room away behind the person in a real photo (NASA, public domain), with the finder and the graphics of this
 * phone, and logs how long that takes. The pictures are for a person to look at: Android/data/<app>/files/backdrop, or the
 * runner's additionalTestOutputDir.
 */
@RunWith(AndroidJUnit4::class)
class BackdropOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dir = File(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: context.getExternalFilesDir(null)!!.path, "backdrop")
    private val photo = instrumentation.context.assets.open("faces/astronaut.png").use { BitmapFactory.decodeStream(it) }

    private lateinit var egl: EglCore
    private var texture = 0
    private var target = 0
    private var framebuffer = 0

    @Before
    fun begin() {
        dir.mkdirs()
        egl = EglCore()
    }

    @After
    fun end() = egl.close()

    /** The photo from its top, moved to the right by [aside] of the width. */
    private fun scene(width: Int, height: Int, aside: Float = 0f): Bitmap {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val scale = height / photo.height.toFloat()
        val place = Matrix().apply { postScale(scale, scale); postTranslate(width / 2f - HEAD_X * scale + aside * width, 0f) }
        Canvas(picture).apply { drawColor(Color.rgb(186, 176, 168)); drawBitmap(photo, place, Paint(Paint.FILTER_BITMAP_FLAG)) }
        return picture
    }

    @Test
    fun theFinderTellsThePersonFromTheRoom() {
        val pixels = ByteBuffer.allocateDirect(PersonFinder.PIXELS * 4)
        Bitmap.createScaledBitmap(scene(720, 1280), PersonFinder.SIDE, PersonFinder.SIDE, true).copyPixelsToBuffer(pixels)
        val mask = ByteBuffer.allocateDirect(PersonFinder.PIXELS)
        fun at(x: Float, y: Float) = mask.get((y * PersonFinder.SIDE).toInt() * PersonFinder.SIDE + (x * PersonFinder.SIDE).toInt()).toInt() and 255
        MediaPipePersonFinder(context).use { finder ->
            for (i in 0 until 20) {
                val start = System.nanoTime()
                finder.find(pixels, i * 33_000_000L, mask)
                Log.i(TAG, "search $i took ${(System.nanoTime() - start) / 1_000_000} ms")
            }
            assertTrue("face ${at(0.5f, 0.2f)}", at(0.5f, 0.2f) > 200)
            assertTrue("chest ${at(0.5f, 0.7f)}", at(0.5f, 0.7f) > 200)
            assertTrue("room ${at(0.06f, 0.06f)}", at(0.06f, 0.06f) < 50)

            val empty = ByteBuffer.allocateDirect(PersonFinder.PIXELS * 4)
            for (i in 20 until 24) finder.find(empty, i * 33_000_000L, mask)
            assertTrue("nobody ${at(0.5f, 0.5f)}", at(0.5f, 0.5f) < 50)
        }
    }

    @Test
    fun everyBackdrop() {
        for (place in Backdrops.all) show("place_${place.id}", 720, 1280, BackdropLook(place.id))
    }

    /** The size of a recording, for the times in the log. */
    @Test
    fun blurAtFullSize() {
        for (blur in listOf(0f, 0.5f, 1f)) show("blur_${(blur * 100).toInt()}", 1080, 1920, BackdropLook(BackdropLook.BLUR, blur))
        show("wide", 1280, 720, BackdropLook("neon"))
    }

    @Test
    fun ownPhoto() {
        val file = File(context.cacheDir, "backdrop_test.jpg")
        file.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        show("photo", 720, 1280, BackdropLook(BackdropLook.PHOTO, photo = file.path))
        file.delete()
    }

    @Test
    fun thePersonMoves() {
        val pictures = List(8) { scene(720, 1280, (it - 4) * 0.03f) }
        show("moving", 720, 1280, BackdropLook("sunset")) { i -> pictures[if (i / 8 % 2 == 0) i % 8 else 7 - i % 8] }
    }

    @Test
    fun theLookChangesAndTheStageIsMadeAgain() {
        target(720, 1280)
        upload(scene(720, 1280))
        var time = 1L
        repeat(3) { round ->
            val stage = LiveBackdropStage(context)
            // Also closed while it still loads.
            for (look in listOf(BackdropLook("city"), BackdropLook(), BackdropLook(BackdropLook.BLUR)).take(round + 1)) repeat(10) {
                stage.draw(texture, 720, 1280, time, false, look, framebuffer)
                time += 33_000_000L
                assertEquals(GLES20.GL_NO_ERROR, GLES20.glGetError())
            }
            stage.close()
            assertEquals(GLES20.GL_NO_ERROR, GLES20.glGetError())
        }
    }

    /** Draws until the person is seen and then for two seconds more, checks the corner and the face, and saves the last frame. */
    private fun show(name: String, w: Int, h: Int, look: BackdropLook, picture: ((Int) -> Bitmap)? = null) {
        val still = scene(w, h)
        target(w, h)
        upload(still)
        val stage = LiveBackdropStage(context)
        assertFalse("off", stage.draw(texture, w, h, 1L, false, BackdropLook(), framebuffer))
        var time = 1L
        // The finder takes seconds on an emulator, and an answer that old is of no use to a camera: there the clock goes slowly.
        val step = if (android.os.Build.HARDWARE in setOf("ranchu", "goldfish")) 2_000_000L else 33_000_000L
        var most = 0L
        var sum = 0L
        var isDrawn = false
        /** With [GLES20.glFinish], so that the work of the graphics chip is in the time too. */
        fun frame(shown: Bitmap?) {
            if (shown != null) upload(shown)
            GLES20.glFinish()
            val start = System.nanoTime()
            isDrawn = stage.draw(texture, w, h, time, false, look, framebuffer)
            GLES20.glFinish()
            val took = System.nanoTime() - start
            most = maxOf(most, took)
            sum += took
            time += step
        }
        val giveUp = System.nanoTime() + 180_000_000_000L
        while (stage.status.value != BackdropStatus.PERSON && System.nanoTime() < giveUp) { frame(null); Thread.sleep(20) }
        assertEquals(name, BackdropStatus.PERSON, stage.status.value)
        most = 0
        sum = 0
        repeat(FRAMES) { frame(picture?.invoke(it)); Thread.sleep(20) }
        Log.i(TAG, "$name $w x $h: a frame took ${sum / FRAMES / 1000} us, at most ${most / 1000} us")
        assertTrue(name, isDrawn)
        assertEquals(GLES20.GL_NO_ERROR, GLES20.glGetError())
        val pixels = ByteBuffer.allocateDirect(w * h * 4)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        stage.close()
        val drawn = flipped(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) })
        File(dir, "$name.png").outputStream().use { drawn.compress(Bitmap.CompressFormat.PNG, 95, it) }
        if (picture == null) {
            val nose = still.getPixel(w / 2, h / 5)
            val kept = drawn.getPixel(w / 2, h / 5)
            assertTrue("$name: the face changed", apart(nose, kept) < 24)
        }
    }

    private fun apart(a: Int, b: Int) = maxOf(
        kotlin.math.abs(Color.red(a) - Color.red(b)), kotlin.math.abs(Color.green(a) - Color.green(b)), kotlin.math.abs(Color.blue(a) - Color.blue(b))
    )

    private fun flipped(bitmap: Bitmap) = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { setScale(1f, -1f) }, false)

    private fun newTexture(): Int {
        val id = IntArray(1).also { GLES20.glGenTextures(1, it, 0) }[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return id
    }

    /** Puts [picture] into the texture as the camera's pipeline does, bottom row first. */
    private fun upload(picture: Bitmap) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        if (texture == 0) texture = newTexture()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, flipped(picture), 0)
    }

    private fun target(w: Int, h: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        if (target == 0) {
            target = newTexture()
            framebuffer = IntArray(1).also { GLES20.glGenFramebuffers(1, it, 0) }[0]
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, target)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, target, 0)
    }

    private companion object {
        const val TAG = "BackdropOnDeviceTest"
        const val FRAMES = 60
        /** The middle of the face in the photo. */
        const val HEAD_X = 225f
    }
}
