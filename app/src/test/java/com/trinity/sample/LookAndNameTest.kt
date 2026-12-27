package com.trinity.sample

import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.repository.freeFile
import com.trinity.sample.engine.LookPreview
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LookAndNameTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val plain = FilterPreset(id = "x", name = "X", folderName = "x", lutAssetPath = null)
    private val colours = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFB8532A.toInt(), 0xFF102030.toInt())

    @Test
    fun aFilterThatChangesNothingKeepsThePicture() {
        val pixels = colours.copyOf()
        LookPreview.apply(pixels, null, plain)
        assertArrayEquals(colours, pixels)
    }

    @Test
    fun aColourTableIsReadInTheSameOrderAsTheEngine() {
        // A table that gives back the colour it is asked for: 64 steps each of red, green and blue.
        val table = IntArray(512 * 512) { i ->
            val x = i % 512
            val y = i / 512
            val blue = y / 64 * 8 + x / 64
            (x % 64 * 255 / 63 shl 16) or (y % 64 * 255 / 63 shl 8) or (blue * 255 / 63)
        }
        val pixels = colours.copyOf()
        LookPreview.apply(pixels, table, plain)
        pixels.forEachIndexed { i, got ->
            assertEquals(255, got ushr 24)
            for (shift in listOf(0, 8, 16)) assertTrue(kotlin.math.abs((got shr shift and 255) - (colours[i] shr shift and 255)) <= 3)
        }
    }

    @Test
    fun savedVideosAreNamedAfterTheProject() {
        val dir = folder.root
        assertEquals("Making chai.mp4", freeFile(dir, "Making chai").name)
        freeFile(dir, "Making chai").createNewFile()
        assertEquals("Making chai 2.mp4", freeFile(dir, "Making chai").name)
        assertEquals("a b c.mp4", freeFile(dir, " a/b:  c. ").name)
        assertEquals("Trinity.mp4", freeFile(dir, "../").name)
        assertEquals("چائے.mp4", freeFile(dir, "چائے").name)
    }
}
