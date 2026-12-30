package com.trinity.sample

import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.engine.CubeLut
import com.trinity.sample.engine.LookPreview
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeLutTest {
    private val filter = FilterPreset(id = "x", name = "X", folderName = "")

    /** A table of [size] steps where each colour becomes what [change] says. Red moves fastest. */
    private fun cube(size: Int, head: String = "", change: (Float, Float, Float) -> List<Float>) = sequence {
        yield("# made for a test")
        yield("TITLE \"Test look\"")
        yield("LUT_3D_SIZE $size")
        if (head.isNotEmpty()) yieldAll(head.lines())
        yield("")
        for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
            yield(change(r / (size - 1f), g / (size - 1f), b / (size - 1f)).joinToString(" "))
        }
    }

    private fun through(table: IntArray, colour: Int) = intArrayOf(colour).also { LookPreview.apply(it, table, filter) }[0]

    private fun near(want: Int, got: Int, by: Int = 4) {
        for (shift in listOf(0, 8, 16)) {
            assertTrue("wanted ${want.toUInt().toString(16)} got ${got.toUInt().toString(16)}", abs((want shr shift and 255) - (got shr shift and 255)) <= by)
        }
        assertEquals(255, got ushr 24)
    }

    @Test
    fun `a table that changes nothing keeps every colour, at any size`() {
        for (size in listOf(2, 17, 33, 64, 65)) {
            val table = CubeLut.read(cube(size) { r, g, b -> listOf(r, g, b) })!!
            for (colour in listOf(0xFF000000, 0xFFFFFFFF, 0xFFB8532A, 0xFF102030, 0xFF00FF80)) near(colour.toInt(), through(table, colour.toInt()))
        }
    }

    @Test
    fun `red, green and blue do not get mixed up`() {
        val table = CubeLut.read(cube(9) { r, g, b -> listOf(g, b, r) })!!
        near(0xFF20A0E0.toInt(), through(table, 0xFFE020A0.toInt()))
    }

    @Test
    fun `values outside the range of colours are cut off`() {
        val table = CubeLut.read(cube(2) { r, _, _ -> listOf(r * 3, -1f, 0.5f) })!!
        near(0xFFFF0080.toInt(), through(table, 0xFFFFFFFF.toInt()))
    }

    @Test
    fun `the range the file is made for is used`() {
        val table = CubeLut.read(cube(5, "DOMAIN_MIN 0 0 0\nDOMAIN_MAX 2.0 2.0 2.0") { r, g, b -> listOf(r, g, b) })!!
        near(0xFF808080.toInt(), through(table, 0xFFFFFFFF.toInt()))
    }

    @Test
    fun `tabs, spaces and small numbers are fine`() {
        val lines = sequenceOf("LUT_3D_SIZE\t2", "  0 0 0 ", "1.0e0 0 0", "0\t1 0", "1 1 0", "0 0 1", "1 0 1", "0 1 1", "1 1 1", "", "# end")
        assertNotNull(CubeLut.read(lines))
    }

    @Test
    fun `files that are not a whole table are refused`() {
        val good = cube(3) { r, g, b -> listOf(r, g, b) }.toList()
        assertNull(CubeLut.read(emptySequence()))
        assertNull("cut short", CubeLut.read(good.dropLast(1).asSequence()))
        assertNull("too long", CubeLut.read((good + "0 0 0").asSequence()))
        assertNull("no size", CubeLut.read(good.filterNot { it.startsWith("LUT") }.asSequence()))
        assertNull("words", CubeLut.read((good.dropLast(1) + "1 one 1").asSequence()))
        assertNull("two numbers", CubeLut.read((good.dropLast(1) + "1 1").asSequence()))
        assertNull("not a number", CubeLut.read((good.dropLast(1) + "NaN 1 1").asSequence()))
        assertNull("one curve per colour", CubeLut.read(sequenceOf("LUT_1D_SIZE 2", "0 0 0", "1 1 1")))
        for (size in listOf("1", "66", "0", "-4", "x", "")) assertNull(size, CubeLut.read(sequenceOf("LUT_3D_SIZE $size", "0 0 0")))
        assertNull("a photo", CubeLut.read(sequenceOf("\uFFFD\uFFFDJFIF\u0000", "\u0001\u0002")))
        assertNull("no room", CubeLut.read(cube(2, "DOMAIN_MAX 0 0 0") { r, g, b -> listOf(r, g, b) }))
    }
}
