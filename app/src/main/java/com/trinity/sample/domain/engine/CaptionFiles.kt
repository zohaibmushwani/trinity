package com.trinity.sample.domain.engine

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

/**
 * Reads SRT, WebVTT and LRC files and writes SRT. Files from the web are often damaged, so what
 * can be understood is kept and the rest is counted.
 */
object CaptionFiles {
    const val MAX_BYTES = 2 * 1024 * 1024

    data class Line(val startMs: Long, val endMs: Long, val text: String)

    sealed interface Result {
        /** [skipped] is the number of damaged parts that were left out. */
        data class Read(val lines: List<Line>, val skipped: Int) : Result
        data object TooBig : Result
        data object NothingUsable : Result
    }

    /** The length of a line whose own end is missing or wrong. */
    private const val SENSIBLE_MS = 3000L
    private const val LAST_LRC_MS = 4000L
    private const val LONGEST_LRC_MS = 6000L
    /** Lines that start closer together than this are shown together. */
    private const val TOGETHER_MS = 100L

    fun read(bytes: ByteArray): Result {
        if (bytes.size > MAX_BYTES) return Result.TooBig
        val read = parse(decode(bytes))
        return if (read.lines.isEmpty()) Result.NothingUsable else read
    }

    fun parse(text: String): Result.Read {
        val rows = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').split('\n')
        return if (rows.any { isTimingRow(it) }) parseCues(rows) else parseLrc(rows)
    }

    // --- Letters ---

    fun decode(bytes: ByteArray): String {
        fun starts(vararg mark: Int) = bytes.size >= mark.size && mark.indices.all { bytes[it] == mark[it].toByte() }
        return when {
            starts(0xEF, 0xBB, 0xBF) -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            starts(0xFF, 0xFE) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            starts(0xFE, 0xFF) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> strictUtf8(bytes) ?: String(bytes, legacy(if (looksArabic(bytes)) "windows-1256" else "windows-1252"))
        }
    }

    private fun strictUtf8(bytes: ByteArray): String? = try {
        Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: CharacterCodingException) {
        null
    }

    private fun legacy(name: String): Charset = if (Charset.isSupported(name)) Charset.forName(name) else Charsets.ISO_8859_1

    /** Arabic and Urdu words are high bytes side by side; Western accents stand alone between plain letters. */
    private fun looksArabic(bytes: ByteArray): Boolean {
        fun isHigh(i: Int) = i in bytes.indices && (bytes[i].toInt() and 0xFF) >= 0x80
        var letters = 0
        var together = 0
        bytes.indices.forEach { i ->
            if ((bytes[i].toInt() and 0xFF) < 0xC0) return@forEach
            letters++
            if (isHigh(i - 1) || isHigh(i + 1)) together++
        }
        return letters > 0 && together * 10 > letters * 6
    }

    // --- SRT and WebVTT ---

    private val Timing = Regex("""^\s*((?:\d{1,3}\s*:\s*)?\d{1,3}\s*:\s*\d{1,2}(?:\s*[,.]\s*\d{1,3})?)\s*-+>\s*((?:\d{1,3}\s*:\s*)?\d{1,3}\s*:\s*\d{1,2}(?:\s*[,.]\s*\d{1,3})?)(?:\s.*)?$""")
    private val Clock = Regex("""\d\s*:\s*\d""")

    /** An arrow in ordinary speech is not a time line. */
    private fun isTimingRow(row: String) = "-->" in row && (Clock.containsMatchIn(row) || row.trim().firstOrNull()?.isDigit() == true)

    private fun parseCues(rows: List<String>): Result.Read {
        val isVtt = rows.firstOrNull { it.isNotBlank() }?.trim()?.startsWith("WEBVTT") == true
        val timings = rows.indices.filter { isTimingRow(rows[it]) }
        var skipped = 0
        val lines = mutableListOf<Line>()
        timings.forEachIndexed { n, at ->
            val next = timings.getOrNull(n + 1)
            var body = rows.subList(at + 1, next ?: rows.size)
            if (isVtt) {
                // Notes and styles between cues are not words of the video.
                val note = body.indices.firstOrNull { i ->
                    (i == 0 || body[i - 1].isBlank()) && body[i].trim().substringBefore(' ') in listOf("NOTE", "STYLE", "REGION")
                }
                if (note != null) body = body.subList(0, note)
            }
            // The row just before a time line is the number or name of that cue.
            val last = body.lastOrNull()?.trim().orEmpty()
            val isName = isVtt && body.size >= 2 && body[body.size - 2].isBlank()
            if (next != null && last.isNotEmpty() && (last.all { it.isDigit() } || isName)) body = body.dropLast(1)
            val match = Timing.find(rows[at])
            val words = body.map(::clean).filter { it.isNotEmpty() }.joinToString("\n")
            val start = match?.let { millis(it.groupValues[1]) }
            if (start == null || words.isEmpty()) skipped++
            else lines += Line(start, millis(match.groupValues[2]) ?: start, words)
        }
        return Result.Read(tidy(lines), skipped)
    }

    /** "1:02:03,450", "02:03.4" or "02:03". */
    private fun millis(stamp: String): Long? {
        val clean = stamp.filterNot { it.isWhitespace() }.replace(',', '.')
        val parts = clean.substringBefore('.').split(':').map { it.toLongOrNull() ?: return null }
        val seconds = parts.fold(0L) { total, part -> total * 60 + part }
        return seconds * 1000 + fraction(clean.substringAfter('.', ""))
    }

    /** ".5" is half a second, ".05" five hundredths. */
    private fun fraction(digits: String): Long = digits.padEnd(3, '0').take(3).toLongOrNull() ?: 0L

    private val Tags = Regex("""</?[a-zA-Z][^<>]*>|<\d[\d:.,]*>|\{\\[^}]*\}""")
    private val Entities = listOf("&lt;" to "<", "&gt;" to ">", "&nbsp;" to " ", "&lrm;" to "\u200E", "&rlm;" to "\u200F", "&amp;" to "&")

    private fun clean(row: String): String =
        Entities.fold(row.replace(Tags, "")) { text, (name, letter) -> text.replace(name, letter) }.trim()

    // --- LRC ---

    private val Stamp = Regex("""\[\s*(\d{1,3}):(\d{1,2})(?:[.:,](\d{1,3}))?\s*]""")
    private val WordStamp = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:,](\d{1,3}))?>""")
    private val Offset = Regex("""^\[\s*offset\s*:\s*([+-]?\d{1,9})\s*]""", RegexOption.IGNORE_CASE)
    private val Metadata = Regex("""^\[\s*[a-zA-Z#][^\]]*:.*]$""")

    private fun MatchResult.stampMs() = groupValues[1].toLong() * 60_000 + groupValues[2].toLong() * 1000 + fraction(groupValues[3])

    private class Sung(val startMs: Long, val endMs: Long?, val text: String)

    private fun parseLrc(rows: List<String>): Result.Read {
        var skipped = 0
        var offset = 0L
        val sung = mutableListOf<Sung>()
        rows.forEach { row ->
            var rest = row.trim()
            if (rest.isEmpty()) return@forEach
            Offset.find(rest)?.let {
                offset = it.groupValues[1].toLong()
                return@forEach
            }
            val starts = mutableListOf<Long>()
            while (true) {
                val stamp = Stamp.find(rest)?.takeIf { it.range.first == 0 } ?: break
                starts += stamp.stampMs()
                rest = rest.substring(stamp.range.last + 1).trimStart()
            }
            if (starts.isEmpty()) {
                if (!Metadata.matches(rest)) skipped++
                return@forEach
            }
            // A word time after the last word says where the line ends.
            val end = WordStamp.findAll(rest).lastOrNull()?.takeIf { rest.endsWith(it.value) }?.stampMs()
            val words = clean(rest.replace(WordStamp, "")).replace(Regex("\\s+"), " ")
            starts.forEach { sung += Sung(it, end?.takeIf { _ -> starts.size == 1 }, words) }
        }
        // A positive offset shows the words sooner. A time without words only ends the line before it.
        val ordered = sung.sortedBy { it.startMs }
        val lines = ordered.mapIndexedNotNull { i, line ->
            if (line.text.isEmpty()) return@mapIndexedNotNull null
            val next = ordered.drop(i + 1).firstOrNull { it.startMs - line.startMs >= TOGETHER_MS }
            val end = line.endMs?.takeIf { it > line.startMs }
                ?: next?.let { minOf(it.startMs, line.startMs + LONGEST_LRC_MS) }
                ?: (line.startMs + LAST_LRC_MS)
            val start = (line.startMs - offset).coerceAtLeast(0L)
            Line(start, (end - offset).coerceAtLeast(0L), line.text)
        }
        return Result.Read(tidy(lines), skipped)
    }

    /** In order, every line long enough to see, and none running into the next. */
    private fun tidy(lines: List<Line>): List<Line> {
        val tidy = mutableListOf<Line>()
        lines.sortedBy { it.startMs }.forEach { line ->
            val fixed = if (line.endMs > line.startMs) line else line.copy(endMs = line.startMs + SENSIBLE_MS)
            val before = tidy.lastOrNull()
            when {
                before == null -> tidy += fixed
                fixed.startMs - before.startMs < TOGETHER_MS -> tidy[tidy.lastIndex] =
                    before.copy(endMs = maxOf(before.endMs, fixed.endMs), text = before.text + "\n" + fixed.text)
                else -> {
                    if (before.endMs > fixed.startMs) tidy[tidy.lastIndex] = before.copy(endMs = fixed.startMs)
                    tidy += fixed
                }
            }
        }
        return tidy
    }

    // --- Writing ---

    fun writeSrt(lines: List<Line>): String {
        fun stamp(ms: Long) = "%02d:%02d:%02d,%03d".format(Locale.US, ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60, ms % 1000)
        return lines.sortedBy { it.startMs }
            // An empty row would end the cue early for whoever reads the file.
            .map { it.copy(text = it.text.lines().filter(String::isNotBlank).joinToString("\n")) }
            .filter { it.text.isNotEmpty() }
            .mapIndexed { i, line -> "${i + 1}\n${stamp(line.startMs)} --> ${stamp(line.endMs)}\n${line.text}\n" }
            .joinToString("\n")
    }
}
