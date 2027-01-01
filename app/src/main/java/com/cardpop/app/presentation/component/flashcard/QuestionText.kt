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

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.cardpop.app.domain.util.ScriptRuns

/** The smallest size shrinking brings text to, unless the user's setting is smaller still. */
private const val MIN_SIZE = 12f

/**
 * The size of non-Chinese text next to Chinese text of [size] sp, which may have been shrunk
 * from [maxSize]: [latinSize] but never larger than the Chinese, and shrinking along with it.
 */
fun latinSizeAt(size: Float, maxSize: Float, latinSize: Float): Float {
    val largest = minOf(latinSize, maxSize)
    return maxOf(size * largest / maxSize, minOf(MIN_SIZE, largest, size))
}

/**
 * [text] for a Chinese question font: Chinese parts keep the surrounding style at [size] sp,
 * the rest is in the system font at [latinSize] sp. Each line has the line height of its
 * own size, [lineHeight] times it.
 */
fun byScript(text: String, size: Float, latinSize: Float, lineHeight: Float): AnnotatedString {
    // All Chinese: nothing to style.
    if (!ScriptRuns.hasOther(text)) return AnnotatedString(text)
    val latin = SpanStyle(fontFamily = FontFamily.Default, fontSize = latinSize.sp, letterSpacing = 0.sp)
    return buildAnnotatedString {
        text.lines().forEach { line ->
            // A paragraph replaces the line break; an empty one needs something to stand on.
            val runs = ScriptRuns.of(line).ifEmpty { listOf(ScriptRuns.Run(" ", false)) }
            val lineSize = if (runs.any { it.chinese }) size else latinSize
            withStyle(ParagraphStyle(lineHeight = (lineSize * lineHeight).sp)) {
                runs.forEach { run ->
                    if (run.chinese) append(run.text) else withStyle(latin) { append(run.text) }
                }
            }
        }
    }
}

/**
 * The front of a card. With [latinSize] set the question font is a Chinese one, and what is
 * not Chinese is set in the system font at that size.
 */
@Composable
fun QuestionText(
    text: String,
    style: TextStyle,
    size: Float,
    latinSize: Float?,
    /** Make a long front smaller instead of cutting it off. Needs a bounded height. */
    shrinkToFit: Boolean,
    modifier: Modifier = Modifier
) {
    val latin = latinSize?.takeIf { ScriptRuns.hasOther(text) }
    val merged = LocalTextStyle.current.merge(style)
    val lineHeight = 24f / 17f
    when {
        latin != null && shrinkToFit -> ShrinkingByScript(text, merged, size, latin, lineHeight, modifier)
        latin != null -> Text(
            text = byScript(text, size, latinSizeAt(size, size, latin), lineHeight),
            style = merged.copy(fontSize = size.sp),
            modifier = modifier.fillMaxWidth()
        )
        shrinkToFit -> ShrinkingText(text, style, size, modifier)
        else -> Text(
            text = text,
            style = merged.copy(fontSize = size.sp, lineHeight = (size * lineHeight).sp),
            modifier = modifier.fillMaxWidth()
        )
    }
}

/** Like [ShrinkingText], which can only scale one text, not two sizes with their own floors. */
@Composable
private fun ShrinkingByScript(
    text: String,
    style: TextStyle,
    maxSize: Float,
    latinSize: Float,
    lineHeight: Float,
    modifier: Modifier
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val space = Constraints(
            minWidth = constraints.maxWidth,
            maxWidth = constraints.maxWidth,
            maxHeight = constraints.maxHeight
        )
        val fitted = remember(text, style, maxSize, latinSize, space, measurer) {
            fun at(size: Float) =
                byScript(text, size, latinSizeAt(size, maxSize, latinSize), lineHeight) to
                    style.copy(fontSize = size.sp)

            var size = maxSize
            var candidate = at(size)
            while (size > MIN_SIZE &&
                measurer.measure(candidate.first, candidate.second, constraints = space).hasVisualOverflow
            ) {
                size = maxOf(size - 1f, MIN_SIZE)
                candidate = at(size)
            }
            candidate
        }
        Text(text = fitted.first, style = fitted.second, modifier = Modifier.fillMaxWidth())
    }
}
