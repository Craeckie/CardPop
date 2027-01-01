package com.cardpop.app.presentation.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.cardpop.app.data.entity.FlashcardEntity
import com.cardpop.app.data.source.FlashcardUiPreferences
import com.cardpop.app.domain.model.FlashcardRating
import com.cardpop.app.domain.model.SwipeDirection
import com.cardpop.app.domain.model.SwipeDirection.DOWN
import com.cardpop.app.domain.model.SwipeDirection.LEFT
import com.cardpop.app.domain.model.SwipeDirection.RIGHT
import com.cardpop.app.domain.model.SwipeDirection.UP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The overlay card with answer options: pick first, then rate. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h800dp-xhdpi")
class ChoiceCardTest {

    @get:Rule
    val compose = createComposeRule()

    private val ratings = mutableListOf<FlashcardRating>()

    private val two = "I ___ my keys.\n[lost | have lost]"
    private val four = "Which one?\n[a | b | c | d]"
    private val sentences =
        "Which is right?\n[I have lost my keys. | I am losing my keys. ]"

    private fun show(
        question: String,
        swipeToRate: Boolean = true,
        width: Int = 360,
        height: Int = 420,
        fontSize: Float = 17f
    ) {
        compose.setContent {
            Box(Modifier.size(width.dp, height.dp)) {
                FlashcardContainer(
                    flashcard = FlashcardEntity(id = 1, categoryId = 1, question = question, answer = "the back"),
                    category = null,
                    uiState = FlashcardUiPreferences.FlashcardUiState(0, 0, 720, 840),
                    onPositionChange = { _, _ -> },
                    onSizeChange = { _, _ -> },
                    onRating = { ratings += it },
                    onClose = { },
                    swipeToRateEnabled = swipeToRate,
                    questionFontSize = fontSize
                )
            }
        }
    }

    private fun pull(direction: SwipeDirection, distance: Int = 150) {
        compose.onRoot().performTouchInput {
            val length = distance.dp.toPx()
            val delta = when (direction) {
                LEFT -> Offset(-length, 0f)
                RIGHT -> Offset(length, 0f)
                UP -> Offset(0f, -length)
                DOWN -> Offset(0f, length)
            }
            val start = Offset(180.dp.toPx(), 210.dp.toPx())
            swipe(start, start + delta)
        }
        compose.waitForIdle()
    }

    /** The option standing towards [direction]. */
    private fun optionAt(direction: SwipeDirection): String =
        compose.onNodeWithTag("choice-${direction.name}").fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text)!!.single().text

    private fun places(): List<SwipeDirection> = SwipeDirection.entries.filter {
        compose.onAllNodesWithTag("choice-${it.name}").fetchSemanticsNodes().isNotEmpty()
    }

    private fun assertPicked(option: String, correct: String) {
        compose.onNodeWithText("the back").assertIsDisplayed()
        compose.onNodeWithTag("choice-correct", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(correct).assertIsDisplayed()
        val wrong = compose.onAllNodesWithTag("choice-wrong", useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(if (option == correct) 0 else 1, wrong.size)
        if (option != correct) compose.onNodeWithText(option).assertIsDisplayed()
    }

    @Test
    fun `two short options stand left and right and a swipe picks the one there`() {
        show(two)
        compose.onNodeWithText("I ___ my keys.").assertIsDisplayed()
        compose.onNodeWithText("the back").assertDoesNotExist()
        assertEquals(listOf(LEFT, RIGHT), places())
        val picked = optionAt(LEFT)

        pull(LEFT)

        assertPicked(picked, "lost")
        assertEquals(emptyList<FlashcardRating>(), ratings)
    }

    @Test
    fun `a swipe to the right picks the other one`() {
        show(two)
        val picked = optionAt(RIGHT)

        pull(RIGHT)

        assertPicked(picked, "lost")
    }

    @Test
    fun `the next swipe rates, exactly once`() {
        show(two)
        pull(LEFT)

        pull(UP)

        assertEquals(listOf(FlashcardRating.GOOD), ratings)
    }

    @Test
    fun `with four options the second swipe rates too`() {
        show(four)
        assertEquals(listOf(LEFT, RIGHT, UP, DOWN), places())
        val picked = optionAt(UP)

        pull(UP)
        assertPicked(picked, "a")
        assertEquals(emptyList<FlashcardRating>(), ratings)

        pull(LEFT)
        assertEquals(listOf(FlashcardRating.WRONG), ratings)
    }

    @Test
    fun `sentences stand at the top and bottom`() {
        show(sentences)
        assertEquals(listOf(UP, DOWN), places())
        val picked = optionAt(DOWN)

        pull(LEFT)
        compose.onNodeWithText("the back").assertDoesNotExist()

        pull(DOWN)
        assertPicked(picked, "I have lost my keys.")
    }

    @Test
    fun `a swipe that is too short or towards no option does nothing`() {
        show(two)

        pull(LEFT, distance = 60)
        pull(UP)
        pull(DOWN)

        compose.onNodeWithText("the back").assertDoesNotExist()
        assertEquals(listOf(LEFT, RIGHT), places())
    }

    @Test
    fun `with rating buttons a swipe still picks and the buttons rate`() {
        show(two, swipeToRate = false)
        pull(LEFT)
        pull(LEFT)
        assertEquals(emptyList<FlashcardRating>(), ratings)

        compose.onNodeWithText("Again").performClick()

        assertEquals(listOf(FlashcardRating.WRONG), ratings)
    }

    @Test
    fun `tapping an option picks it`() {
        show(two)

        compose.onNodeWithText("have lost").performClick()

        assertPicked("have lost", "lost")
        assertEquals(emptyList<FlashcardRating>(), ratings)
    }

    @Test
    fun `show answer tells the right option without a pick`() {
        show(two)

        compose.onNodeWithText("Show Answer").performClick()

        assertPicked("lost", "lost")
        compose.onNodeWithContentDescription("Your pick", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(emptyList<FlashcardRating>(), ratings)
    }

    @Test
    fun `a card without options behaves as before`() {
        show("看懂")
        assertEquals(emptyList<SwipeDirection>(), places())

        pull(LEFT)
        compose.onNodeWithText("the back").assertDoesNotExist()
        assertEquals(emptyList<FlashcardRating>(), ratings)

        compose.onNodeWithText("Show Answer").performClick()
        pull(RIGHT)
        assertEquals(listOf(FlashcardRating.EASY), ratings)
    }

    private fun assertNotCut(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, substring = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse("front is cut off", layouts.single().hasVisualOverflow)
    }

    private fun assertWhollyVisible(node: SemanticsNodeInteraction) {
        val semantics = node.fetchSemanticsNode()
        assertEquals(semantics.size.height.toFloat(), semantics.boundsInRoot.height, 1f)
    }

    /** The smallest popup such a card gets, with a large question font. */
    private fun assertFits(options: String) {
        val front = "Situation: A colleague saw your holiday photos and wants to know " +
            "how you travelled there. Say that you took the train.\n我是坐＿＿去的。"
        show("$front\n[$options]", width = 250, height = CHOICE_MIN_HEIGHT_DP.toInt(), fontSize = 29f)

        assertNotCut("Situation")
        places().forEach { assertWhollyVisible(compose.onNodeWithTag("choice-${it.name}")) }
        assertWhollyVisible(compose.onNodeWithText("Show Answer"))
    }

    @Test
    fun `two options and a long front fit the smallest popup`() = assertFits("lost | have lost")

    @Test
    fun `four options and a long front fit the smallest popup`() =
        assertFits("看得懂 | 听得懂 | 买得到 | 买不了")

    @Test
    fun `sentences and a long front fit the smallest popup`() =
        assertFits("你怎么来了？ | 你是怎么来的？")

    @Test
    fun `the smallest question font setting still works`() {
        show(two, fontSize = 10f)

        compose.onNodeWithText("I ___ my keys.").assertIsDisplayed()
        pull(LEFT)
        compose.onNodeWithText("the back").assertIsDisplayed()
    }
}
