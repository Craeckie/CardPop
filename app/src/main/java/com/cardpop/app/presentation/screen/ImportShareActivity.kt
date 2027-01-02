/*
 * Copyright (C) 2026 FloFla Dev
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

package com.cardpop.app.presentation.screen

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import com.cardpop.app.data.repository.SettingsRepository
import com.cardpop.app.presentation.theme.AppContent
import com.cardpop.app.util.SharedImport
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The import preview for content sent by another app. Back and Done finish the activity,
 * which returns to the sender.
 *
 * Separate from [MainActivity], so the temporary read permission on the shared file belongs
 * to the activity that reads it, and the app's own navigation stays as it was.
 */
@AndroidEntryPoint
class ImportShareActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsManager: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = SharedImport.from(this, intent)

        setContent {
            AppContent(settingsManager) {
                CsvImportScreen(onNavigateBack = ::finish, sharedImport = shared)
            }
        }
    }
}
