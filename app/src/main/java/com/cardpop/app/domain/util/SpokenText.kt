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

/**
 * The text for 🔊 and the Pleco lookup: the front, unless it has a gap (＿＿ or __) or no
 * Chinese. Then the word to hear is on the back, in its first line with Chinese.
 */
object SpokenText {

    private val gap = Regex("＿|__")

    fun of(front: String, back: String): String {
        if (!gap.containsMatchIn(front) && front.hasHan()) return front
        return back.lineSequence().map { it.trim() }.firstOrNull { it.hasHan() } ?: front
    }

    private fun String.hasHan(): Boolean =
        codePoints().anyMatch { Character.UnicodeScript.of(it) == Character.UnicodeScript.HAN }
}
