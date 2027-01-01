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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.cardpop.app.R
import com.cardpop.app.data.entity.FlashcardEntity
import com.cardpop.app.data.model.FlashcardTheme
import com.cardpop.app.domain.model.SwipeDirection
import com.cardpop.app.domain.util.ChoiceOptions
import com.cardpop.app.domain.util.ScriptRuns

/** The pick step of one shown card with answer options. */
class ChoiceState(val card: ChoiceOptions) {
    val places: Map<SwipeDirection, String> = card.arrange()
    var picked by mutableStateOf<String?>(null)
}

/** Null for a card without options. A new order every time the card comes up. */
@Composable
fun rememberChoiceState(flashcard: FlashcardEntity): ChoiceState? =
    remember(flashcard.id, flashcard.question) {
        ChoiceOptions.parse(flashcard.question)
            // Options alone ask nothing, unless a picture does.
            ?.takeIf { it.text.isNotEmpty() || flashcard.questionImagePath != null }
            ?.let(::ChoiceState)
    }

/**
 * The popup height a card with options needs, so that a small popup still shows the front
 * and four options. A larger popup stays as the user sized it.
 */
const val CHOICE_MIN_HEIGHT_DP = 380f

/** A large question font would leave no room at the sides. */
private const val MAX_OPTION_FONT_SIZE = 22f

/** How options look: neutral before the pick, because rating colours come afterwards. */
private class OptionStyle(
    val theme: FlashcardTheme,
    val font: FontFamily,
    questionFontSize: Float,
    private val latinSize: Float?
) {
    val fontSize = minOf(questionFontSize, MAX_OPTION_FONT_SIZE)

    /** [option] as shown; with a Chinese question font, only its Chinese parts use that. */
    fun text(option: String): AnnotatedString =
        if (latinSize == null) AnnotatedString(option)
        else byScript(option, fontSize, latinSizeAt(fontSize, fontSize, latinSize), LINE_HEIGHT)

    /** Not set when [text] gives its lines their own. */
    fun lineHeight(option: String): TextUnit =
        if (latinSize != null && ScriptRuns.hasOther(option)) TextUnit.Unspecified
        else (fontSize * LINE_HEIGHT).sp
}

private const val LINE_HEIGHT = 1.3f

/** Text in the largest size up to [maxFontSize] that fits, so that nothing is cut off. */
@Composable
fun ShrinkingText(text: String, style: TextStyle, maxFontSize: Float, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        // Line height relative to whichever size is chosen.
        style = LocalTextStyle.current.merge(style).merge(TextStyle(lineHeight = (24f / 17f).em)),
        // The smallest size, unless the user's setting is smaller still.
        autoSize = TextAutoSize.StepBased(
            minFontSize = minOf(12f, maxFontSize).sp,
            maxFontSize = maxFontSize.sp,
            stepSize = 1.sp
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/** The option at the top edge, if there is one. */
@Composable
fun ChoiceTopOption(
    choice: ChoiceState,
    theme: FlashcardTheme,
    font: FontFamily,
    fontSize: Float,
    latinSize: Float?,
    onPick: (String) -> Unit
) {
    choice.places[SwipeDirection.UP]?.let { option ->
        Option(
            option, SwipeDirection.UP, OptionStyle(theme, font, fontSize, latinSize), onPick,
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp)
        )
    }
}

/** Below the front: the side options, "Show answer" for "I don't know", the bottom option. */
@Composable
fun ChoiceLowerOptions(
    choice: ChoiceState,
    theme: FlashcardTheme,
    font: FontFamily,
    fontSize: Float,
    latinSize: Float?,
    onPick: (String) -> Unit,
    onShowAnswer: () -> Unit
) {
    val style = OptionStyle(theme, font, fontSize, latinSize)
    val left = choice.places[SwipeDirection.LEFT]
    val right = choice.places[SwipeDirection.RIGHT]
    val down = choice.places[SwipeDirection.DOWN]
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (left != null || right != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    left?.let { Option(it, SwipeDirection.LEFT, style, onPick) }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    right?.let { Option(it, SwipeDirection.RIGHT, style, onPick) }
                }
            }
        }

        Button(
            onClick = onShowAnswer,
            colors = FlashcardColors.getShowAnswerButtonColors(theme = theme),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier
                .padding(top = 4.dp, bottom = if (down == null) 8.dp else 0.dp)
                .height(34.dp)
        ) {
            Text(
                text = stringResource(R.string.flashcard_show_answer),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }

        if (down != null) {
            Option(
                down, SwipeDirection.DOWN, style, onPick,
                // The bottom padding keeps it clear of the resize corner.
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 16.dp)
            )
        }
    }
}

@Composable
private fun Option(
    text: String,
    direction: SwipeDirection,
    style: OptionStyle,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = FlashcardColors.getQuestionTextColor(style.theme)
    Surface(
        onClick = { onPick(text) },
        color = ink.copy(alpha = 0.08f),
        contentColor = ink,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ink.copy(alpha = 0.45f)),
        modifier = modifier.testTag("choice-${direction.name}")
    ) {
        Row(
            modifier = Modifier.heightIn(min = 36.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (direction != SwipeDirection.RIGHT) Arrow(direction.icon())
            Text(
                text = style.text(text),
                fontFamily = style.font,
                fontSize = style.fontSize.sp,
                lineHeight = style.lineHeight(text),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false).padding(horizontal = 6.dp)
            )
            if (direction == SwipeDirection.RIGHT) Arrow(direction.icon())
        }
    }
}

@Composable
private fun Arrow(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
}

/** The neutral wash while pulling towards an option. */
@Composable
fun ChoiceTintOverlay(choice: ChoiceState, state: SwipeState) {
    val direction = state.direction ?: return
    val option = choice.places[direction] ?: return
    SwipeTint(direction, state.fraction, Color(0xFF455A64), option)
}

/** After the pick: the right option, and the picked one if it was wrong. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceResult(
    choice: ChoiceState,
    theme: FlashcardTheme,
    font: FontFamily,
    fontSize: Float,
    latinSize: Float?
) {
    val style = OptionStyle(theme, font, fontSize, latinSize)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Verdict(
            choice.card.correct, Icons.Default.Check, stringResource(R.string.choice_correct),
            RatingColors.good, style, Modifier.testTag("choice-correct")
        )
        choice.picked?.takeIf { it != choice.card.correct }?.let { wrong ->
            Verdict(
                wrong, Icons.Default.Close, stringResource(R.string.choice_your_pick),
                RatingColors.again, style, Modifier.testTag("choice-wrong")
            )
        }
    }
}

@Composable
private fun Verdict(
    text: String,
    icon: ImageVector,
    description: String,
    color: Color,
    style: OptionStyle,
    modifier: Modifier
) {
    Surface(
        color = color,
        contentColor = Color.White,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = description, modifier = Modifier.size(18.dp))
            Text(
                text = style.text(text),
                fontFamily = style.font,
                fontSize = style.fontSize.sp,
                lineHeight = style.lineHeight(text),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}
