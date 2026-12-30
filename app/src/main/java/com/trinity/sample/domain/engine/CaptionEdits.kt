package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.domain.engine.TimelineEditor.MIN_ITEM_MS
import java.util.UUID
import kotlin.math.roundToInt

/** Every change of the caption list, as pure functions. The list stays in order of start. */
object CaptionEdits {
    const val NEW_LINE_MS = 2800L
    /** The last line that was tapped in stays this long if nobody taps its end. */
    private const val TAPPED_LAST_MS = 6000L
    /** Two taps closer than this are one tap of a nervous finger. */
    const val TAP_GAP_MS = 150L

    data class Added(val captions: List<CaptionItem>, val line: CaptionItem)
    /** [cut] is the number of lines that would have started after the video. */
    data class Imported(val captions: List<CaptionItem>, val added: Int, val cut: Int)

    private val Space = Regex("\\s+")

    private fun List<CaptionItem>.inOrder() = sortedBy { it.startMs }

    /** The line on screen at [atMs]; of two that overlap, the later one. */
    fun at(captions: List<CaptionItem>, atMs: Long): CaptionItem? = captions.inOrder().lastOrNull { atMs >= it.startMs && atMs < it.endMs }

    /** A new line at the playhead. Where a line is already, the new one follows it. [totalMs] is 0 without a video. */
    fun add(captions: List<CaptionItem>, atMs: Long, totalMs: Long, text: String = "", id: String = newId()): Added {
        val videoEnd = if (totalMs > 0) totalMs else Long.MAX_VALUE
        val free = at(captions, atMs)?.endMs ?: atMs
        val start = free.coerceIn(0L, (videoEnd - 1000L).coerceAtLeast(0L))
        val next = captions.filter { it.startMs >= start + MIN_ITEM_MS }.minOfOrNull { it.startMs } ?: Long.MAX_VALUE
        val end = minOf(start + NEW_LINE_MS, next, videoEnd).coerceAtLeast(start + MIN_ITEM_MS)
        val line = CaptionItem(id = id, text = text.trim(), startMs = start, endMs = end)
        return Added((captions + line).inOrder(), line)
    }

    fun setText(captions: List<CaptionItem>, id: String, text: String): List<CaptionItem> =
        captions.map { if (it.id == id) it.copy(text = text) else it }

    /** The words of both parts when a line is cut, [share] of the way through its time. One word stays in both. */
    fun divide(text: String, share: Float): Pair<String, String> {
        val starts = Regex("\\S+").findAll(text).map { it.range.first }.toList()
        if (starts.size < 2) return text to text
        val first = (starts.size * share).roundToInt().coerceIn(1, starts.size - 1)
        return text.substring(0, starts[first]).trim() to text.substring(starts[first]).trim()
    }

    /**
     * Cuts a line where the cursor is. The time is cut at the playhead if that lies in the line,
     * and otherwise in proportion to the letters. Unchanged if the cursor leaves one part empty
     * or the line is too short to cut.
     */
    fun split(captions: List<CaptionItem>, id: String, cursor: Int, playheadMs: Long, newId: String = newId()): List<CaptionItem> {
        val line = captions.find { it.id == id } ?: return captions
        val at = cursor.coerceIn(0, line.text.length)
        val first = line.text.substring(0, at).trim()
        val second = line.text.substring(at).trim()
        val room = line.startMs + MIN_ITEM_MS..line.endMs - MIN_ITEM_MS
        if (first.isEmpty() || second.isEmpty() || room.isEmpty()) return captions
        val cut = if (playheadMs in room) playheadMs
        else (line.startMs + (line.endMs - line.startMs) * first.length / (first.length + second.length)).coerceIn(room)
        return captions.flatMap {
            if (it.id != id) listOf(it)
            else listOf(it.copy(text = first, endMs = cut), it.copy(id = newId, text = second, startMs = cut))
        }.inOrder()
    }

    /** Makes one line of this one and the one after it. */
    fun join(captions: List<CaptionItem>, id: String): List<CaptionItem> {
        val ordered = captions.inOrder()
        val index = ordered.indexOfFirst { it.id == id }
        val line = ordered.getOrNull(index) ?: return captions
        val next = ordered.getOrNull(index + 1) ?: return captions
        val joined = line.copy(
            text = listOf(line.text.trim(), next.text.trim()).filter { it.isNotEmpty() }.joinToString(" "),
            endMs = maxOf(line.endMs, next.endMs)
        )
        return ordered.filterNot { it.id == next.id }.map { if (it.id == id) joined else it }
    }

    /** Moves the start or the end. Past the other edge the whole line moves and keeps its length. */
    fun setEdge(captions: List<CaptionItem>, id: String, edge: TrimEdge, toMs: Long, totalMs: Long): List<CaptionItem> = captions.map {
        if (it.id != id) return@map it
        val length = it.endMs - it.startMs
        val videoEnd = if (totalMs > 0) maxOf(totalMs, it.endMs) else Long.MAX_VALUE
        if (edge == TrimEdge.START) {
            val start = toMs.coerceIn(0L, (videoEnd - MIN_ITEM_MS).coerceAtLeast(0L))
            val end = if (start <= it.endMs - MIN_ITEM_MS) it.endMs else minOf(start + maxOf(length, MIN_ITEM_MS), videoEnd)
            it.copy(startMs = start, endMs = end)
        } else {
            val end = toMs.coerceIn(MIN_ITEM_MS, videoEnd)
            val start = if (end >= it.startMs + MIN_ITEM_MS) it.startMs else (end - maxOf(length, MIN_ITEM_MS)).coerceAtLeast(0L)
            it.copy(startMs = start, endMs = end)
        }
    }.inOrder()

    /** Lines from a file, at the times in the file. Lines after the end of the video are left out. */
    fun imported(
        existing: List<CaptionItem>, lines: List<CaptionFiles.Line>, totalMs: Long, replace: Boolean, id: () -> String = ::newId
    ): Imported {
        val fitting = lines.filter { totalMs <= 0 || it.startMs < totalMs }.map {
            val end = if (totalMs > 0) minOf(it.endMs, totalMs) else it.endMs
            CaptionItem(id = id(), text = it.text, startMs = it.startMs, endMs = end)
        }
        // Nothing fits, so there is nothing to put in the place of the old lines.
        if (fitting.isEmpty()) return Imported(existing, 0, lines.size)
        val kept = if (replace) emptyList() else existing
        return Imported((kept + fitting).inOrder(), fitting.size, lines.size - fitting.size)
    }

    /** The lines of a pasted text that have words. */
    fun pastedLines(text: String): List<String> = text.lines().map { it.trim().replace(Space, " ") }.filter { it.isNotEmpty() }

    /** Tap n starts line n and ends the one before; one tap more ends the last line. */
    fun tapped(lines: List<String>, tapsMs: List<Long>, totalMs: Long, id: () -> String = ::newId): List<CaptionItem> =
        lines.zip(tapsMs).mapIndexed { i, (words, start) ->
            val videoEnd = if (totalMs > 0) totalMs else Long.MAX_VALUE
            val end = tapsMs.getOrNull(i + 1) ?: minOf(start + TAPPED_LAST_MS, videoEnd)
            CaptionItem(id = id(), text = words, startMs = start, endMs = end.coerceAtLeast(start + MIN_ITEM_MS))
        }

    private fun newId() = UUID.randomUUID().toString()
}
