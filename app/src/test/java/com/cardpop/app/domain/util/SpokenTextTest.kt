package com.cardpop.app.domain.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenTextTest {

    @Test
    fun `a Chinese front is spoken as it is`() {
        assertEquals("看懂", SpokenText.of("看懂", "看得懂\nkàn dǒng"))
        assertEquals("你是怎么来的？", SpokenText.of("你是怎么来的？", "How did you get here?"))
    }

    @Test
    fun `a front with a gap gives the first Chinese line of the back`() {
        assertEquals("我们玩了五天。", SpokenText.of("我们玩＿＿五天。", "我们玩了五天。\nWǒmen wánle wǔ tiān."))
        assertEquals("上次", SpokenText.of("__我们吃了火锅", "shàngcì\n 上次 \n上次我们吃了火锅。"))
        assertEquals("上次", SpokenText.of("＿我们吃了火锅", "上次"))
    }

    @Test
    fun `a front without Chinese gives the Chinese of the back`() {
        assertEquals("好久没见！", SpokenText.of("Situation: greet a friend.", "好久没见！\nHǎojiǔ méi jiàn!"))
        assertEquals("看", SpokenText.of("", "看"))
    }

    @Test
    fun `without Chinese on the back the front stays`() {
        assertEquals("apple", SpokenText.of("apple", "Apfel"))
        assertEquals("a __ b", SpokenText.of("a __ b", "x"))
    }
}
