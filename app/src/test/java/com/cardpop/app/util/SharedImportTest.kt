package com.cardpop.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SharedImportTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = Uri.parse("content://com.example.files/cards.csv")

    private fun send() = Intent(Intent.ACTION_SEND).setType("text/csv")
    private fun read(intent: Intent) = SharedImport.from(context, intent)

    @Test
    fun `a shared file wins over the text sent along with it`() {
        val intent = send().putExtra(Intent.EXTRA_STREAM, file).putExtra(Intent.EXTRA_TEXT, "my cards")

        assertEquals(SharedImport.File(file), read(intent))
    }

    @Test
    fun `shared text is taken as the content`() {
        val intent = send().putExtra(Intent.EXTRA_TEXT, "front,back\n你好,hello")

        assertEquals(SharedImport.Text("front,back\n你好,hello"), read(intent))
    }

    @Test
    fun `open with takes the intent data`() {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(file, "text/csv")

        assertEquals(SharedImport.File(file), read(intent))
    }

    @Test
    fun `file paths are refused`() {
        val path = Uri.parse("file:///data/data/com.cardpop.app/databases/cards")

        assertEquals(SharedImport.Unreadable, read(send().putExtra(Intent.EXTRA_STREAM, path)))
        assertEquals(SharedImport.Unreadable, read(Intent(Intent.ACTION_VIEW, path)))
    }

    @Test
    fun `files of the app's own provider are refused, with a user id too`() {
        val authority = "${context.packageName}.fileprovider"
        listOf(authority, "0@$authority").forEach {
            val own = Uri.parse("content://$it/backups/backup.json")

            assertEquals(it, SharedImport.Unreadable, read(send().putExtra(Intent.EXTRA_STREAM, own)))
        }
    }

    @Test
    fun `nothing to import`() {
        assertEquals(SharedImport.Unreadable, read(send()))
        assertEquals(SharedImport.Unreadable, read(send().putExtra(Intent.EXTRA_TEXT, "  \n")))
        assertEquals(SharedImport.Unreadable, read(Intent(Intent.ACTION_MAIN)))
    }
}
