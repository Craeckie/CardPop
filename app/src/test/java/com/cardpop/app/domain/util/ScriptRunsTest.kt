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

import com.cardpop.app.domain.util.ScriptRuns.Run
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptRunsTest {

    private fun zh(text: String) = Run(text, true)
    private fun other(text: String) = Run(text, false)

    @Test
    fun `pure English is one run`() {
        val line = "Situation: you’re late, say sorry (politely)."
        assertEquals(listOf(other(line)), ScriptRuns.of(line))
    }

    @Test
    fun `pure Chinese is one run`() {
        assertEquals(listOf(zh("你怎么来了？")), ScriptRuns.of("你怎么来了？"))
    }

    @Test
    fun `a gap card with an English hint`() {
        assertEquals(
            listOf(other("Gap: "), zh("明天很冷，＿＿＿带帽子！ "), other("(don't forget)")),
            ScriptRuns.of("Gap: 明天很冷，＿＿＿带帽子！ (don't forget)")
        )
    }

    @Test
    fun `a gap of underscores goes with its sentence`() {
        assertEquals(listOf(zh("我是坐__去的")), ScriptRuns.of("我是坐__去的"))
        assertEquals(listOf(other("I __ my keys.")), ScriptRuns.of("I __ my keys."))
        assertEquals(listOf(zh("__天很冷")), ScriptRuns.of("__天很冷"))
    }

    @Test
    fun `brackets and curly quotes stay with what they enclose`() {
        assertEquals(
            listOf(other("say “hello” "), zh("“你好” ")),
            ScriptRuns.of("say “hello” “你好” ")
        )
        assertEquals(listOf(zh("看 "), other("(to look)")), ScriptRuns.of("看 (to look)"))
    }

    @Test
    fun `digits and pinyin are not Chinese`() {
        assertEquals(listOf(zh("我有"), other("3"), zh("本书")), ScriptRuns.of("我有3本书"))
        assertEquals(listOf(other("kàn dǒng "), zh("看懂")), ScriptRuns.of("kàn dǒng 看懂"))
    }

    @Test
    fun `kana and full-width punctuation are Chinese`() {
        assertEquals(listOf(zh("コーヒー、ひと【つ】")), ScriptRuns.of("コーヒー、ひと【つ】"))
    }

    @Test
    fun `punctuation alone counts as Chinese`() {
        assertEquals(listOf(zh("...")), ScriptRuns.of("..."))
        assertEquals(emptyList<Run>(), ScriptRuns.of(""))
        assertFalse(ScriptRuns.hasOther("看懂\n\n？"))
        assertTrue(ScriptRuns.hasOther("看懂\nread"))
    }
}
