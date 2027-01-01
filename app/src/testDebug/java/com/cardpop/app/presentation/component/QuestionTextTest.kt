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

package com.cardpop.app.presentation.component

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A card front with a Chinese question font: two sizes in one text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h800dp-xhdpi")
class QuestionTextTest {

    @get:Rule
    val compose = createComposeRule()

    private fun layout(
        text: String,
        latinSize: Float?,
        shrinkToFit: Boolean = false,
        height: Int = 400
    ): TextLayoutResult {
        compose.setContent {
            QuestionText(text, TextStyle(), 28f, latinSize, shrinkToFit, Modifier.size(250.dp, height.dp))
        }
        val layouts = mutableListOf<TextLayoutResult>()
        // A paragraph replaces each line break.
        compose.onNodeWithText(text.substringBefore('\n'), substring = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    private fun TextLayoutResult.latinSizes() = layoutInput.text.spanStyles.map { it.item.fontSize.value }

    private fun TextLayoutResult.baseSize() = layoutInput.style.fontSize.value

    @Test
    fun `English is set at the latin size and Chinese at the question size`() {
        val result = layout("看懂 to understand", latinSize = 17f)

        assertEquals(28f, result.baseSize())
        assertEquals("to understand", result.layoutInput.text.spanStyles.single().let {
            result.layoutInput.text.text.substring(it.start, it.end)
        })
        assertEquals(listOf(17f), result.latinSizes())
    }

    @Test
    fun `an English line is not spaced like a Chinese one`() {
        val result = layout("看懂\nto understand", latinSize = 17f)

        val heights = result.layoutInput.text.paragraphStyles.map { it.item.lineHeight.value }
        assertEquals(28f * 24 / 17, heights[0], 0.01f)
        assertEquals(24f, heights[1], 0.01f)
    }

    @Test
    fun `without a Chinese font nothing is styled`() {
        val result = layout("看懂 to understand", latinSize = null)

        assertTrue(result.latinSizes().isEmpty())
        assertEquals(28f, result.baseSize())
    }

    @Test
    fun `a long front shrinks until it fits, English staying readable`() {
        val result = layout(
            "Situation: a colleague saw your holiday photos and wants to know how you " +
                "travelled there. Say that you took the train. 我是坐＿＿去的。",
            latinSize = 17f, shrinkToFit = true, height = 130
        )

        assertFalse("front is cut off", result.hasVisualOverflow)
        assertTrue(result.baseSize() < 28f)
        assertTrue(result.latinSizes().all { it >= 12f })
    }

    @Test
    fun `the latin size shrinks along and stops at its floor`() {
        assertEquals(17f, latinSizeAt(28f, 28f, 17f), 0.01f)
        assertEquals(14f, latinSizeAt(23.06f, 28f, 17f), 0.01f)
        assertEquals(12f, latinSizeAt(12f, 28f, 17f), 0.01f)
        // Never larger than the Chinese.
        assertEquals(17f, latinSizeAt(17f, 17f, 24f), 0.01f)
        assertEquals(10f, latinSizeAt(10f, 10f, 17f), 0.01f)
    }
}
