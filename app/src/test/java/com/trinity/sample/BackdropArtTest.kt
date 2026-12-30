package com.trinity.sample

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.camera.BackdropLook
import com.trinity.sample.camera.Backdrops
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.camera.PersonCut
import com.trinity.sample.camera.PersonFinder
import com.trinity.sample.ui.screens.keepBackdropPhoto
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The places the app paints itself, and the person's own photo. The sheets are looked at by a person. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackdropArtTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun everyPlaceInEveryShape() {
        for ((name, w, h) in listOf(Triple("tall", 720, 1280), Triple("wide", 1280, 720), Triple("square", 720, 720))) {
            val all = Backdrops.all.map { it.paint(w, h) }
            all.forEachIndexed { i, picture ->
                assertEquals(w to h, picture.width to picture.height)
                // Nothing behind them may shine through.
                for (x in 0 until w step 71) for (y in 0 until h step 71) assertEquals("${Backdrops.all[i].id} $x $y", 255, Color.alpha(picture.getPixel(x, y)))
            }
            val sheet = Bitmap.createBitmap(w * 2, h * 2 / 3, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet).apply { scale(1 / 3f, 1 / 3f) }
            all.forEachIndexed { i, picture -> canvas.drawBitmap(picture, (i % 6 * w).toFloat(), (i / 6 * h).toFloat(), Paint(Paint.FILTER_BITMAP_FLAG)) }
            sheet.write("backdrops_$name")
        }
    }

    @Test
    fun aPlaceLooksTheSameEveryTime() {
        for (place in Backdrops.places) assertTrue(place.id, place.paint(180, 320).sameAs(place.paint(180, 320)))
        assertEquals(Backdrops.all.size, Backdrops.all.map { it.id }.toSet().size)
        assertNull(Backdrops.find("a place of a later version"))
        assertNull(Backdrops.find(null))
    }

    @Test
    fun aChosenBackdropIsALook() {
        assertTrue(LiveLook().isPlain)
        assertFalse(LiveLook(backdrop = BackdropLook(BackdropLook.BLUR)).isPlain)
        assertTrue(LiveLook(backdrop = BackdropLook(null, 1f, "/a/photo.jpg")).isPlain)
    }

    /** Red at the left, green in the middle, blue at the right. */
    private fun photo(w: Int, h: Int, turn: Int = ExifInterface.ORIENTATION_NORMAL): File {
        val picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint()
        listOf(Color.RED, Color.GREEN, Color.BLUE).forEachIndexed { i, color -> Canvas(picture).drawRect(w * i / 3f, 0f, w * (i + 1) / 3f, h.toFloat(), paint.apply { this.color = color }) }
        val file = folder.newFile("photo$w$h$turn.jpg")
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        if (turn != ExifInterface.ORIENTATION_NORMAL) ExifInterface(file.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "$turn"); saveAttributes() }
        return file
    }

    private fun assertColor(what: String, wanted: Int, got: Int) =
        assertTrue("$what: ${Integer.toHexString(got)}", (0..2).all { abs((wanted shr it * 8 and 0xFF) - (got shr it * 8 and 0xFF)) < 40 })

    @Test
    fun aPhotoFillsThePictureAndKeepsItsShape() {
        val tall = Backdrops.photo(photo(900, 300).path, 90, 160)!!
        assertEquals(90 to 160, tall.width to tall.height)
        // Only its middle is left of a wide photo.
        for (x in listOf(3, 45, 86)) for (y in listOf(3, 80, 156)) assertColor("$x $y", Color.GREEN, tall.getPixel(x, y))
        val wide = Backdrops.photo(photo(300, 900).path, 320, 180)!!
        assertColor("left", Color.RED, wide.getPixel(20, 90))
        assertColor("right", Color.BLUE, wide.getPixel(300, 90))
    }

    @Test
    fun aPhotoTakenSidewaysStandsUpright() {
        val upright = Backdrops.photo(photo(900, 300, ExifInterface.ORIENTATION_ROTATE_90).path, 60, 180)!!
        assertColor("top", Color.RED, upright.getPixel(30, 15))
        assertColor("bottom", Color.BLUE, upright.getPixel(30, 165))
    }

    @Test
    fun aHugePhotoAndAPanorama() {
        assertNotNull(Backdrops.photo(photo(6000, 4000).path, 1080, 1920))
        assertNotNull(Backdrops.photo(photo(9000, 200).path, 1080, 1920))
        assertNotNull(Backdrops.photo(photo(1, 1).path, 1080, 1920))
    }

    @Test
    fun aPhotoThatIsGoneOrNoPicture() {
        assertNull(Backdrops.photo("/gone/photo.jpg", 90, 160))
        assertNull(Backdrops.photo(folder.newFile("empty.jpg").path, 90, 160))
        assertNull(Backdrops.photo(folder.newFile("words.jpg").apply { writeText("not a picture") }.path, 90, 160))
    }

    @Test
    fun onlyTheNewestPhotoIsKept() {
        val first = keepBackdropPhoto(context, Uri.fromFile(photo(300, 300)))!!
        val second = keepBackdropPhoto(context, Uri.fromFile(photo(300, 200)))!!
        assertFalse(File(first).exists())
        assertTrue(File(second).exists())
        // One that cannot be read does not take the good one away.
        assertNull(keepBackdropPhoto(context, Uri.fromFile(folder.newFile("bad.jpg").apply { writeText("no") })))
        assertNull(keepBackdropPhoto(context, Uri.parse("content://nobody/1")))
        assertEquals(listOf(File(second)), File(second).parentFile!!.listFiles()!!.toList())
    }

    private class Says(val sure: (Int, Int) -> Int) : PersonFinder {
        var isClosed = false
        override fun find(picture: ByteBuffer, timeNs: Long, mask: ByteBuffer) {
            for (i in 0 until PersonFinder.PIXELS) mask.put(i, sure(i % PersonFinder.SIDE, i / PersonFinder.SIDE).toByte())
        }
        override fun close() { isClosed = true }
    }

    @Test
    fun thePersonIsCutOutForTheChoices() {
        val picture = Bitmap.createBitmap(240, 426, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val finder = Says { x, _ -> if (x < 128) 250 else 5 }
        val cut = PersonCut.of(picture) { finder }!!
        assertEquals(240 to 426, cut.width to cut.height)
        assertColor("person", Color.RED, cut.getPixel(40, 200))
        assertEquals(255, Color.alpha(cut.getPixel(40, 200)))
        assertEquals(0, Color.alpha(cut.getPixel(200, 200)))
        assertTrue(finder.isClosed)
        assertNull(PersonCut.of(picture) { Says { _, _ -> 5 } })
    }
}
