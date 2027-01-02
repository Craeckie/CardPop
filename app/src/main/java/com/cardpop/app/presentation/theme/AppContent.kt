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

package com.cardpop.app.presentation.theme

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.cardpop.app.data.model.AppTheme
import com.cardpop.app.data.repository.SettingsRepository

/** [content] in the theme chosen in the app, with system bars to match it (not the device theme). */
@Composable
fun ComponentActivity.AppContent(settings: SettingsRepository, content: @Composable () -> Unit) {
    val currentTheme by settings.appTheme.collectAsState()

    val isDarkTheme = when (currentTheme) {
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
        AppTheme.BLACK -> true
        AppTheme.SYSTEM -> isSystemInDarkTheme()
    }

    LaunchedEffect(isDarkTheme) {
        val style = SystemBarStyle.auto(
            lightScrim = android.graphics.Color.TRANSPARENT,
            darkScrim = android.graphics.Color.TRANSPARENT,
            detectDarkMode = { isDarkTheme }
        )
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    FloatingLearningTheme(appTheme = currentTheme, content = content)
}
