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

package com.cardpop.app.presentation.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cardpop.app.R
import com.cardpop.app.data.backup.BackupInfo
import com.cardpop.app.data.repository.BackupRepository
import com.cardpop.app.data.source.BackupPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** State and actions of the backup section in the app settings. */
@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupRepository: BackupRepository,
    private val backupPreferences: BackupPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    fun refresh() {
        // A running action reloads itself; a second reader could finish after it with old data.
        if (_uiState.value.isBusy) return
        viewModelScope.launch { loadStatus() }
    }

    /**
     * Switches to the folder picked by the user. If it already holds a backup, nothing
     * changes until [restorePendingFolder] or [overwritePendingFolder] is chosen: the next
     * automatic backup would overwrite that file.
     */
    fun selectFolder(treeUri: String) = runExclusive {
        val backup = backupRepository.getBackupInfo(treeUri)
        if (backup.exists) {
            val pending = PendingFolder(treeUri, folderName(treeUri), backup)
            _uiState.update { it.copy(pendingFolder = pending) }
        } else {
            switchFolderAndBackUp(treeUri)
        }
    }

    fun restorePendingFolder() = withPendingFolder { restoreFrom(it.uri) }

    fun overwritePendingFolder() = withPendingFolder { switchFolderAndBackUp(it.uri) }

    fun cancelPendingFolder() {
        _uiState.update { it.copy(pendingFolder = null) }
    }

    fun backUpNow() = runExclusive { backUp() }

    fun restore() = runExclusive { restoreFrom(null) }

    fun shareBackup() = runExclusive {
        backupRepository.createShareableBackup().fold(
            onSuccess = { file -> _uiState.update { it.copy(shareFile = file) } },
            onFailure = { showMessage(R.string.backup_share_failed, it.message) }
        )
    }

    fun onMessageShown() {
        _uiState.update { it.copy(message = null) }
    }

    fun onShareStarted() {
        _uiState.update { it.copy(shareFile = null) }
    }

    /** Runs [action] unless another one is still busy, then reloads the status. */
    private fun runExclusive(action: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                action()
                loadStatus()
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun withPendingFolder(action: suspend (PendingFolder) -> Unit) {
        val pending = _uiState.value.pendingFolder ?: return
        cancelPendingFolder()
        runExclusive { action(pending) }
    }

    private suspend fun switchFolderAndBackUp(treeUri: String) {
        backupPreferences.setSafTreeUri(treeUri)
        backUp()
    }

    private suspend fun backUp() {
        backupRepository.createBackup().fold(
            onSuccess = { showMessage(R.string.backup_saved) },
            onFailure = { showMessage(R.string.backup_failed, it.message) }
        )
    }

    private suspend fun restoreFrom(treeUri: String?) {
        backupRepository.restoreBackup(treeUri).fold(
            onSuccess = { showMessage(R.string.backup_restored, it.flashcardsRestored) },
            onFailure = { showMessage(R.string.backup_restore_failed, it.message) }
        )
    }

    private fun showMessage(@StringRes text: Int, detail: Any? = null) {
        _uiState.update { it.copy(message = BackupMessage(text, detail)) }
    }

    private suspend fun loadStatus() {
        val treeUri = backupPreferences.getSafTreeUri()
        val backup = treeUri?.let { backupRepository.getBackupInfo(it) }?.takeIf { it.readable }
        val name = treeUri?.let { folderName(it) }
        // Nothing recorded yet (older app version, or just restored): the file's own date.
        val lastBackupAt = backupPreferences.getLastBackupTimestamp().takeIf { it > 0 }
            ?: backup?.updatedAt ?: 0L
        _uiState.update {
            it.copy(
                folderName = name,
                lastBackupAt = lastBackupAt,
                lastError = backupPreferences.getLastBackupError(),
                backup = backup
            )
        }
    }

    private suspend fun folderName(treeUri: String): String = withContext(Dispatchers.IO) {
        val uri = Uri.parse(treeUri)
        val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        if (id != null && uri.authority == "com.android.externalstorage.documents") {
            // "primary:Documents/Cards" → "Documents/Cards", and it survives a deleted folder.
            id.substringAfter(':').ifEmpty { id }
        } else {
            DocumentFile.fromTreeUri(context, uri)?.name ?: id ?: treeUri
        }
    }
}

data class BackupUiState(
    /** Null if no folder is selected. */
    val folderName: String? = null,
    /** 0 if there is no backup yet. */
    val lastBackupAt: Long = 0,
    val lastError: String? = null,
    /** The backup in the selected folder, null if there is none that can be read. */
    val backup: BackupInfo? = null,
    val isBusy: Boolean = false,
    /** A picked folder that already has a backup, waiting for the user's decision. */
    val pendingFolder: PendingFolder? = null,
    val message: BackupMessage? = null,
    /** A freshly written backup to hand to the share sheet. */
    val shareFile: File? = null
)

data class PendingFolder(val uri: String, val name: String, val backup: BackupInfo)

data class BackupMessage(@StringRes val text: Int, val detail: Any? = null)
