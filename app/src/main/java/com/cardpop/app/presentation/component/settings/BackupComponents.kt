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

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.cardpop.app.R
import com.cardpop.app.data.backup.BackupInfo
import com.cardpop.app.presentation.viewmodel.BackupUiState
import com.cardpop.app.presentation.viewmodel.BackupViewModel
import com.cardpop.app.presentation.viewmodel.PendingFolder
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Returns the action that opens the system folder picker for a new backup folder. */
@Composable
fun rememberBackupFolderPicker(onPicked: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            onPicked(uri.toString())
        }
    }
    return { launcher.launch(null) }
}

/** Shows the view model's messages and opens the share sheet. */
@Composable
fun BackupEffects(viewModel: BackupViewModel, state: BackupUiState) {
    val context = LocalContext.current
    LaunchedEffect(state.message) {
        state.message?.let { message ->
            val text = context.getString(message.text, message.detail)
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            viewModel.onMessageShown()
        }
    }
    LaunchedEffect(state.shareFile) {
        state.shareFile?.let { file ->
            shareBackupFile(context, file)
            viewModel.onShareStarted()
        }
    }
}

internal fun shareBackupFile(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = if (file.extension == "zip") "application/zip" else "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        // Lets the share sheet itself read the file too.
        clipData = ClipData.newRawUri(file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.backup_share)))
}

/** Folder, last result and the backup actions. */
@Composable
fun BackupSettingsContent(
    state: BackupUiState,
    onChangeFolder: () -> Unit,
    onBackUpNow: () -> Unit,
    onShare: () -> Unit,
    onRestore: () -> Unit
) {
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    val hasFolder = state.folderName != null
    val enabled = !state.isBusy

    Column {
        Text(
            text = state.folderName?.let { stringResource(R.string.backup_folder_label, it) }
                ?: stringResource(R.string.backup_no_folder),
            style = MaterialTheme.typography.bodyLarge
        )
        if (hasFolder) {
            Text(
                text = if (state.lastBackupAt > 0) {
                    stringResource(R.string.backup_last, formatBackupDate(state.lastBackupAt))
                } else {
                    stringResource(R.string.backup_last_never)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (hasFolder && state.lastError != null) {
            Text(
                text = stringResource(R.string.backup_last_failed, state.lastError),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (state.isBusy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        Button(onClick = onBackUpNow, enabled = enabled && hasFolder, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.backup_now))
        }
        OutlinedButton(onClick = onShare, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.backup_share))
        }
        OutlinedButton(
            onClick = { confirmRestore = true },
            enabled = enabled && state.backup != null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.backup_restore))
        }
        OutlinedButton(onClick = onChangeFolder, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(
                    if (hasFolder) R.string.backup_change_folder
                    else R.string.welcome_backup_button_select
                )
            )
        }
    }

    val backup = state.backup
    if (confirmRestore && backup != null) {
        ConfirmationDialog(
            title = stringResource(R.string.backup_restore_confirm_title),
            message = stringResource(
                R.string.backup_restore_confirm_message,
                formatBackupDate(backup.updatedAt),
                backup.flashcardCount
            ),
            confirmButtonText = stringResource(R.string.backup_restore),
            onConfirm = {
                confirmRestore = false
                onRestore()
            },
            onDismiss = { confirmRestore = false }
        )
    }
}

/** Asks what to do with the backup already in a newly picked folder. */
@Composable
fun PendingFolderDialog(
    pending: PendingFolder,
    onRestore: () -> Unit,
    onOverwrite: () -> Unit,
    onCancel: () -> Unit
) {
    val backup: BackupInfo = pending.backup
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.backup_folder_has_backup_title)) },
        text = {
            Text(
                if (backup.readable) {
                    stringResource(
                        R.string.backup_folder_has_backup_message,
                        formatBackupDate(backup.updatedAt),
                        backup.flashcardCount
                    )
                } else {
                    stringResource(R.string.backup_folder_unreadable)
                }
            )
        },
        confirmButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (backup.readable) {
                    Button(onClick = onRestore) { Text(stringResource(R.string.backup_restore_it)) }
                }
                TextButton(onClick = onOverwrite) { Text(stringResource(R.string.backup_overwrite_it)) }
                TextButton(onClick = onCancel) { Text(stringResource(R.string.dialog_cancel)) }
            }
        }
    )
}

@Composable
private fun formatBackupDate(timestamp: Long): String =
    DateFormat.getDateTimeInstance(
        DateFormat.MEDIUM,
        DateFormat.SHORT,
        LocalConfiguration.current.locales[0]
    ).format(Date(timestamp))
