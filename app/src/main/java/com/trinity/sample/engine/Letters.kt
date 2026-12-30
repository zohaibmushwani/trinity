package com.trinity.sample.engine

import android.icu.lang.UCharacter
import android.icu.text.BreakIterator

/** Questions about the letters of a title that have to be right in every language. */
internal object Letters {
    private const val JOINER = '\u200D'
    /** Signs of the older symbol blocks that are coloured pictures by themselves. */
    private val PictureSigns = "⌚⌛⏩⏪⏫⏬⏰⏳◽◾☔☕♈♉♊♋♌♍♎♏♐♑♒♓♿⚓⚡⚪⚫⚽⚾⛄⛅⛎⛔⛪⛲⛳⛵⛺⛽✅✊✋✨❌❎❓❔❕❗➕➖➗➰➿⬛⬜⭐⭕".toSet()

    /** Arabic, Urdu and other scripts whose letters change shape beside each other. */
    fun isJoined(char: Char) = char in '\u0600'..'\u08FF' || char in '\uFB50'..'\uFDFF' || char in '\uFE70'..'\uFEFC'

    fun hasJoined(text: CharSequence) = text.any(::isJoined)

    /**
     * How much of [text] shows when [count] of it should: never half an emoji, never a letter
     * without its accent, and joined scripts come word by word.
     */
    fun visibleEnd(text: String, count: Int): Int {
        if (count <= 0) return 0
        if (count >= text.length) return text.length
        val letters = BreakIterator.getCharacterInstance().apply { setText(text) }
        var end = if (letters.isBoundary(count)) count else letters.preceding(count).coerceAtLeast(0)
        // Older phones do not know every emoji that is made of several.
        while (end > 0 && (text[end - 1] == JOINER || text[end] == JOINER || isAddition(text, end))) end = letters.preceding(end).coerceAtLeast(0)
        if (end in 1 until text.length && !text[end].isWhitespace() && !text[end - 1].isWhitespace()) {
            var start = end
            while (start > 0 && !text[start - 1].isWhitespace()) start--
            var stop = end
            while (stop < text.length && !text[stop].isWhitespace()) stop++
            if (hasJoined(text.substring(start, stop))) end = start
        }
        return end
    }

    private fun isAddition(text: String, at: Int): Boolean {
        val code = text.codePointAt(at)
        return code in 0xFE00..0xFE0F || code in 0x1F3FB..0x1F3FF || code == 0x20E3 || code in 0xE0020..0xE007F
    }

    /** The place of word [index], counted from 0, or null. */
    fun word(text: CharSequence, index: Int): IntRange? = if (index < 0) null else Regex("\\S+").findAll(text).elementAtOrNull(index)?.range

    /** Pieces that a line can end after. Their widest one decides how large a title can be. */
    fun unbreakable(text: String): List<String> {
        val lines = BreakIterator.getLineInstance().apply { setText(text) }
        return buildList {
            var from = 0
            while (true) {
                val to = lines.next().takeIf { it != BreakIterator.DONE } ?: break
                text.substring(from, to).trimEnd().takeIf { it.isNotEmpty() }?.let(::add)
                from = to
            }
        }
    }

    /** Where the emoji are. They have their own colours, so edges and shadows leave them alone. */
    fun emoji(text: String): List<IntRange> {
        if (text.none { it >= '\u2000' }) return emptyList()
        val letters = BreakIterator.getCharacterInstance().apply { setText(text) }
        return buildList {
            var from = 0
            while (true) {
                val to = letters.next().takeIf { it != BreakIterator.DONE } ?: break
                val first = text.codePointAt(from)
                val isPicture = first in 0x1F000..0x1FAFF || '\uFE0F' in text.substring(from, to) || first < 0x10000 && first.toChar() in PictureSigns
                if (isPicture) add(from until to)
                from = to
            }
        }
    }

    /** The place in the capitals of [text] that belongs to [index] in [text]; "ß" becomes two letters. */
    fun inCapitals(text: String, index: Int): Int = if (index >= text.length) Int.MAX_VALUE else capitals(text.substring(0, index.coerceAtLeast(0))).length

    fun capitals(text: String): String = UCharacter.toUpperCase(text)
}
