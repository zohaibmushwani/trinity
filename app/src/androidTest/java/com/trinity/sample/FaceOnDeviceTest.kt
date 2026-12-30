package com.trinity.sample

import android.Manifest
import android.content.pm.PackageManager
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
import com.trinity.sample.camera.FaceEffects
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FaceMap
import com.trinity.sample.camera.FaceStatus
import com.trinity.sample.camera.FoundFaces
import com.trinity.sample.camera.LiveFaceStage
import com.trinity.sample.camera.Makeup
import com.trinity.sample.camera.MediaPipeFinder
import com.trinity.sample.engine.EglCore
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.hypot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Finds the face in a real photo (NASA, public domain) with the finder that comes with the app, and draws on it as in the
 * live camera. The pictures are for a person to look at: Android/data/<app>/files/faces, or the runner's additionalTestOutputDir.
 */
@RunWith(AndroidJUnit4::class)
class FaceOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dir = File(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: context.getExternalFilesDir(null)!!.path, "faces")
    private val photo = instrumentation.context.assets.open("faces/astronaut.png").use { BitmapFactory.decodeStream(it) }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    private lateinit var egl: EglCore
    private var texture = 0
    private var framebuffer = 0

    @Before
    fun begin() {
        dir.mkdirs()
        egl = EglCore()
    }

    @After
    fun end() = egl.close()

    /** The head and shoulders fill the picture, as when one holds the phone. */
    private fun close(turn: Float = 0f) = scene(720, 1280, Matrix().apply { postScale(3.3f, 3.3f); postTranslate(-390f, 60f); postRotate(turn, 360f, 640f) })

    private fun scene(width: Int, height: Int, vararg places: Matrix): Bitmap {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture).apply { drawColor(Color.rgb(186, 176, 168)) }
        places.forEachIndexed { i, place ->
            if (i > 0) canvas.clipRect(width / 2, 0, width, height)
            canvas.drawBitmap(photo, place, paint)
        }
        return picture
    }

    @Test
    fun theFinderKnowsWhereTheEyesAre() {
        val small = Bitmap.createScaledBitmap(close(), 360, 640, true)
        val pixels = ByteBuffer.allocateDirect(360 * 640 * 4)
        small.copyPixelsToBuffer(pixels)
        val found = FoundFaces()
        MediaPipeFinder(context).use { finder ->
            for (i in 0 until 12) {
                found.timeNs = i * 33_000_000L
                val start = System.nanoTime()
                finder.find(pixels, 360, 640, found)
                Log.i(TAG, "search $i took ${(System.nanoTime() - start) / 1_000_000} ms")
            }
            assertEquals(1, found.count)
            // Where the same model puts them on a computer, in pixels of the photo.
            for ((point, x, y) in listOf(Triple(FaceMap.LEFT_IRIS, LEFT_EYE_X, LEFT_EYE_Y), Triple(FaceMap.RIGHT_IRIS, RIGHT_EYE_X, RIGHT_EYE_Y))) {
                val away = hypot(found.points[0][point * 3] * 720 - (x * 3.3f - 390f), found.points[0][point * 3 + 1] * 720 - (y * 3.3f + 60f))
                Log.i(TAG, "eye is $away pixels away")
                assertTrue("eye is $away of 720 pixels away", away < 14f)
            }

            // Nobody there.
            val empty = ByteBuffer.allocateDirect(360 * 640 * 4)
            for (i in 12 until 16) { found.timeNs = i * 33_000_000L; finder.find(empty, 360, 640, found) }
            assertEquals(0, found.count)
        }
    }

    @Test
    fun everyEffect() {
        val picture = close()
        for (effect in FaceEffects.all) show("effect_${effect.id}", picture, FaceLook(effect.id))
    }

    @Test
    fun tiltedAndSmooth() {
        show("tilted_cat", close(30f), FaceLook("cat", 0.6f))
        show("tilted_crown", close(-35f), FaceLook("crown", 0.6f))
        val near = scene(1080, 1920, Matrix().apply { postScale(9.6f, 9.6f); postTranslate(-1620f, -600f) })
        write("smooth_before", near)
        show("smooth_half", near, FaceLook(null, 0.5f))
        show("smooth_full", near, FaceLook(null, 1f))
    }

    @Test
    fun everyMakeup() {
        val picture = scene(1080, 1920, Matrix().apply { postScale(9.6f, 9.6f); postTranslate(-1620f, -600f) })
        for (makeup in Makeup.all) show("makeup_${makeup.id}", picture, FaceLook(makeupId = makeup.id, makeupStrength = 1f))
        show("makeup_rose_usual", picture, FaceLook(makeupId = "rose"))
        show("makeup_with_everything", close(20f), FaceLook("flowers", 0.5f, 0.5f, "peach", 1f))
        val before = lipsRednessOf(picture)
        val after = lipsRednessOf(BitmapFactory.decodeFile(File(dir, "makeup_red.png").path))
        assertTrue("red lips: $before became $after", after > before * 1.5f)
    }

    /** How much more red than green there is in the middle of the lower lip of the near picture. */
    private fun lipsRednessOf(picture: Bitmap): Float {
        var red = 0f
        var green = 0f
        for (y in -4..4) for (x in -10..10) {
            val color = picture.getPixel((LIP_X * 9.6f - 1620f).toInt() + x, (LIP_Y * 9.6f - 600f).toInt() + y)
            red += Color.red(color)
            green += Color.green(color)
        }
        return red / green
    }

    @Test
    fun brighten() {
        val near = scene(1080, 1920, Matrix().apply { postScale(9.6f, 9.6f); postTranslate(-1620f, -600f) })
        show("bright_half", near, FaceLook(bright = 0.5f))
        show("bright_full", near, FaceLook(bright = 1f))
        show("bright_and_smooth", near, FaceLook(smooth = 0.6f, bright = 0.6f))
    }

    @Test
    fun twoFaces() {
        val picture = scene(
            1280, 720, Matrix().apply { postScale(1.6f, 1.6f); postTranslate(-20f, 30f) }, Matrix().apply { postScale(-1.3f, 1.3f); postTranslate(1260f, 120f) }
        )
        show("two_sunglasses", picture, FaceLook("sunglasses", 0.5f))
        show("two_bunny", picture, FaceLook("bunny"))
        show("two_makeup", picture, FaceLook("crown", makeupId = "red", makeupStrength = 1f))
    }

    @Test
    fun theLookChangesAndTheStageIsMadeAgain() {
        upload(close())
        repeat(3) {
            val stage = LiveFaceStage(context)
            var time = 1L
            // Also closed while it still loads.
            for (look in listOf(FaceLook("hearts"), FaceLook(), FaceLook("halo", 1f, 0.5f, "berry")).take(it + 1)) repeat(10) {
                stage.draw(texture, 720, 1280, time, look, framebuffer)
                time += 33_000_000L
                assertEquals(GLES20.GL_NO_ERROR, GLES20.glGetError())
            }
            stage.close()
            assertEquals(GLES20.GL_NO_ERROR, GLES20.glGetError())
        }
    }

    @Test
    fun theAppCannotReachTheInternet() {
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.INTERNET))
    }

    /** Draws [picture] with [look] until the face is seen and then for a second and a half more, and saves the last frame. */
    private fun show(name: String, picture: Bitmap, look: FaceLook) {
        val w = picture.width
        val h = picture.height
        upload(picture)
        val stage = LiveFaceStage(context)
        assertFalse("off", stage.draw(texture, w, h, 1L, FaceLook(), framebuffer))
        var time = 1L
        // The finder takes seconds on an emulator, and an answer that old is of no use to a camera: there the clock goes slowly.
        val step = if (android.os.Build.HARDWARE in setOf("ranchu", "goldfish")) 2_000_000L else 33_000_000L
        var isDrawn = false
        var most = 0L
        var sum = 0L
        fun frame() {
            val start = System.nanoTime()
            isDrawn = stage.draw(texture, w, h, time, look, framebuffer)
            val took = System.nanoTime() - start
            most = maxOf(most, took)
            sum += took
            time += step
            GLES20.glFinish()
        }
        val giveUp = System.nanoTime() + 180_000_000_000L
        while (!isDrawn && System.nanoTime() < giveUp) { frame(); Thread.sleep(20) }
        assertTrue("$name: no face was drawn on; ${stage.status.value}", isDrawn)
        most = 0
        sum = 0
        repeat(45) { frame(); Thread.sleep(33) }
        Log.i(TAG, "$name: draw() took ${sum / 45 / 1000} us, at most ${most / 1000} us")
        assertTrue(name, isDrawn)
        assertEquals(FaceStatus.FACE, stage.status.value)
        assertEquals(GLES20.GL_NO_ERROR, GLES20.glGetError())
        val pixels = ByteBuffer.allocateDirect(w * h * 4)
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        stage.close()
        write(name, flipped(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) }))
    }

    private fun flipped(bitmap: Bitmap) = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { setScale(1f, -1f) }, false)

    private fun write(name: String, bitmap: Bitmap) {
        val file = File(dir, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        Log.i(TAG, "saved ${file.path}")
    }

    /** Puts [picture] into a texture as the camera's pipeline does, bottom row first, and makes a target of the same size. */
    private fun upload(picture: Bitmap) {
        val ids = IntArray(2)
        if (texture != 0) GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
        if (framebuffer != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
        GLES20.glGenTextures(2, ids, 0)
        texture = ids[0]
        for (id in ids) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, flipped(picture), 0)
        }
        val made = IntArray(1)
        GLES20.glGenFramebuffers(1, made, 0)
        framebuffer = made[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, ids[1], 0)
    }

    private companion object {
        const val TAG = "FaceOnDeviceTest"
        const val LEFT_EYE_X = 203.83f
        const val LEFT_EYE_Y = 101.46f
        const val RIGHT_EYE_X = 246.94f
        const val RIGHT_EYE_Y = 103.90f
        const val LIP_X = 231f
        const val LIP_Y = 152f
    }
}
