package com.cardpop.app.domain.util

import com.cardpop.app.domain.model.SwipeDirection.DOWN
import com.cardpop.app.domain.model.SwipeDirection.LEFT
import com.cardpop.app.domain.model.SwipeDirection.RIGHT
import com.cardpop.app.domain.model.SwipeDirection.UP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChoiceOptionsTest {

    private val long = listOf("I did not buy it yesterday.", "I cannot buy it yesterday.", "I was not buying it then.")

    @Test
    fun `reads the last line as options, right one first`() {
        val choice = ChoiceOptions.parse("I ___ my keys.\n[lost | have lost]")!!
        assertEquals("I ___ my keys.", choice.text)
        assertEquals(listOf("lost", "have lost"), choice.options)
        assertEquals("lost", choice.correct)
    }

    @Test
    fun `accepts the brackets and bar of a Chinese keyboard`() {
        val choice = ChoiceOptions.parse("羊肉＿＿。\n【没买到｜买不了】 \n\n")!!
        assertEquals("羊肉＿＿。", choice.text)
        assertEquals(listOf("没买到", "买不了"), choice.options)
    }

    @Test
    fun `keeps the other lines, also with Windows line endings`() {
        val choice = ChoiceOptions.parse("one\r\ntwo\r\n[a|b|c|d]\r\n")!!
        assertEquals("one\r\ntwo", choice.text)
        assertEquals(4, choice.options.size)
    }

    @Test
    fun `a front that is only options has no text`() {
        assertEquals("", ChoiceOptions.parse("[a | b]")!!.text)
    }

    @Test
    fun `anything else is a normal front`() {
        listOf(
            "看懂",
            "",
            "[sic]",
            "x\n[]",
            "x\n[a]",
            "x\n[a | b | c | d | e]",
            "x\n[a | ]",
            "x\n[a | a]",
            "x\n[a | b】",
            "x\n[a | b] or not",
            "x [a | b]",
            "[a | b]\nx"
        ).forEach { assertNull(it, ChoiceOptions.parse(it)) }
    }

    @Test
    fun `two short options stand left and right, on either side`() {
        val choice = ChoiceOptions.parse("x\n[没买到 | 买不了]")!!
        val seen = (0 until 50).map { choice.arrange(Random(it)) }
        seen.forEach { assertEquals(setOf(LEFT, RIGHT), it.keys) }
        assertEquals(setOf("没买到", "买不了"), seen.map { it[LEFT] }.toSet())
    }

    @Test
    fun `long options stand at the top and bottom`() {
        val choice = ChoiceOptions("x", long.take(2))
        repeat(20) { assertEquals(setOf(UP, DOWN), choice.arrange(Random(it)).keys) }
        val chinese = ChoiceOptions("x", listOf("我昨天没有买到羊肉", "短"))
        assertEquals(setOf(UP, DOWN), chinese.arrange(Random(1)).keys)
    }

    @Test
    fun `three and four options use the other axis too`() {
        repeat(20) { seed ->
            val three = ChoiceOptions("x", listOf("a", "b", "c")).arrange(Random(seed))
            assertEquals(3, three.size)
            assertTrue(three.keys.containsAll(listOf(LEFT, RIGHT)))
            val four = ChoiceOptions("x", listOf("a", "b", "c", "d")).arrange(Random(seed))
            assertEquals(setOf("a", "b", "c", "d"), four.values.toSet())
            assertEquals(4, four.size)
        }
    }

    @Test
    fun `a single long option goes to the top or the bottom, not always the same`() {
        val choice = ChoiceOptions("x", listOf("a very long answer indeed", "b", "c"))
        val places = (0 until 50).map { seed ->
            choice.arrange(Random(seed)).entries.first { it.value.startsWith("a very") }.key
        }
        assertEquals(setOf(UP, DOWN), places.toSet())
    }
}
