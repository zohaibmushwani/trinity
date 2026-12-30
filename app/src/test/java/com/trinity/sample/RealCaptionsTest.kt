package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.domain.engine.CaptionFiles
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.TextFonts
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A real file with Urdu and Arabic captions, from reading it to the pictures. Look at those in build/reports/visual_tests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RealCaptionsTest {
    private val file = File("/work/samples/text/urdu_arabic.srt")
    private lateinit var lines: List<CaptionFiles.Line>

    @Before
    fun read() {
        assumeTrue(file.exists())
        TextFonts.init(RuntimeEnvironment.getApplication())
        val result = CaptionFiles.read(file.readBytes()) as CaptionFiles.Result.Read
        assertEquals(0, result.skipped)
        lines = result.lines
    }

    @Test
    fun `times and words are those of the file`() {
        assertEquals(listOf(500L to 2_000L, 2_200L to 4_000L, 4_000L to 7_500L), lines.map { it.startMs to it.endMs })
        assertEquals("یہ میری پہلی ویڈیو ہے", lines[0].text)
        assertTrue(lines[1].text.endsWith("☕"))
        assertTrue(lines[2].text.endsWith("2026"))
        assertEquals(lines, (CaptionFiles.read(CaptionFiles.writeSrt(lines).toByteArray()) as CaptionFiles.Result.Read).lines)
    }

    @Test
    fun `every caption fits on the picture in every font`() {
        for ((width, height) in listOf(540 to 960, 960 to 540)) {
            val fonts = TextFonts.ready.map { it.id }
            val sheet = Bitmap.createBitmap(width * 3, fonts.size * 190, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet).apply { drawColor(Color.rgb(70, 90, 110)) }
            fonts.forEachIndexed { row, font ->
                lines.forEachIndexed { column, line ->
                    val item = CaptionItem(text = line.text, startMs = line.startMs, endMs = line.endMs)
                    val style = CaptionStyle(look = TextLook(fontId = font), wordHex = "#FFD60A")
                    val picture = Scene.caption(item, style, (line.startMs + line.endMs) / 2.0).picture as Picture.Text
                    val drawn = OverlayPainter.paint(picture, width, height)
                    val (w, h) = OverlayPainter.measure(picture, width, height)
                    assertTrue("$font is $w wide on $width", w <= width)
                    assertTrue("$font is $h high on $height", h <= height / 2)
                    canvas.drawBitmap(drawn, column * width + (width - drawn.width) / 2f, row * 190 + (190 - drawn.height) / 2f, null)
                }
            }
            val out = File("build/reports/visual_tests/real_captions_${width}x$height.png")
            out.parentFile!!.mkdirs()
            out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
