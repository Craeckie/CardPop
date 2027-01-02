package com.cardpop.app.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.cardpop.app.presentation.screen.ImportShareActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Which share and "open with" requests the manifest offers CardPop for. */
@RunWith(RobolectricTestRunner::class)
class ShareTargetTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val tableTypes = listOf(
        "text/csv", "text/comma-separated-values", "application/csv",
        "text/tab-separated-values", "application/vnd.ms-excel"
    )

    private fun offered(intent: Intent): Boolean = context.packageManager
        .queryIntentActivities(intent.setPackage(context.packageName), PackageManager.MATCH_DEFAULT_ONLY)
        .map { it.activityInfo.name } == listOf(ImportShareActivity::class.java.name)

    private fun send(type: String) = Intent(Intent.ACTION_SEND).setType(type)

    private fun view(type: String) = Intent(Intent.ACTION_VIEW)
        .setDataAndType(Uri.parse("content://com.example.files/1"), type)

    @Test
    fun `sharing is offered for tables and plain text`() {
        (tableTypes + "text/plain").forEach { assertEquals(it, true, offered(send(it))) }
        listOf("image/png", "application/zip", "text/html").forEach {
            assertEquals(it, false, offered(send(it)))
        }
    }

    @Test
    fun `open with is offered for tables only`() {
        tableTypes.forEach { assertEquals(it, true, offered(view(it))) }
        listOf("text/plain", "image/png").forEach { assertEquals(it, false, offered(view(it))) }
    }
}
