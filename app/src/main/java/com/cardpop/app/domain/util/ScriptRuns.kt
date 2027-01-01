/*
 * Copyright (C) 2027 CardPop contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.cardpop.app.domain.util

/** Splits one line of a card front into its Chinese parts and the rest. */
object ScriptRuns {

    data class Run(val text: String, val chinese: Boolean)

    /**
     * Spaces and punctuation belong to the run before them, opening brackets and quotes to the
     * run after them. A line with nothing but those counts as Chinese.
     */
    fun of(line: String): List<Run> {
        val runs = mutableListOf<Run>()
        // Opening or leading characters that wait for the run they belong to.
        val waiting = StringBuilder()
        var start = 0
        while (start < line.length) {
            val codePoint = line.codePointAt(start)
            val part = line.substring(start, start + Character.charCount(codePoint))
            start += part.length
            val chinese = when {
                isChinese(codePoint) -> true
                Character.isLetterOrDigit(codePoint) -> false
                else -> null
            }
            if (chinese != null) {
                val text = waiting.toString() + part
                waiting.clear()
                if (runs.lastOrNull()?.chinese == chinese) runs.append(text)
                else runs.add(Run(text, chinese))
            } else if (waiting.isNotEmpty() || runs.isEmpty() || opens(codePoint)) {
                waiting.append(part)
            } else {
                runs.append(part)
            }
        }
        if (waiting.isNotEmpty()) {
            if (runs.isEmpty()) runs.add(Run(waiting.toString(), true))
            else runs.append(waiting.toString())
        }
        return runs
    }

    /** Whether [text] has anything that is not set as Chinese. */
    fun hasOther(text: String): Boolean = text.lines().any { line -> of(line).any { !it.chinese } }

    private fun MutableList<Run>.append(text: String) {
        this[lastIndex] = last().let { it.copy(text = it.text + text) }
    }

    private fun opens(codePoint: Int): Boolean =
        Character.getType(codePoint).toByte().let {
            it == Character.START_PUNCTUATION || it == Character.INITIAL_QUOTE_PUNCTUATION
        }

    private fun isChinese(codePoint: Int): Boolean = when (codePoint) {
        in 0x3000..0x30FF, // CJK punctuation and kana
        in 0xFF00..0xFFEF -> true // full-width forms, the gap ＿ among them
        else -> when (Character.UnicodeScript.of(codePoint)) {
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
            Character.UnicodeScript.BOPOMOFO -> true
            else -> false
        }
    }
}
