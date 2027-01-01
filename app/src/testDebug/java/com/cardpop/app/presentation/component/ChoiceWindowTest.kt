package com.cardpop.app.presentation.component

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.cardpop.app.data.source.FlashcardUiPreferences
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A card with answer options gets a popup it fits into, without changing the saved size. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h800dp-mdpi")
class ChoiceWindowTest {

    private val preferences =
        FlashcardUiPreferences(ApplicationProvider.getApplicationContext<Context>())

    private fun save(heightDp: Float) = preferences.savePercentSnapshot(
        FlashcardUiPreferences.PercentSnapshot(0f, 0.9f, 0.9f, heightDp / 800f, 1f)
    )

    @Test
    fun `a small popup is raised for the card and stays on the screen`() {
        save(240f)
        val small = preferences.getFlashcardUiState()
        val raised = preferences.getFlashcardUiState(CHOICE_MIN_HEIGHT_DP)

        assertEquals(240, small.height)
        assertEquals(380, raised.height)
        assertEquals(800 - 380, raised.positionY)
        assertEquals(240, preferences.getFlashcardUiState().height)
    }

    @Test
    fun `a larger popup stays as the user sized it`() {
        save(480f)
        assertEquals(480, preferences.getFlashcardUiState(CHOICE_MIN_HEIGHT_DP).height)
    }
}
