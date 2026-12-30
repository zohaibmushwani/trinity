package com.trinity.sample

import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.domain.engine.CaptionEdits
import com.trinity.sample.domain.engine.CaptionFiles
import com.trinity.sample.domain.engine.CaptionLook
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.TrimEdge
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionEditsTest {
    private fun line(id: String, start: Long, end: Long, text: String = id) = CaptionItem(id = id, text = text, startMs = start, endMs = end)
    private fun times(list: List<CaptionItem>) = list.map { Triple(it.text, it.startMs, it.endMs) }
    private val two = listOf(line("a", 1000, 3000, "one two three four"), line("b", 5000, 7000, "five"))

    @Test
    fun aNewLineStartsAtThePlayheadAndStopsAtTheNext() {
        assertEquals(3500L to 5000L, CaptionEdits.add(two, 3500, 20_000).line.let { it.startMs to it.endMs })
        assertEquals(10_000L to 12_800L, CaptionEdits.add(two, 10_000, 20_000).line.let { it.startMs to it.endMs })
    }

    @Test
    fun aNewLineFollowsTheLineThatIsThere() {
        val added = CaptionEdits.add(two, 2000, 20_000)
        assertEquals(3000L, added.line.startMs)
        assertEquals(listOf("a", added.line.id, "b"), added.captions.map { it.id })
    }

    @Test
    fun aNewLineNearTheEndOfTheVideoIsStillVisible() {
        assertEquals(9000L to 10_000L, CaptionEdits.add(emptyList(), 9990, 10_000).line.let { it.startMs to it.endMs })
        // Without a video there is no end.
        assertEquals(0L to 2800L, CaptionEdits.add(emptyList(), 0, 0).line.let { it.startMs to it.endMs })
    }

    @Test
    fun splitAtTheCursor() {
        val cut = CaptionEdits.split(two, "a", 7, playheadMs = 0, newId = "n")
        assertEquals(listOf("a", "n", "b"), cut.map { it.id })
        assertEquals("one two", cut[0].text)
        assertEquals("three four", cut[1].text)
        assertEquals(cut[0].endMs, cut[1].startMs)
        assertEquals(1823L, cut[0].endMs)
        // The playhead decides when it is inside the line.
        assertEquals(2500L, CaptionEdits.split(two, "a", 7, playheadMs = 2500)[0].endMs)
    }

    @Test
    fun splitNeedsWordsOnBothSidesAndTime() {
        assertSame(two, CaptionEdits.split(two, "a", 0, 2000))
        assertSame(two, CaptionEdits.split(two, "a", 99, 2000))
        assertSame(two, CaptionEdits.split(two, "nobody", 3, 2000))
        val short = listOf(line("s", 0, 500, "too short"))
        assertSame(short, CaptionEdits.split(short, "s", 3, 100))
    }

    @Test
    fun joinWithTheNext() {
        assertEquals(listOf(Triple("one two three four five", 1000L, 7000L)), times(CaptionEdits.join(two, "a")))
        assertSame(two, CaptionEdits.join(two, "b"))
    }

    @Test
    fun edges() {
        assertEquals(900L, CaptionEdits.setEdge(two, "a", TrimEdge.START, 900, 20_000)[0].startMs)
        assertEquals(0L, CaptionEdits.setEdge(two, "a", TrimEdge.START, -100, 20_000)[0].startMs)
        assertEquals(3100L, CaptionEdits.setEdge(two, "a", TrimEdge.END, 3100, 20_000)[0].endMs)
        // Past the other edge the line moves and keeps its length.
        assertEquals(Triple("five", 9000L, 11_000L), times(CaptionEdits.setEdge(two, "b", TrimEdge.START, 9000, 20_000))[1])
        assertEquals(Triple("five", 2000L, 4000L), times(CaptionEdits.setEdge(two, "b", TrimEdge.END, 4000, 20_000)).last())
        // Never past the end of the video.
        assertEquals(20_000L, CaptionEdits.setEdge(two, "b", TrimEdge.END, 30_000, 20_000)[1].endMs)
        // The list stays in order.
        assertEquals(listOf("b", "a"), CaptionEdits.setEdge(two, "b", TrimEdge.START, 500, 20_000).map { it.id })
    }

    @Test
    fun importCutsLinesAfterTheVideoAndShiftsNothing() {
        val lines = listOf(CaptionFiles.Line(2000, 4000, "in"), CaptionFiles.Line(9000, 12_000, "half"), CaptionFiles.Line(10_000, 11_000, "out"))
        val replaced = CaptionEdits.imported(two, lines, 10_000, replace = true)
        assertEquals(listOf(Triple("in", 2000L, 4000L), Triple("half", 9000L, 10_000L)), times(replaced.captions))
        assertEquals(2 to 1, replaced.added to replaced.cut)
        val both = CaptionEdits.imported(two, lines, 10_000, replace = false)
        assertEquals(listOf("one two three four", "in", "five", "half"), both.captions.map { it.text })
    }

    @Test
    fun importWhereNothingFitsKeepsTheOldLines() {
        val result = CaptionEdits.imported(two, listOf(CaptionFiles.Line(99_000, 100_000, "late")), 10_000, replace = true)
        assertSame(two, result.captions)
        assertEquals(0 to 1, result.added to result.cut)
        // Without a video nothing is cut.
        assertEquals(1, CaptionEdits.imported(emptyList(), listOf(CaptionFiles.Line(99_000, 100_000, "late")), 0, true).added)
    }

    @Test
    fun tapAlong() {
        val words = CaptionEdits.pastedLines("  first   line \n\n second\nthird\n")
        assertEquals(listOf("first line", "second", "third"), words)
        assertEquals(
            listOf(Triple("first line", 1000L, 2000L), Triple("second", 2000L, 3500L), Triple("third", 3500L, 4000L)),
            times(CaptionEdits.tapped(words, listOf(1000, 2000, 3500, 4000), 60_000))
        )
        // The last line was never ended.
        assertEquals(listOf(Triple("first line", 1000L, 7000L)), times(CaptionEdits.tapped(words, listOf(1000), 60_000)))
        assertEquals(3000L, CaptionEdits.tapped(words, listOf(1000), 3000).single().endMs)
        assertTrue(CaptionEdits.tapped(words, emptyList(), 60_000).isEmpty())
    }

    @Test
    fun theLineUnderThePlayhead() {
        assertEquals("a", CaptionEdits.at(two, 1000)?.id)
        assertNull(CaptionEdits.at(two, 3000))
        assertEquals("over", CaptionEdits.at(two + line("over", 2000, 2500), 2100)?.id)
    }

    @Test
    fun splittingOnTheTimelineDividesTheWords() {
        val project = EditorSnapshot(clips = listOf(MediaClip(id = "c", path = "", displayName = "", durationMs = 20_000)), captions = two)
        val cut = TimelineEditor.split(project, ItemRef(ItemKind.CAPTION, "a"), 2500, newId = "n").captions
        assertEquals(listOf("one two three", "four", "five"), cut.map { it.text })
        assertEquals(listOf("a", "n", "b"), cut.map { it.id })
        // One word cannot be divided, so both parts show it.
        val one = TimelineEditor.split(project, ItemRef(ItemKind.CAPTION, "b"), 6000, newId = "n").captions
        assertEquals(listOf("one two three four", "five", "five"), one.map { it.text })
    }

    @Test
    fun draggingOnTheTimelineMayOverlapAndStaysInOrder() {
        val project = EditorSnapshot(clips = listOf(MediaClip(id = "c", path = "", displayName = "", durationMs = 20_000)), captions = two)
        val moved = TimelineEditor.move(project, ItemRef(ItemKind.CAPTION, "b"), 500).captions
        assertEquals(listOf("b", "a"), moved.map { it.id })
        assertEquals(500L to 2500L, moved[0].startMs to moved[0].endMs)
    }

    @Test
    fun linesWithoutWordsAreNotDrawn() {
        val project = EditorSnapshot(
            clips = listOf(MediaClip(id = "c", path = "", displayName = "", durationMs = 20_000)), captions = listOf(line("e", 0, 3000, " "))
        )
        assertTrue(Scene(project, emptyList()).at(1000.0).none { it.picture is Picture.Text })
    }

    @Test
    fun readyLooksKeepSizePlaceAndTheWordSwitch() {
        assertTrue(CaptionLook.entries.size >= 10)
        val mine = CaptionStyle(size = 1.4f, positionY = 0.5f)
        CaptionLook.entries.forEach { look ->
            val off = look.applyTo(mine)
            assertNull(off.wordHex)
            assertEquals(1.4f to 0.5f, off.size to off.positionY)
            assertEquals(look, CaptionLook.of(off))
            assertEquals(look.wordHex, look.applyTo(mine.copy(wordHex = "#000000")).wordHex)
        }
    }
}
