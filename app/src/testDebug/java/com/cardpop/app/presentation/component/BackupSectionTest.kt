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

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.cardpop.app.data.backup.BackupInfo
import com.cardpop.app.presentation.viewmodel.BackupUiState
import com.cardpop.app.presentation.viewmodel.PendingFolder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h800dp-xhdpi")
class BackupSectionTest {

    @get:Rule
    val compose = createComposeRule()

    private var restores = 0

    private val backup = BackupInfo(
        exists = true, readable = true, filePath = "", updatedAt = 1_800_000_000_000, flashcardCount = 12
    )

    private fun show(state: BackupUiState) {
        compose.setContent {
            BackupSettingsContent(state, {}, {}, {}, onRestore = { restores++ })
        }
    }

    @Test
    fun `without a folder only sharing and choosing one work`() {
        show(BackupUiState())

        compose.onNodeWithText("No folder selected").assertIsDisplayed()
        compose.onNodeWithText("Back up now").assertIsNotEnabled()
        compose.onNodeWithText("Restore").assertIsNotEnabled()
        compose.onNodeWithText("Share backup").assertIsEnabled()
        compose.onNodeWithText("Select Backup Folder").assertIsEnabled()
    }

    @Test
    fun `failure is shown and everything waits while busy`() {
        show(BackupUiState(folderName = "Cards", lastError = "disk full", backup = backup, isBusy = true))

        compose.onNodeWithText("Folder: Cards").assertIsDisplayed()
        compose.onNodeWithText("Last backup failed: disk full").assertIsDisplayed()
        listOf("Back up now", "Share backup", "Restore", "Change folder").forEach {
            compose.onNodeWithText(it).assertIsNotEnabled()
        }
    }

    @Test
    fun `restore asks first`() {
        show(BackupUiState(folderName = "Cards", lastBackupAt = backup.updatedAt, backup = backup))

        compose.onNodeWithText("Restore").performClick()
        compose.onNodeWithText("cards: 12", substring = true).assertIsDisplayed()
        assertEquals(0, restores)

        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Restore backup?").assertDoesNotExist()
        assertEquals(0, restores)
    }

    @Test
    fun `an unreadable backup can only be overwritten or left alone`() {
        compose.setContent {
            PendingFolderDialog(
                PendingFolder("uri", "Cards", BackupInfo(exists = true, filePath = "")), {}, {}, {}
            )
        }

        compose.onNodeWithText("Restore it").assertDoesNotExist()
        compose.onNodeWithText("Overwrite it").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
    }
}
