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
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.navigation.compose.rememberNavController
import com.cardpop.app.data.repository.SettingsRepository
import com.cardpop.app.presentation.theme.AppContent
import com.cardpop.app.presentation.navigation.AppNavigation
import com.cardpop.app.service.MorningReminderScheduler
import com.cardpop.app.util.PermissionHelper
import com.cardpop.app.util.PermissionLauncher
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    
    // Permission handler for all permission-related functionality
    lateinit var permissionHandler: PermissionLauncher

    @Inject
    lateinit var settingsManager: SettingsRepository
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize permission handler
        permissionHandler = PermissionLauncher(this)

        if (!PermissionHelper(this).hasNotificationPermission()) {
            permissionHandler.requestNotificationPermission()
        }

        MorningReminderScheduler.schedule(this)
        
        setContent {
            AppContent(settingsManager) {
                val navController = rememberNavController()
                
                // Use extracted navigation component
                AppNavigation(
                    navController = navController,
                    onRequestOverlayPermission = { permissionHandler.requestOverlayPermission() }
                )
            }
        }
    }
}

// UI Components moved to separate file: MainScreenComponents.kt
// This follows Single Responsibility Principle and promotes reusability
// Components include:
// - ModernHeaderSection
// - StatusDashboard
// - ModernActionCard
// - ResponsiveActionCard
// - ResponsiveSettingsCard
// - NextFlashcardCountdownCard
