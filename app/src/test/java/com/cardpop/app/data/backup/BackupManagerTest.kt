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

package com.cardpop.app.data.backup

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
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
class BackupManagerTest {

    private lateinit var fixture: BackupFixture

    @Before
    fun setUp() {
        fixture = BackupFixture()
    }

    @After
    fun tearDown() = fixture.close()

    private fun useFolder(folder: String) = fixture.preferences.setSafTreeUri(fixture.uri(folder))

    private fun backUp() = runBlocking { fixture.manager.createBackup() }

    @Test
    fun `backup writes the file and records the time`() {
        fixture.setCards("one", "two")
        useFolder("a")
        val before = System.currentTimeMillis()

        backUp().getOrThrow()

        assertTrue(fixture.backupFile("a").readText().contains("\"two\""))
        assertTrue(fixture.preferences.getLastBackupTimestamp() >= before)
        assertNull(fixture.preferences.getLastBackupError())
    }

    @Test
    fun `failed backup records the error until one succeeds`() {
        fixture.setCards("one")
        useFolder("a")
        File(fixture.root, "a").deleteRecursively()

        assertTrue(backUp().isFailure)
        assertNotNull(fixture.preferences.getLastBackupError())
        assertEquals(0L, fixture.preferences.getLastBackupTimestamp())

        File(fixture.root, "a").mkdirs()
        backUp().getOrThrow()
        assertNull(fixture.preferences.getLastBackupError())
    }

    @Test
    fun `restore replaces all cards`() {
        fixture.setCards("one", "two")
        useFolder("a")
        backUp().getOrThrow()
        fixture.setCards("three")

        val result = runBlocking { fixture.manager.restoreBackup() }.getOrThrow()

        assertEquals(2, result.flashcardsRestored)
        assertEquals(listOf("one", "two"), fixture.cards())
    }

    @Test
    fun `restore that fails midway keeps the old cards and the old folder`() {
        fixture.setCards("one", "boom")
        useFolder("b")
        backUp().getOrThrow()
        fixture.setCards("mine")
        useFolder("a")
        fixture.failInsertOf("boom")

        val result = runBlocking { fixture.manager.restoreBackup(fixture.uri("b")) }

        assertTrue(result.isFailure)
        assertEquals(listOf("mine"), fixture.cards())
        assertEquals(fixture.uri("a"), fixture.preferences.getSafTreeUri())
    }

    @Test
    fun `restore from another folder switches to it`() {
        fixture.setCards("theirs")
        useFolder("b")
        backUp().getOrThrow()
        fixture.setCards("mine")
        useFolder("a")

        runBlocking { fixture.manager.restoreBackup(fixture.uri("b")) }.getOrThrow()

        assertEquals(listOf("theirs"), fixture.cards())
        assertEquals(fixture.uri("b"), fixture.preferences.getSafTreeUri())
    }

    @Test
    fun `unreadable backup is reported as such and not restored`() {
        fixture.setCards("mine")
        useFolder("a")
        fixture.backupFile("a").writeText("not json")

        val info = runBlocking { fixture.manager.getBackupInfo() }

        assertTrue(info.exists)
        assertFalse(info.readable)
        assertTrue(runBlocking { fixture.manager.restoreBackup() }.isFailure)
        assertEquals(listOf("mine"), fixture.cards())
    }

    @Test
    fun `shared backup is backup json without a folder`() {
        fixture.setCards("one")

        val file = runBlocking { fixture.manager.createShareableBackup() }.getOrThrow()

        assertEquals("backup.json", file.name)
        assertTrue(file.readText().contains("\"one\""))
    }

    @Test
    fun `shared backup with pictures unpacks into a restorable folder`() {
        val picture = File(fixture.context.filesDir, "question_1.jpg").apply { writeText("picture") }
        fixture.setCards("one", image = picture.absolutePath)

        val file = runBlocking { fixture.manager.createShareableBackup() }.getOrThrow()

        assertEquals("zip", file.extension)
        ZipFile(file).use { zip ->
            for (entry in zip.entries()) {
                val target = File(fixture.root, "b/${entry.name}")
                target.parentFile!!.mkdirs()
                zip.getInputStream(entry).use { target.outputStream().use(it::copyTo) }
            }
        }
        fixture.setCards("other")
        runBlocking { fixture.manager.restoreBackup(fixture.uri("b")) }.getOrThrow()

        val restored = runBlocking { fixture.database.flashcardDao().getAllFlashcardsForStatistics() }
        assertEquals(listOf("one"), restored.map { it.question })
        assertEquals("picture", File(restored.single().questionImagePath!!).readText())
    }
}
