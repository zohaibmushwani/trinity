package com.trinity.sample

import com.trinity.sample.domain.engine.CommandHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandHistoryTest {

    @Test
    fun `undo and redo walk state accurately and clear redo branch on new push`() {
        val history = CommandHistory<String>(maxCapacity = 5)
        var current = "v0"

        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
        assertNull(history.undo(current))
        assertNull(history.redo(current))

        history.push(current); current = "v1"
        history.push(current); current = "v2"
        assertEquals(2, history.undoCount)

        current = history.undo(current)!!
        assertEquals("v1", current)
        assertTrue(history.canRedo)

        current = history.redo(current)!!
        assertEquals("v2", current)
        assertFalse(history.canRedo)

        current = history.undo(current)!!
        history.push(current); current = "v2_branch"
        assertFalse(history.canRedo)
        assertEquals("v1", history.undo(current))
    }

    @Test
    fun `max capacity evicts oldest snapshots without crashing`() {
        val history = CommandHistory<Int>(maxCapacity = 3)
        history.push(1)
        history.push(2)
        history.push(3)
        history.push(4) // evicts 1

        assertEquals(3, history.undoCount)
        assertEquals(4, history.undo(5))
        assertEquals(3, history.undo(4))
        assertEquals(2, history.undo(3))
        assertNull(history.undo(2))
    }
}
