package com.trinity.sample

import com.trinity.sample.ui.components.blurred
import com.trinity.sample.ui.components.straightened
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureMathTest {
    @Test
    fun `a turn stays within half a circle and snaps when nearly straight`() {
        assertEquals(0f, straightened(3f), 0f)
        assertEquals(90f, straightened(87f), 0f)
        assertEquals(0f, straightened(361f), 0f)
        assertEquals(-20f, straightened(340f), 0.001f)
        assertEquals(45f, straightened(405f), 0.001f)
    }

    @Test
    fun `blur keeps an even colour and spreads a bright dot`() {
        val grey = IntArray(25) { 0xFF808080.toInt() }
        assertTrue(blurred(grey, 5, 5, 1, 2).all { it == 0xFF808080.toInt() })

        val dot = IntArray(25) { 0xFF000000.toInt() }.also { it[12] = 0xFFFFFFFF.toInt() }
        val soft = blurred(dot, 5, 5, 1, 1)
        assertTrue(soft[12] and 0xFF in 1..254)
        assertTrue(soft[11] and 0xFF > 0)
    }
}
