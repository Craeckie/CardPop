package com.cardpop.app.presentation.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.cardpop.app.presentation.viewmodel.CategoryViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h800dp-xhdpi")
class ImportShareActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun send() = Intent(context, ImportShareActivity::class.java)
        .setAction(Intent.ACTION_SEND)
        .setType("text/csv")

    private fun sharedFile(content: String): Intent {
        val uri = Uri.parse("content://com.example.files/cards.csv")
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            ByteArrayInputStream(content.toByteArray())
        }
        return send().putExtra(Intent.EXTRA_STREAM, uri)
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `a shared file is previewed, imported and Done leaves`() {
        ActivityScenario.launch<ImportShareActivity>(sharedFile("front,back\nshared-q,shared-a\n")).use { scenario ->
            waitFor("Import 1 Flashcards")
            compose.onNodeWithText("shared-q").assertExists()

            // Not through the "New category" dialog: under Robolectric its focused text field
            // never lets the test clock idle. The screen selects the first category itself.
            scenario.onActivity { ViewModelProvider(it)[CategoryViewModel::class.java].createCategory("From a share") }
            waitFor("From a share")
            compose.onNodeWithText("Import 1 Flashcards").performClick()

            waitFor("Successfully imported 1 flashcards")
            compose.onNodeWithText("Done").performClick()
            scenario.onActivity { assertEquals(true, it.isFinishing) }
        }
    }

    @Test
    fun `shared text is previewed, also after the activity is recreated`() {
        val intent = send().setType("text/plain").putExtra(Intent.EXTRA_TEXT, "text-q\ttext-a")

        ActivityScenario.launch<ImportShareActivity>(intent).use { scenario ->
            waitFor("text-q")
            scenario.recreate()
            waitFor("text-q")
            compose.onNodeWithText("Import 1 Flashcards").assertIsDisplayed()
        }
    }

    @Test
    fun `unsupported content shows the error and Close leaves`() {
        val binary = "\u0000\u0001\u0002PK\u0000\u0000"

        ActivityScenario.launch<ImportShareActivity>(sharedFile(binary)).use { scenario ->
            waitFor("Import Error")
            compose.onNodeWithText("Close").performClick()
            scenario.onActivity { assertEquals(true, it.isFinishing) }
        }
    }

    @Test
    fun `a share without content says so`() {
        ActivityScenario.launch<ImportShareActivity>(send()).use {
            waitFor("Nothing to import was shared, or the file cannot be opened.")
        }
    }
}
