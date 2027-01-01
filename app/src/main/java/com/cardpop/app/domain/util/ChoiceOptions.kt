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

import com.cardpop.app.domain.model.SwipeDirection
import kotlin.random.Random

/**
 * A front that offers answers to choose from. Its last line is `[right | wrong]`: two to
 * four options, the right one first. The Chinese keyboard's `【right｜wrong】` works too.
 *
 * The options are part of the front's text, so import, export and backup need nothing new.
 */
data class ChoiceOptions(
    /** The front without the options line; empty if the front is nothing but options. */
    val text: String,
    /** As written on the card. */
    val options: List<String>
) {
    val correct: String get() = options.first()

    /**
     * A place on the card for each option, in random order, so that the direction cannot
     * be learned instead of the answer. Two short options stand left and right, long ones
     * at the top and bottom, where there is room for a sentence.
     */
    fun arrange(random: Random = Random.Default): Map<SwipeDirection, String> {
        val sides = listOf(SwipeDirection.LEFT, SwipeDirection.RIGHT).shuffled(random)
        val ends = listOf(SwipeDirection.UP, SwipeDirection.DOWN).shuffled(random)
        val anyLong = options.any(::isLong)
        val (first, second) = if (anyLong) ends to sides else sides to ends
        val places = (first + second).take(options.size)
        val longestFirst = options.shuffled(random).sortedByDescending(::isLong)
        return places.zip(longestFirst).toMap()
    }

    companion object {
        /** About what fits at a side: six Chinese characters or twelve Latin ones. */
        private const val SIDE_WIDTH = 12

        // A Chinese character counts twice.
        private fun isLong(option: String): Boolean =
            option.length + option.count { it.code >= 0x2E80 } > SIDE_WIDTH

        /** Null for every other front, including a malformed options line. */
        fun parse(front: String): ChoiceOptions? {
            val trimmed = front.trimEnd()
            val lineStart = trimmed.lastIndexOf('\n') + 1
            val line = trimmed.substring(lineStart).trim()
            val bracketed = line.length > 2 &&
                (line.first() == '[' && line.last() == ']' || line.first() == '【' && line.last() == '】')
            if (!bracketed) return null

            val options = line.substring(1, line.length - 1).split('|', '｜').map { it.trim() }
            val usable = options.size in 2..4 &&
                options.none { it.isEmpty() } &&
                options.distinct().size == options.size
            return if (usable) ChoiceOptions(trimmed.substring(0, lineStart).trim(), options) else null
        }
    }
}
