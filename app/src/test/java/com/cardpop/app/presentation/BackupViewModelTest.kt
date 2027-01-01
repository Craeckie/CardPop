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

package com.cardpop.app.presentation

import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import com.cardpop.app.R
import com.cardpop.app.data.backup.BackupFixture
import com.cardpop.app.data.repository.BackupRepository
import com.cardpop.app.presentation.component.shareBackupFile
import com.cardpop.app.presentation.viewmodel.BackupViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BackupViewModelTest {

    private lateinit var fixture: BackupFixture
    private lateinit var viewModel: BackupViewModel
    private val state get() = viewModel.uiState.value

    @Before
    fun setUp() {
        fixture = BackupFixture()
        viewModel = BackupViewModel(fixture.context, BackupRepository(fixture.manager), fixture.preferences)
        // "b" holds someone's backup, "a" is the folder in use.
        fixture.setCards("theirs")
        fixture.preferences.setSafTreeUri(fixture.uri("b"))
        runBlocking { fixture.manager.createBackup() }.getOrThrow()
        fixture.setCards("mine")
        fixture.preferences.setSafTreeUri(fixture.uri("a"))
    }

    @After
    fun tearDown() = fixture.close()

    /** Runs the main looper until the action, which hops to IO threads, is through. */
    private fun await(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!done()) {
            check(System.currentTimeMillis() < deadline) { "timed out: $state" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private fun run(action: () -> Unit) {
        action()
        await { !state.isBusy }
    }

    private fun theirBackup() = fixture.backupFile("b").readText()

    @Test
    fun `picking a folder with a backup asks before changing anything`() {
        val original = theirBackup()

        run { viewModel.selectFolder(fixture.uri("b")) }

        assertEquals(1, state.pendingFolder?.backup?.flashcardCount)
        assertEquals(fixture.uri("a"), fixture.preferences.getSafTreeUri())

        viewModel.cancelPendingFolder()
        assertNull(state.pendingFolder)
        assertEquals(fixture.uri("a"), fixture.preferences.getSafTreeUri())
        assertEquals(original, theirBackup())
    }

    @Test
    fun `restore it takes over the folder's cards`() {
        run { viewModel.selectFolder(fixture.uri("b")) }
        run { viewModel.restorePendingFolder() }

        assertEquals(listOf("theirs"), fixture.cards())
        assertEquals(fixture.uri("b"), fixture.preferences.getSafTreeUri())
        assertEquals(R.string.backup_restored, state.message?.text)
        assertTrue(state.lastBackupAt > 0)
    }

    @Test
    fun `overwrite it keeps the cards and replaces the folder's backup`() {
        run { viewModel.selectFolder(fixture.uri("b")) }
        run { viewModel.overwritePendingFolder() }

        assertEquals(listOf("mine"), fixture.cards())
        assertEquals(fixture.uri("b"), fixture.preferences.getSafTreeUri())
        assertTrue(theirBackup().contains("\"mine\""))
        assertEquals(R.string.backup_saved, state.message?.text)
    }

    @Test
    fun `picking an empty folder backs up into it right away`() {
        fixture.root.resolve("c").mkdirs()

        run { viewModel.selectFolder(fixture.uri("c")) }

        assertNull(state.pendingFolder)
        assertTrue(fixture.backupFile("c").readText().contains("\"mine\""))
        assertNotNull(state.backup)
        assertNull(state.lastError)
        assertFalse(state.isBusy)
    }

    @Test
    fun `a deleted folder shows up as failed backup`() {
        fixture.root.resolve("a").deleteRecursively()

        run { viewModel.backUpNow() }

        assertEquals(R.string.backup_failed, state.message?.text)
        assertNotNull(state.lastError)
        assertNull(state.backup)
    }

    @Test
    fun `share hands a readable file to the share sheet`() {
        run { viewModel.shareBackup() }
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()

        shareBackupFile(activity, state.shareFile!!)

        val chooser = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals("application/json", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        @Suppress("DEPRECATION")
        val uri = send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
        val shared = activity.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
        assertTrue(shared.contains("\"mine\""))
    }
}
