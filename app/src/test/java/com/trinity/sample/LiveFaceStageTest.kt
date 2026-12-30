package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.opengl.GLES20
import com.trinity.sample.camera.FaceEffects
import com.trinity.sample.camera.FaceFinder
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FaceMap
import com.trinity.sample.camera.FacePicture
import com.trinity.sample.camera.FacePose
import com.trinity.sample.camera.FaceStatus
import com.trinity.sample.camera.FoundFaces
import com.trinity.sample.camera.LiveFaceStage
import com.trinity.sample.camera.Makeup
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Runs the real stage with its shaders on this computer, on a photo and on drawn faces. Only the finder is a stand-in:
 * it gives the points that MediaPipe found in the same photo. The pictures are looked at by a person.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [HostGles20::class, HostGles30::class, HostGlUtils::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveFaceStageTest {
    private class Scene(val picture: Bitmap, val faces: List<FloatArray>)

    private val photo by lazy { BitmapFactory.decodeFile("src/androidTest/assets/faces/astronaut.png") }
    /** In pixels of the photo. */
    private val photoPoints by lazy {
        javaClass.getResource("/faces/astronaut.txt")!!.readText().trim().split(Regex("\\s+")).map { it.toFloat() }.toFloatArray()
    }

    private var texture = 0
    private var target = 0
    private var framebuffer = 0

    @Before
    fun begin() = assumeTrue("needs g++ and Mesa", HostGl.begin())

    @Test
    fun everyEffectOnAPhoto() {
        val scene = photoScene(720, 1280, { close() })
        sheet("faces_photo", FaceEffects.all.map { effect -> show(scene, FaceLook(effect.id)).first!! })
    }

    @Test
    fun tilted() {
        val scene = photoScene(720, 1280, { close(); postRotate(32f, 360f, 640f) })
        val other = photoScene(720, 1280, { close(); postRotate(-38f, 360f, 640f) })
        sheet("faces_photo_tilted", FaceEffects.all.mapIndexed { i, effect -> show(if (i % 2 == 0) scene else other, FaceLook(effect.id)).first!! })
    }

    @Test
    fun twoFacesAndOneAtTheEdge() {
        val two = photoScene(1280, 720, { postScale(1.5f, 1.5f); postTranslate(-20f, 30f) }, { postScale(-1.1f, 1.1f); postTranslate(1220f, 160f) })
        val edge = photoScene(720, 1280, { close(); postTranslate(-330f, -260f) })
        for (id in listOf("cat", "crown", "sunglasses", "hearts")) show(two, FaceLook(id, 0.5f)).first!!.write("faces_two_$id")
        sheet("faces_edge", listOf("cat", "bunny", "sunglasses", "crown", "hearts").map { show(edge, FaceLook(it, 1f)).first!! })
    }

    @Test
    fun sideways() {
        val scenes = listOf(-0.75f, -0.4f, 0.4f, 0.75f).map { drawnScene(FacePose().apply { x = 0.5f; y = 0.9f; size = 0.5f; yaw = it; pitch = it / 3; roll = it / 4 }) }
        sheet("faces_sideways", listOf("sunglasses", "crown", "flowers", "cat", "blush").flatMap { id -> scenes.map { show(it, FaceLook(id)).first!! } }, columns = 8)
    }

    @Test
    fun smoothSkin() {
        val scene = photoScene(720, 1280, { postScale(6.4f, 6.4f); postTranslate(-1080f, -400f) })
        val pictures = listOf(0f, 0.5f, 1f).map { if (it == 0f) scene.picture else show(scene, FaceLook(null, it)).first!! }
        sheet("faces_smooth", pictures, scale = 1f, columns = 3)
        val before = pictures[0]
        val after = pictures[2]
        // Eyes, mouth, hair and background stay as they are; the cheeks change.
        fun change(x: Float, y: Float): Float {
            var sum = 0
            for (dy in -6..6) for (dx in -6..6) {
                val px = (x * 720).toInt() + dx; val py = (y * 720).toInt() + dy
                sum += abs(Color.green(before.getPixel(px, py)) - Color.green(after.getPixel(px, py)))
            }
            return sum / 169f
        }
        val points = scene.faces[0]
        for (i in listOf(FaceMap.LEFT_IRIS, FaceMap.RIGHT_IRIS, FaceMap.UPPER_LIP)) assertTrue("point $i", change(points[i * 3], points[i * 3 + 1]) < 1f)
        assertTrue(change(0.05f, 0.1f) < 1f)
        assertTrue(change(points[FaceMap.LEFT_CHEEK * 3], points[FaceMap.LEFT_CHEEK * 3 + 1]) > 0.4f)
    }

    @Test
    fun brightSkin() {
        for ((name, photo) in listOf("light" to photo, "dark" to darkPhoto)) {
            val scene = photoScene(720, 1280, { near() }, of = photo)
            sheet("faces_bright_$name", listOf(scene.picture, show(scene, FaceLook(bright = 0.5f)).first!!, show(scene, FaceLook(bright = 1f)).first!!, show(scene, FaceLook(smooth = 0.6f, bright = 0.6f)).first!!), columns = 4)
        }
    }

    @Test
    fun makeup() {
        for ((name, photo) in listOf("light" to photo, "dark" to darkPhoto)) {
            val scene = photoScene(720, 1280, { near() }, of = photo)
            sheet("faces_makeup_$name", (listOf(scene.picture) + Makeup.all.map { show(scene, FaceLook(makeupId = it.id, makeupStrength = 1f)).first!! } +
                show(scene, FaceLook(makeupId = "rose")).first!!), columns = 4)
        }
        val turned = photoScene(720, 1280, { near(); postRotate(24f, 360f, 500f) })
        val two = photoScene(1280, 720, { postScale(1.5f, 1.5f); postTranslate(-20f, 30f) }, { postScale(-1.1f, 1.1f); postTranslate(1220f, 160f) })
        show(turned, FaceLook("flowers", 0.4f, 0.4f, "peach", 1f)).first!!.write("faces_makeup_all")
        show(two, FaceLook("crown", makeupId = "red", makeupStrength = 1f)).first!!.write("faces_makeup_two")
        sheet("faces_makeup_sideways", listOf(-0.6f, -0.3f, 0.3f, 0.6f).map {
            show(drawnScene(FacePose().apply { x = 0.5f; y = 0.8f; size = 0.8f; yaw = it }), FaceLook(makeupId = "red", makeupStrength = 1f)).first!!
        }, columns = 4)
    }

    @Test
    fun makeupLeavesTeethEyesAndHairAlone() {
        val scene = photoScene(720, 1280, { near() })
        val before = scene.picture
        val after = show(scene, FaceLook(makeupId = "red", makeupStrength = 1f)).first!!
        val points = scene.faces[0]
        fun change(x: Float, y: Float) = (0..2).maxOf { c ->
            var sum = 0
            for (dy in -3..3) for (dx in -3..3) {
                val a = before.getPixel((x * 720).toInt() + dx, (y * 720).toInt() + dy); val b = after.getPixel((x * 720).toInt() + dx, (y * 720).toInt() + dy)
                sum += abs((a shr c * 8 and 0xFF) - (b shr c * 8 and 0xFF))
            }
            sum / 49f
        }
        fun x(i: Int) = points[i * 3]
        fun y(i: Int) = points[i * 3 + 1]
        assertTrue("teeth", change(x(FaceMap.UPPER_LIP), (y(FaceMap.UPPER_LIP) + y(FaceMap.LOWER_LIP)) / 2) < 1.5f)
        for (i in listOf(FaceMap.LEFT_IRIS, FaceMap.RIGHT_IRIS)) assertTrue("iris", change(x(i), y(i)) < 1.5f)
        assertTrue("hair", change(0.5f, 0.1f) < 1.5f)
        val lip = FaceMap.outerLips.first + 15; val inner = FaceMap.innerLips.first + 15
        assertTrue("lip", change((x(lip) + x(inner)) / 2, (y(lip) + y(inner)) / 2) > 25f)
    }

    @Test
    fun withoutAFaceNothingIsDrawn() {
        val scene = Scene(photoScene(720, 1280, { close() }).picture, emptyList())
        val (picture, status) = show(scene, FaceLook("cat", 1f))
        assertEquals(null, picture)
        assertEquals(FaceStatus.NO_FACE, status)
    }

    @Test
    fun aFinderThatDoesNotLoadIsNoFault() {
        upload(photoScene(720, 1280, { close() }).picture)
        val stage = LiveFaceStage { throw UnsatisfiedLinkError("no library") }
        for (frame in 0 until 20) {
            assertFalse(stage.draw(texture, 720, 1280, 1 + frame * 33_000_000L, FaceLook("cat"), framebuffer))
            Thread.sleep(5)
        }
        assertEquals(FaceStatus.NOT_ON_THIS_PHONE, stage.status.value)
        stage.draw(texture, 720, 1280, 700_000_000L, FaceLook(), framebuffer)
        assertEquals(FaceStatus.OFF, stage.status.value)
        stage.close()
        assertEquals(0, HostGl.error())
    }

    @Test
    fun changingTheSizeAndTheLookWhileItRuns() {
        val tall = photoScene(720, 1280, { close() })
        val wide = photoScene(1280, 720, { postScale(1.6f, 1.6f) })
        var now = tall
        val stage = LiveFaceStage { finder { now } }
        var time = 1L
        val looks = listOf(FaceLook("cat"), FaceLook(), FaceLook("crown", 1f), FaceLook(null, 0.3f), FaceLook("nobody"), FaceLook("halo", makeupId = "berry"), FaceLook(bright = 1f), FaceLook(makeupId = "nobody"))
        for (round in 0 until 60) {
            now = if (round / 7 % 2 == 0) tall else wide
            if (round % 7 == 0) upload(now.picture)
            time += 33_000_000L
            stage.draw(texture, now.picture.width, now.picture.height, time, looks[round / 5 % looks.size], framebuffer)
            assertEquals("round $round", 0, HostGl.error())
            assertNeighbourly()
            Thread.sleep(3)
        }
        stage.close()
        assertEquals(0, HostGl.error())
    }

    private fun assertNeighbourly() {
        assertEquals(0, HostGl.GetIntegerv(GLES20.GL_BLEND))
        assertEquals(0, HostGl.GetIntegerv(GLES20.GL_CURRENT_PROGRAM))
        assertEquals(0, HostGl.GetIntegerv(GLES20.GL_ARRAY_BUFFER_BINDING))
        assertEquals(0, HostGl.GetIntegerv(GLES20.GL_TEXTURE_BINDING_2D))
        assertEquals(GLES20.GL_TEXTURE0, HostGl.GetIntegerv(GLES20.GL_ACTIVE_TEXTURE))
        assertEquals(framebuffer, HostGl.GetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING))
    }

    /** What the stage makes of [scene] after one and a half seconds, or null when it draws nothing. */
    private fun show(scene: Scene, look: FaceLook): Pair<Bitmap?, FaceStatus> {
        val w = scene.picture.width
        val h = scene.picture.height
        upload(scene.picture)
        val stage = LiveFaceStage { finder { scene } }
        var isDrawn = false
        var time = 1L
        fun frame() {
            isDrawn = stage.draw(texture, w, h, time, look, framebuffer)
            time += 33_000_000L
        }
        // The finder and the drawings of an effect get ready on other threads.
        val giveUp = System.nanoTime() + 20_000_000_000L
        do { frame(); Thread.sleep(10) } while (!isDrawn && scene.faces.isNotEmpty() && System.nanoTime() < giveUp)
        // After a pause the stage starts again, so every picture shows the same moment.
        time += 2_000_000_000L
        repeat(45) { frame(); Thread.sleep(2) }
        assertEquals(0, HostGl.error())
        val status = stage.status.value
        val pixels = ByteBuffer.allocateDirect(w * h * 4)
        HostGl.ReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        stage.close()
        if (!isDrawn) return null to status
        val upsideDown = rgbaBitmap(w, h, pixels)
        return flipped(upsideDown) to status
    }

    private fun finder(scene: () -> Scene) = object : FaceFinder {
        override fun find(picture: ByteBuffer, width: Int, height: Int, found: FoundFaces) {
            assertEquals(width * height * 4, picture.capacity())
            val faces = scene().faces
            found.count = faces.size
            faces.forEachIndexed { i, points -> points.copyInto(found.points[i]) }
        }

        override fun close() = Unit
    }

    private fun flipped(bitmap: Bitmap) =
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { setScale(1f, -1f) }, false)

    private fun upload(picture: Bitmap) {
        val pixels = flipped(picture).rgba()
        val ids = IntArray(2)
        HostGl.GenTextures(2, ids)
        texture = ids[0]
        target = ids[1]
        for (id in ids) {
            HostGl.BindTexture(GLES20.GL_TEXTURE_2D, id)
            HostGl.TexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, picture.width, picture.height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, if (id == texture) pixels else null)
            HostGl.TexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            HostGl.TexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            HostGl.TexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }
        HostGl.GenFramebuffers(1, ids)
        framebuffer = ids[0]
        HostGl.BindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        HostGl.FramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, target, 0)
    }

    /** The head and shoulders fill the picture, as when one holds the phone. */
    private fun Matrix.close() { postScale(3.3f, 3.3f); postTranslate(-390f, 60f) }

    private fun Matrix.near() { postScale(6.4f, 6.4f); postTranslate(-1080f, -300f) }

    /** The same photo as if skin and hair were dark. It stands in for photos of other people. */
    private val darkPhoto by lazy {
        Bitmap.createBitmap(photo.width, photo.height, Bitmap.Config.ARGB_8888).also {
            for (y in 0 until it.height) for (x in 0 until it.width) {
                val p = photo.getPixel(x, y)
                fun c(v: Int, power: Double, by: Double) = (255 * by * Math.pow(v / 255.0, power)).toInt()
                it.setPixel(x, y, Color.rgb(c(Color.red(p), 1.5, 0.68), c(Color.green(p), 1.55, 0.56), c(Color.blue(p), 1.45, 0.5)))
            }
        }
    }

    private fun photoScene(width: Int, height: Int, vararg places: Matrix.() -> Unit, of: Bitmap = photo): Scene {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture).apply { drawColor(Color.rgb(186, 176, 168)) }
        val faces = places.mapIndexed { i, place ->
            val matrix = Matrix().apply(place)
            if (i > 0) canvas.clipRect(width / 2, 0, width, height)
            canvas.drawBitmap(of, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
            val scale = matrix.mapRadius(1f)
            val isMirrored = FloatArray(9).also(matrix::getValues)[Matrix.MSCALE_X] < 0 && places.size > 1
            val points = FloatArray(photoPoints.size)
            val at = FloatArray(2)
            for (p in 0 until FaceMap.COUNT) {
                // In a mirrored photo the finder gives each side of the picture the points of that side.
                val from = if (isMirrored) MIRROR[p] else p
                at[0] = photoPoints[from * 3]; at[1] = photoPoints[from * 3 + 1]
                matrix.mapPoints(at)
                points[p * 3] = at[0] / width; points[p * 3 + 1] = at[1] / width; points[p * 3 + 2] = photoPoints[from * 3 + 2] * scale / width
            }
            points
        }
        return Scene(picture, faces)
    }

    private fun drawnScene(pose: FacePose): Scene {
        pose.turn()
        val picture = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888)
        val points = FacePicture.drawnPoints(pose)
        Canvas(picture).apply { drawColor(Color.rgb(96, 110, 134)); FacePicture.drawFace(this, points, pose, 720f) }
        return Scene(picture, listOf(points))
    }

    private fun sheet(name: String, pictures: List<Bitmap>, scale: Float = 0.5f, columns: Int = 5) {
        val w = (pictures[0].width * scale).toInt()
        val h = (pictures[0].height * scale).toInt()
        val all = Bitmap.createBitmap(w * minOf(columns, pictures.size), h * ((pictures.size + columns - 1) / columns), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(all)
        pictures.forEachIndexed { i, picture ->
            canvas.save()
            canvas.translate((i % columns * w).toFloat(), (i / columns * h).toFloat())
            canvas.scale(scale, scale)
            canvas.drawBitmap(picture, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }
        all.write(name)
    }

    private companion object {
        /** For each point the one on the other side of the face: its mirror image on the calm face. */
        val MIRROR = IntArray(FaceMap.COUNT) { p ->
            val calm = FaceMap.calmFace
            (0 until FaceMap.COUNT).minBy { q -> abs(calm[q * 3] + calm[p * 3]) + abs(calm[q * 3 + 1] - calm[p * 3 + 1]) + abs(calm[q * 3 + 2] - calm[p * 3 + 2]) }
        }
    }
}
