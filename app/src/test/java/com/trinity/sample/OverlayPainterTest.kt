package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TextSide
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.repository.TitleStyles
import com.trinity.sample.engine.Letters
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.ShapePainter
import com.trinity.sample.engine.TextFonts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.math.ceil

private const val W = 1080
private const val H = 1920
private const val URDU = "یہ میری پہلی ویڈیو ہے"
private const val FAMILY = "👨‍👩‍👧‍👦"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OverlayPainterTest {
    private fun title(text: String, look: TextLook? = TextLook(), size: Float = 0.075f, color: String = "#FFFFFF", letters: Int = Int.MAX_VALUE, word: Int = -1, wordColor: String? = null) =
        Picture.Text(text, TextStylePreset.PILL, color, size, look, letters, word, wordColor)

    private fun paint(picture: Picture.Text) = OverlayPainter.paint(picture, W, H)

    private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    /** The columns with anything in them, or null. */
    private fun Bitmap.inked(): IntRange? {
        val all = pixels()
        val columns = (0 until width).filter { x -> (0 until height).any { y -> Color.alpha(all[y * width + x]) > 40 } }
        return if (columns.isEmpty()) null else columns.first()..columns.last()
    }

    // --- Older projects ---

    /** The painter as it was before looks, to compare with. */
    private fun before(picture: Picture.Text): Bitmap {
        val size = W * picture.size
        val letters = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            color = Color.parseColor(picture.color)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val padX = size * 0.5f
        val padY = size * 0.35f
        val longest = picture.text.split('\n').maxOf { Layout.getDesiredWidth(it, letters) }
        val width = ceil(minOf(longest, W * 0.94f - padX * 2)).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(picture.text, 0, picture.text.length, letters, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build()
        val bitmap = Bitmap.createBitmap(ceil(width + padX * 2).toInt(), ceil(layout.height + padY * 2).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(166, 0, 0, 0) }
        canvas.drawRoundRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), size * 0.7f, size * 0.7f, back)
        canvas.translate(padX, padY)
        layout.draw(canvas)
        return bitmap
    }

    @Test
    fun `a title without a look is drawn as before`() {
        for (text in listOf("Homemade chai", "Two\nlines", URDU, "Fun 🎉 time", "A long title that has to go over more than one line on the video")) {
            val picture = title(text, look = null, color = "#FFB84D")
            assertTrue(text, before(picture).sameAs(paint(picture)))
        }
    }

    // --- Size ---

    @Test
    fun `the frame has the same middle as the picture and never leaves the video`() {
        val texts = listOf(
            "Hi", "word ".repeat(100).trim(), "Supercalifragilisticexpialidocious".repeat(3), "😂".repeat(60), "$URDU ".repeat(20).trim(), "مرحبا Hello سلام 123", "a\nb\n\nc", "例".repeat(80)
        )
        for (text in texts) for (size in listOf(0.03f, 0.075f, 0.3f)) for ((w, h) in listOf(1080 to 1920, 1920 to 1080, 360 to 640, 1080 to 1080)) {
            for (style in listOf(TitleStyles.First, TitleStyles.ready.first { it.id == "fire" }, TitleStyles.ready.first { it.id == "typed" })) {
                val picture = title(text, style.look, size)
                val (mw, mh) = OverlayPainter.measure(picture, w, h)
                val name = "${text.take(12)} $size ${w}x$h ${style.id}: ${mw}x$mh"
                assertTrue(name, mw in 1..(w * 0.97f).toInt() && mh in 1..(h * 0.97f).toInt())
            }
        }
        val fire = title("Hello", TitleStyles.ready.first { it.id == "fire" }.look)
        val (mw, mh) = OverlayPainter.measure(fire, W, H)
        val bitmap = paint(fire)
        assertTrue(bitmap.width > mw && (bitmap.width - mw) % 2 == 0 && bitmap.width - mw == bitmap.height - mh)
        // Nothing of the glow is cut off.
        val edge = bitmap.pixels().filterIndexed { i, _ -> i < bitmap.width || i % bitmap.width == 0 }
        assertTrue("glow is cut", edge.all { Color.alpha(it) < 6 })
    }

    @Test
    fun `the preview and the saved video break lines at the same words`() {
        val picture = title("The quick brown fox jumps over the lazy dog and runs away again", TextLook("anton", letterSpacing = 0.03f))
        val small = OverlayPainter.measure(picture, 333, 592)
        val large = OverlayPainter.measure(picture, 1080, 1920)
        assertEquals(large.first / 1080f, small.first / 333f, 0.01f)
        assertEquals(large.second / 1080f, small.second / 333f, 0.01f)
    }

    @Test
    fun `five hundred letters of an older project can still be drawn`() {
        val long = title("word ".repeat(400), look = null, size = 0.3f)
        assertTrue(OverlayPainter.measure(long, W, H).second <= H * 2)
        assertTrue(paint(long).height <= H * 2)
    }

    @Test
    fun `empty text and only spaces do not break`() {
        for (text in listOf("", " ", "\n", "\n\n ")) for (look in listOf(null, TextLook(backHex = "#FF0000", backFollowsLines = true, side = TextSide.LEFT))) {
            val bitmap = paint(title(text, look))
            assertTrue(bitmap.width > 0 && bitmap.height > 0)
        }
    }

    // --- Letters that are not typed yet ---

    @Test
    fun `typing shows more and more and never moves what is there`() {
        for (look in listOf(null, TextLook("lexend"), TextLook("dm_serif", side = TextSide.RIGHT))) {
            val full = paint(title("Wavy fish swim", look))
            var last = -1
            for (n in 0..14) {
                val part = paint(title("Wavy fish swim", look, letters = n))
                assertEquals(full.width to full.height, part.width to part.height)
                val lit = part.pixels().count { Color.red(it) > 128 }
                assertTrue("$n letters", lit >= last)
                last = lit
            }
            assertTrue(full.sameAs(paint(title("Wavy fish swim", look, letters = 14))))
            // "AVAVA" has letters that stand very close; the first one stays where it is.
            val starts = (1..5).map { paint(title("AVAVA", look?.copy(side = TextSide.CENTER, shadowHex = null) ?: TextLook("anton"), letters = it)).inked()!!.first }
            assertTrue("$starts", starts.max() - starts.min() <= 1)
        }
        assertNull(paint(title("Hello", TitleStyles.ready.first { it.id == "news" }.look, letters = 0)).inked())
        // A hidden part leaves no edge, glow or shadow behind.
        val fire = TitleStyles.ready.first { it.id == "fire" }.look
        val half = paint(title("AAAAAAAA        AAAAAAAA", fire, letters = 9))
        assertTrue(half.inked()!!.last < half.width * 0.62f)
    }

    @Test
    fun `an emoji and an accent are never cut in two and joined letters come as words`() {
        assertEquals(0, Letters.visibleEnd("Hello", -3))
        assertEquals(3, Letters.visibleEnd("Hello", 3))
        assertEquals(5, Letters.visibleEnd("Hello", 99))
        val text = "a$FAMILY!"
        for (n in 1..FAMILY.length) assertEquals("$n", 1, Letters.visibleEnd(text, n))
        assertEquals(1 + FAMILY.length, Letters.visibleEnd(text, 1 + FAMILY.length))
        for (one in listOf("❤️", "👍🏽", "🇵🇰", "1️⃣", "e\u0301")) for (n in 1 until one.length) assertEquals(one, 0, Letters.visibleEnd(one + "x", n))
        val first = URDU.indexOf(' ')
        for (n in 1 until first) assertEquals(0, Letters.visibleEnd(URDU, n))
        assertEquals(first, Letters.visibleEnd(URDU, first))
        assertEquals(first + 1, Letters.visibleEnd(URDU, first + 3))
        assertEquals("Go ".length, Letters.visibleEnd("Go سلام", 5))
        assertEquals(6, Letters.visibleEnd("سلام Go", 6))
    }

    // --- One word in another colour ---

    @Test
    fun `only the word that is said changes`() {
        fun red(bitmap: Bitmap) = bitmap.pixels().count { Color.red(it) > 200 && Color.green(it) < 60 && Color.alpha(it) > 200 }
        for (look in listOf(null, TextLook("lexend", colorEndHex = "#00FF00", edgeHex = "#000000"))) {
            val plain = paint(title("one two  three", look))
            val said = paint(title("one two  three", look, word = 2, wordColor = "#FF0000"))
            assertEquals(0, red(plain))
            assertTrue(red(said) > 200)
            assertEquals(plain.width to plain.height, said.width to said.height)
            assertTrue(said.pixels().let { all -> all.indices.none { it % said.width < said.width / 2 && all[it] != plain.pixels0[it] } })
            assertTrue(plain.sameAs(paint(title("one two  three", look, word = 9, wordColor = "#FF0000"))))
            assertTrue(plain.sameAs(paint(title("one two  three", look, word = 1))))
        }
        val capitals = TextLook("lexend", isUpperCase = true)
        assertTrue(red(paint(title("straße two", capitals, word = 1, wordColor = "#FF0000"))) > 200)
        assertEquals(3, Letters.inCapitals("ßa", 2).coerceAtMost(3))
        assertEquals(2, Letters.inCapitals("ßa", 1))
    }

    private val cache = HashMap<Bitmap, IntArray>()
    private val Bitmap.pixels0 get() = cache.getOrPut(this) { pixels() }

    @Test
    fun `sides are the same sides in every language`() {
        for (text in listOf("A long first line\nshort", "$URDU $URDU\nسلام")) {
            fun second(side: TextSide): IntRange {
                val bitmap = paint(title(text, TextLook("lateef", side = side)))
                return Bitmap.createBitmap(bitmap, 0, bitmap.height * 11 / 20, bitmap.width, bitmap.height * 9 / 20).inked()!!
            }
            val left = second(TextSide.LEFT)
            val middle = second(TextSide.CENTER)
            val right = second(TextSide.RIGHT)
            assertTrue("$left $middle $right", left.first < middle.first && middle.first < right.first)
        }
    }

    // --- Fonts ---

    @Test
    fun `every font opens and an unknown one is the plain one`() {
        val plain = TextFonts.typeface("system")
        TextFonts.ready.filter { it.file != null }.forEach { assertFalse(it.id, plain == TextFonts.typeface(it.id)) }
        assertEquals(plain, TextFonts.typeface("no such font"))
        assertEquals(plain, TextFonts.typeface("own:gone.ttf"))
        TitleStyles.ready.forEach { style -> assertTrue(style.id, TextFonts.ready.any { it.id == style.look.fontId }) }
        assertEquals(TitleStyles.ready.size, TitleStyles.ready.map { it.id }.toSet().size)
    }

    @Test
    fun `own fonts are checked, kept once and can be removed`() {
        val file = File("src/main/res/font/title_righteous.ttf").readBytes()
        assertNull(TextFonts.add("photo.ttf", ByteArrayInputStream("not a font at all".toByteArray())))
        assertNull(TextFonts.add("empty.ttf", ByteArrayInputStream(ByteArray(0))))
        assertTrue(TextFonts.own().isEmpty())
        val own = TextFonts.add("../../میرا فونٹ.otf", ByteArrayInputStream(file))
        assertNotNull(own)
        assertEquals("میرا فونٹ", own!!.name)
        assertEquals(own, TextFonts.add("میرا فونٹ.ttf", ByteArrayInputStream(file)))
        assertEquals(listOf(own), TextFonts.own())
        val other = TextFonts.add("میرا فونٹ.ttf", ByteArrayInputStream(File("src/main/res/font/title_anton.ttf").readBytes()))!!
        assertEquals("میرا فونٹ 2", other.name)
        val plain = paint(title("Hello", TextLook()))
        assertFalse(plain.sameAs(paint(title("Hello", TextLook(own.id)))))
        TextFonts.remove(own)
        TextFonts.remove(other)
        assertTrue(plain.sameAs(paint(title("Hello", TextLook(own.id)))))
        assertTrue(TextFonts.own().isEmpty())
    }

    // --- Drawn stickers ---

    @Test
    fun `shapes take a colour and stay inside their frame`() {
        for (shape in ShapePainter.all) {
            val picture = Picture.Text(shape.glyph, TextStylePreset.OUTLINE, "#FF0000", 0.18f)
            val bitmap = paint(picture)
            assertEquals(shape.glyph, OverlayPainter.measure(picture, W, H), bitmap.width to bitmap.height)
            val all = bitmap.pixels()
            assertTrue(shape.glyph, all.count { Color.red(it) > 200 && Color.green(it) < 60 } > 500)
            assertTrue("${shape.glyph} is cut", all.filterIndexed { i, _ -> i < bitmap.width || i >= all.size - bitmap.width || i % bitmap.width in listOf(0, bitmap.width - 1) }.all { Color.alpha(it) < 40 })
        }
        // A title may say the same.
        assertNull(ShapePainter.find(title("shape:arrow")))
    }

    // --- Pictures to look at ---

    private fun sheet(name: String, columns: Int, cells: List<Picture.Text>, cellW: Int = 400, cellH: Int = 220) {
        val rows = (cells.size + columns - 1) / columns
        val sheet = Bitmap.createBitmap(columns * cellW, rows * cellH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        cells.forEachIndexed { i, picture ->
            val x = i % columns * cellW.toFloat()
            val y = i / columns * cellH.toFloat()
            val back = Paint().apply { shader = LinearGradient(x, y, x + cellW, y + cellH, Color.rgb(196, 120, 70), Color.rgb(20, 60, 70), Shader.TileMode.CLAMP) }
            canvas.drawRect(x + 2, y + 2, x + cellW - 2, y + cellH - 2, back)
            val bitmap = OverlayPainter.paint(picture, cellW, cellH)
            canvas.drawBitmap(bitmap, x + (cellW - bitmap.width) / 2f, y + (cellH - bitmap.height) / 2f, null)
        }
        File("build/reports/visual_tests").apply { mkdirs() }.resolve("$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 95, it) }
    }

    @Test
    fun `contact sheets`() {
        sheet("text_fonts", 4, TextFonts.ready.flatMap { font -> listOf("Morning Chai 24", URDU).map { title(it, TextLook(font.id), 0.2f) } })
        sheet("text_styles", 4, TitleStyles.ready.map { title("Street food", it.look, 0.25f, it.colorHex) })
        sheet("text_styles_urdu", 4, TitleStyles.ready.map { title("آج کا سفر", it.look, 0.25f, it.colorHex) })
        val fire = TitleStyles.ready.first { it.id == "fire" }.look
        sheet(
            "text_edge_cases", 3, listOf(
                title("Party 🎉🔥 time ❤️", fire, 0.16f, "#FFE259"), title("مرحبا Hello سلام 123!", TextLook("lalezar", edgeHex = "#000000"), 0.14f),
                title("Supercalifragilistic\nexpialidocious", TextLook("anton"), 0.3f), title("word and ".repeat(55), TextLook("lexend"), 0.075f),
                title("One line\nand a longer second line\nthree", TextLook("lexend", backHex = "#FFFFFF", backOpacity = 1f, backRound = 0.6f, backFollowsLines = true), 0.1f, "#111111"),
                title("Left side\nof two lines", TextLook("dm_serif", side = TextSide.LEFT, isItalic = true, lineSpacing = 1.3f), 0.16f),
                title("Being typed now", TextLook("patrick", backHex = "#000000"), 0.16f, letters = 9), title("say this word now", TextLook("bebas", edgeHex = "#000000"), 0.16f, word = 2, wordColor = "#FFE600"),
                title("$URDU $URDU", TextLook("nastaliq", side = TextSide.RIGHT, shadowHex = "#000000", backHex = "#7A1FA2"), 0.11f),
                title("$URDU $URDU", TextLook("nastaliq", glowHex = "#00FFCC"), 0.11f, letters = 14, word = 1, wordColor = "#FFE600"),
                title("SPACED", TextLook("bebas", letterSpacing = 0.5f, backHex = "#000000"), 0.16f), title("Old outline 😎", null, 0.12f).copy(style = TextStylePreset.OUTLINE)
            ), 520, 300
        )
        val colours = listOf("#FFFFFF", "#FFE600", "#FF3B5C", "#23D5A0")
        sheet("text_shapes", 6, ShapePainter.all.mapIndexed { i, it -> Picture.Text(it.glyph, TextStylePreset.OUTLINE, colours[i % 4], 0.5f) }, 260, 200)
    }
}
