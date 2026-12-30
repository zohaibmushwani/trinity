package com.trinity.sample

import com.trinity.sample.domain.engine.CaptionFiles
import com.trinity.sample.domain.engine.CaptionFiles.Line
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class CaptionFilesTest {
    private fun lines(text: String) = CaptionFiles.parse(text).lines
    private fun read(text: String, charset: Charset = Charsets.UTF_8) = CaptionFiles.read(text.toByteArray(charset))
    private fun words(bytes: ByteArray) = (CaptionFiles.read(bytes) as CaptionFiles.Result.Read).lines.map { it.text }

    private val urdu = "آپ کیسے ہیں؟"
    private val arabic = "مرحبا بكم في القاهرة"

    private fun srt(vararg words: String) = words.mapIndexed { i, w -> "${i + 1}\n00:00:0${i + 1},000 --> 00:00:0${i + 2},000\n$w\n" }.joinToString("\n")

    @Test
    fun goodSrt() {
        val text = "1\n00:00:01,000 --> 00:00:02,500\nHello\nthere\n\n2\n01:02:03,004 --> 01:02:04,000\nSecond\n"
        assertEquals(listOf(Line(1000, 2500, "Hello\nthere"), Line(3_723_004, 3_724_000, "Second")), lines(text))
        assertEquals(0, CaptionFiles.parse(text).skipped)
    }

    @Test
    fun lineEndsAndByteOrderMark() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\nA\n\n2\n00:00:03,000 --> 00:00:04,000\nB\n"
        val expected = listOf(Line(1000, 2000, "A"), Line(3000, 4000, "B"))
        assertEquals(expected, lines(text.replace("\n", "\r\n")))
        assertEquals(expected, lines(text.replace("\n", "\r")))
        assertEquals(expected, lines("\uFEFF$text"))
    }

    @Test
    fun urduAndArabicInEveryEncoding() {
        val text = srt(urdu, arabic)
        assertEquals(listOf(urdu, arabic), words(text.toByteArray()))
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertEquals(listOf(urdu, arabic), words(bom + text.toByteArray()))
        assertEquals(listOf(urdu, arabic), words(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(listOf(urdu, arabic), words(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE)))
    }

    @Test
    fun oldArabicAndWesternFiles() {
        val windowsArabic = Charset.forName("windows-1256")
        val urduLetters = "پاکستان ٹھیک ہے"
        // Windows-1256 has no separate shapes for some Urdu letters; keep those it can write.
        val urduOld = urduLetters.filter { windowsArabic.newEncoder().canEncode(it) }
        assertEquals(listOf(arabic, urduOld), words(srt(arabic, urduOld).toByteArray(windowsArabic)))
        val western = listOf("Café déjà vu, señor", "Über alles schön", "à côté")
        assertEquals(western, words(srt(*western.toTypedArray()).toByteArray(Charset.forName("windows-1252"))))
    }

    @Test
    fun missingAndWrongNumbersAndDots() {
        val text = "00:00:01.000 --> 00:00:02.000\nNo number\n\n99\n00:00:03,5 --> 00:00:04,000\nWrong number\n7\n00:05 --> 00:06.250\nNo hours"
        assertEquals(listOf(Line(1000, 2000, "No number"), Line(3500, 4000, "Wrong number"), Line(5000, 6250, "No hours")), lines(text))
    }

    @Test
    fun blankLinesInsideAndNumbersAsWords() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\nFirst\n\nstill first\n\n2\n00:00:03,000 --> 00:00:04,000\n1999\n\n00:00:05,000 --> 00:00:06,000\nLast"
        assertEquals(listOf("First\nstill first", "1999", "Last"), lines(text).map { it.text })
    }

    @Test
    fun tagsAndPositionMarksAreRemoved() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\n{\\an8}<i>Up</i> <font color=\"#fff\">here</font> &amp; 3 < 4\n"
        assertEquals("Up here & 3 < 4", lines(text).single().text)
    }

    @Test
    fun webVtt() {
        val text = """WEBVTT - demo

NOTE this is not said

STYLE
::cue { color: red }

intro
00:01.000 --> 00:02.000 align:start position:0%
<v Ali>Salaam</v> <00:01.500>dost

NOTE
nor this

00:00:03.000 --> 00:00:04.000
Bye"""
        assertEquals(listOf(Line(1000, 2000, "Salaam dost"), Line(3000, 4000, "Bye")), lines(text))
    }

    @Test
    fun anArrowInSpeechIsNotATime() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\nGo home --> sleep\n"
        assertEquals("Go home --> sleep", lines(text).single().text)
    }

    @Test
    fun outOfOrderOverlapsAndBadLengths() {
        val text = "00:00:10,000 --> 00:00:12,000\nThird\n\n00:00:01,000 --> 00:00:05,000\nFirst\n\n" +
            "00:00:03,000 --> 00:00:03,000\nNo length\n\n00:00:08,000 --> 00:00:07,000\nBackwards"
        assertEquals(
            listOf(Line(1000, 3000, "First"), Line(3000, 6000, "No length"), Line(8000, 10_000, "Backwards"), Line(10_000, 12_000, "Third")),
            lines(text)
        )
    }

    @Test
    fun linesThatStartTogetherAreShownTogether() {
        val text = "00:00:01,000 --> 00:00:02,000\nOne\n\n00:00:01,000 --> 00:00:03,000\nTwo"
        assertEquals(listOf(Line(1000, 3000, "One\nTwo")), lines(text))
    }

    @Test
    fun damagedPartsAreSkippedAndCounted() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\nGood\n\n2\n00:0x:03,000 --> 00:00:04,000\nBad time\n\n3\n00:00:05,000 --> 00:00:06,000\n\n4\n00:00:07,000 --> 00:00:08,000\nAlso good"
        val read = CaptionFiles.parse(text)
        assertEquals(listOf("Good", "Also good"), read.lines.map { it.text })
        assertEquals(2, read.skipped)
    }

    @Test
    fun nothingUsableAndTooLarge() {
        assertEquals(CaptionFiles.Result.NothingUsable, read(""))
        assertEquals(CaptionFiles.Result.NothingUsable, read("Just a shopping list\nmilk"))
        assertEquals(CaptionFiles.Result.NothingUsable, CaptionFiles.read(ByteArray(5000) { (it * 31).toByte() }))
        assertEquals(CaptionFiles.Result.TooBig, CaptionFiles.read(ByteArray(CaptionFiles.MAX_BYTES + 1) { 'a'.code.toByte() }))
    }

    @Test
    fun lrc() {
        val text = "[ti:Song]\n[ar: Someone]\n[length:03:00]\n\n[00:05.00]$urdu\n[00:01.50][00:20.00]Chorus\n[00:09.123]<00:09.12>Word <00:09.50>times\n[00:30.00]End"
        assertEquals(
            listOf(
                Line(1500, 5000, "Chorus"), Line(5000, 9123, urdu), Line(9123, 15_123, "Word times"),
                Line(20_000, 26_000, "Chorus"), Line(30_000, 34_000, "End")
            ),
            lines(text)
        )
        assertEquals(0, CaptionFiles.parse(text).skipped)
    }

    @Test
    fun lrcOffsetEmptyLinesAndWordEnd() {
        val text = "[offset:+500]\n[00:00.20]Early\n[00:02.00]Sung\n[00:03.00]\n[00:10.00]<00:10.00>Ends <00:11.00>here<00:12.00>"
        assertEquals(listOf(Line(0, 1500, "Early"), Line(1500, 2500, "Sung"), Line(9500, 11_500, "Ends here")), lines(text))
        assertEquals(listOf(Line(2000, 6000, "Later")), lines("[offset:-1000]\n[00:01.00]Later"))
    }

    @Test
    fun damagedLrcLinesAreCounted() {
        val read = CaptionFiles.parse("[00:01.00]Good\n[0x:02]broken\nno time at all\n[00:03.00]Fine")
        assertEquals(listOf("Good", "Fine"), read.lines.map { it.text })
        assertEquals(2, read.skipped)
    }

    @Test
    fun writingSrtAndReadingItBack() {
        val written = listOf(Line(3_723_004, 3_725_000, arabic), Line(1000, 2500, "$urdu\n\nsecond row"), Line(5000, 6000, "  "))
        val text = CaptionFiles.writeSrt(written)
        assertTrue(text.startsWith("1\n00:00:01,000 --> 00:00:02,500\n$urdu\nsecond row\n"))
        assertEquals(listOf(Line(1000, 2500, "$urdu\nsecond row"), Line(3_723_004, 3_725_000, arabic)), lines(text))
    }
}
