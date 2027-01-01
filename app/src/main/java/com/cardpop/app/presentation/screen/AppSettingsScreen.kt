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

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.cardpop.app.domain.fsrs.FsrsParameterParser
import com.cardpop.app.domain.usecase.RetentionData
import androidx.compose.ui.text.font.FontFamily
import kotlin.math.roundToInt
import kotlin.random.Random
import com.cardpop.app.data.model.AppTheme
import com.cardpop.app.data.repository.SettingsRepository
import com.cardpop.app.util.IntervalConstants
import com.cardpop.app.data.model.FlashcardFont
import com.cardpop.app.data.model.FlashcardTheme
import com.cardpop.app.data.model.Language
import com.cardpop.app.presentation.component.BackupEffects
import com.cardpop.app.presentation.component.BackupSettingsContent
import com.cardpop.app.presentation.component.BatteryOptimizationSettingItem
import com.cardpop.app.presentation.component.PendingFolderDialog
import com.cardpop.app.presentation.component.rememberBackupFolderPicker
import com.cardpop.app.presentation.component.DonationDialog
import com.cardpop.app.presentation.component.getHeaderContainerColor
import com.cardpop.app.presentation.component.getHeaderContentColor
import com.cardpop.app.presentation.component.welcome.LanguageSelectionDialog
import com.cardpop.app.presentation.viewmodel.AppSettingsViewModel
import com.cardpop.app.presentation.viewmodel.BackupViewModel
import androidx.compose.ui.res.stringResource
import com.cardpop.app.R

/**
 * Professional app settings screen following Material Design 3 principles.
 * Centralized place for app preferences and support options.
 * Follows DRY, KISS, and SOLID principles with clean architecture.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToBlocklist: () -> Unit
) {
    var showLanguageDialog by remember { mutableStateOf(false) }
    
    // Get ViewModel with SettingsRepository
    val viewModel: AppSettingsViewModel = hiltViewModel()
    val currentTheme by viewModel.appTheme.collectAsState()
    val currentFlashcardTheme by viewModel.flashcardTheme.collectAsState()
    val currentFlashcardFont by viewModel.flashcardFont.collectAsState()
    val customFontName by viewModel.customFontName.collectAsState()
    val currentLanguage: Language by viewModel.appLocale.collectAsState()

    val reviewLogMessage by viewModel.reviewLogMessage.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(reviewLogMessage) {
        reviewLogMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.clearReviewLogMessage()
        }
    }

    val fsrsParamsMessage by viewModel.fsrsParamsMessage.collectAsState()
    LaunchedEffect(fsrsParamsMessage) {
        fsrsParamsMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.clearFsrsParamsMessage()
        }
    }

    val fsrsParamImportMimeTypes = arrayOf("text/plain", "application/json", "text/*", "application/octet-stream")
    val fsrsParamImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importFsrsParameters(it) } }

    val reviewExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportReviewLog(it) } }

    val reviewImportMimeTypes = arrayOf(
        "text/csv", "text/comma-separated-values", "text/*", "application/octet-stream"
    )
    val reviewImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importReviewLog(it) } }

    val fontFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.setCustomFont(it) } }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }
    val currentTargetRetention by viewModel.targetRetention.collectAsState()
    val currentActualRetention by viewModel.actualRetention.collectAsState()
    val currentFsrsParameters by viewModel.fsrsParameters.collectAsState()
    val hasFsrsCustomParameters by viewModel.hasFsrsCustomParameters.collectAsState()
    val currentFlashcardOpacity by viewModel.flashcardOpacity.collectAsState()
    val swipeToRateEnabled by viewModel.swipeToRateEnabled.collectAsState()
    val currentQuestionFontSize by viewModel.questionFontSize.collectAsState()
    val currentAnswerFontSize by viewModel.answerFontSize.collectAsState()
    val currentSnoozeDuration by viewModel.snoozeDurationMinutes.collectAsState()
    val currentIntervalMinutes by viewModel.intervalMinutes.collectAsState()
    val newCardLimit by viewModel.newCardLimitPerDay.collectAsState()
    val newCardCutoffEnabled by viewModel.newCardCutoffEnabled.collectAsState()
    val newCardCutoffHour by viewModel.newCardCutoffHour.collectAsState()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsState()
    val hasOverlayPermission by viewModel.hasOverlayPermission.collectAsState()

    val backupViewModel: BackupViewModel = hiltViewModel()
    val backupState by backupViewModel.uiState.collectAsState()
    val pickBackupFolder = rememberBackupFolderPicker { backupViewModel.selectFolder(it) }
    BackupEffects(backupViewModel, backupState)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshActualRetention()
                viewModel.refreshPermissions()
                backupViewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_go_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = getHeaderContainerColor(),
                    titleContentColor = getHeaderContentColor(),
                    navigationIconContentColor = getHeaderContentColor()
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Language section - VERY TOP as requested
            item {
                AppSettingsSection(
                    title = stringResource(R.string.settings_language_title),
                    subtitle = stringResource(R.string.settings_language_subtitle)
                ) {
                    LanguageSettingItem(
                        currentLanguage = currentLanguage,
                        onClick = { showLanguageDialog = true }
                    )
                }
            }
            
            // Appearance section - SECOND section as requested
            item {
                AppSettingsSection(
                    title = stringResource(R.string.settings_appearance_title),
                    subtitle = stringResource(R.string.settings_appearance_subtitle)
                ) {
                    // App Theme subsection
                    Text(
                        text = stringResource(R.string.settings_appearance_app_theme),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    ThemeSelectionItem(
                        currentTheme = currentTheme,
                        onThemeSelected = { theme -> viewModel.setAppTheme(theme) }
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    // Flashcard Theme subsection
                    Text(
                        text = stringResource(R.string.settings_appearance_flashcard_theme),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    Text(
                        text = stringResource(R.string.settings_appearance_flashcard_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    FlashcardThemeSelectionItem(
                        currentTheme = currentFlashcardTheme,
                        onThemeSelected = { theme -> viewModel.setFlashcardTheme(theme) }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Flashcard Font subsection
                    Text(
                        text = stringResource(R.string.settings_appearance_flashcard_font),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Text(
                        text = stringResource(R.string.settings_appearance_flashcard_font_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    FlashcardFontPickerItem(
                        currentFont = currentFlashcardFont,
                        customFontName = customFontName,
                        onLoadFont = {
                            fontFileLauncher.launch(
                                arrayOf("font/ttf", "font/otf", "application/octet-stream")
                            )
                        },
                        onRemoveFont = { viewModel.removeCustomFont() }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Font Size subsection
                    Text(
                        text = stringResource(R.string.settings_appearance_font_size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    FlashcardFontSizeSettingItem(
                        questionFontSize = currentQuestionFontSize,
                        answerFontSize = currentAnswerFontSize,
                        onQuestionFontSizeChange = { viewModel.setQuestionFontSize(it) },
                        onAnswerFontSizeChange = { viewModel.setAnswerFontSize(it) }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Flashcard Transparency subsection
                    Text(
                        text = stringResource(R.string.settings_appearance_flashcard_opacity),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    FlashcardOpacitySettingItem(
                        opacity = currentFlashcardOpacity,
                        onOpacityChange = { viewModel.setFlashcardOpacity(it) }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Swipe-to-rate subsection
                    Text(
                        text = stringResource(R.string.settings_swipe_to_rate_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    SwipeToRateSettingItem(
                        enabled = swipeToRateEnabled,
                        onToggle = { viewModel.setSwipeToRateEnabled(it) }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    FilledTonalButton(
                        onClick = { viewModel.showSingleFlashcardNow() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_test_popup_title),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.settings_test_popup_description),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Permissions section
            item {
                AppSettingsSection(
                    title = stringResource(R.string.settings_permissions_title),
                    subtitle = stringResource(R.string.settings_permissions_subtitle)
                ) {
                    BatteryOptimizationSettingItem(viewModel = viewModel)

                    Spacer(modifier = Modifier.height(12.dp))

                    NotificationPermissionSettingItem(
                        hasPermission = hasNotificationPermission,
                        onRequestPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }

            // Scheduling section — exposes the FSRS target-retention knob
            item {
                AppSettingsSection(
                    title = stringResource(R.string.settings_scheduling_title),
                    subtitle = stringResource(R.string.settings_scheduling_subtitle)
                ) {
                    TargetRetentionSettingItem(
                        retention = currentTargetRetention,
                        actualRetention = currentActualRetention,
                        onRetentionChange = { viewModel.setTargetRetention(it) }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    NewCardLimitSettingItem(
                        limit = newCardLimit,
                        onLimitChange = { viewModel.setNewCardLimitPerDay(it) }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    NewCardCutoffSettingItem(
                        enabled = newCardCutoffEnabled,
                        hour = newCardCutoffHour,
                        onEnabledChange = { viewModel.setNewCardCutoffEnabled(it) },
                        onHourChange = { viewModel.setNewCardCutoffHour(it) }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    SupportSettingItem(
                        title = stringResource(R.string.review_export_title),
                        subtitle = stringResource(R.string.review_export_subtitle),
                        icon = Icons.Default.FileDownload,
                        onClick = { reviewExportLauncher.launch("cardpop_reviews.csv") }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    SupportSettingItem(
                        title = stringResource(R.string.review_import_title),
                        subtitle = stringResource(R.string.review_import_subtitle),
                        icon = Icons.Default.FileUpload,
                        onClick = { reviewImportLauncher.launch(reviewImportMimeTypes) }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    FsrsParametersSettingItem(
                        params = currentFsrsParameters,
                        isCustom = hasFsrsCustomParameters,
                        onPasteParams = { weights, retention ->
                            viewModel.applyFsrsParametersText(weights, retention)
                        },
                        onImportFromFile = {
                            fsrsParamImportLauncher.launch(fsrsParamImportMimeTypes)
                        },
                        onReset = { viewModel.resetFsrsParameters() }
                    )
                }
            }

            // Overlay behavior section — interval, snooze duration, app blocklist
            item {
                AppSettingsSection(
                    title = stringResource(R.string.settings_overlay_behavior_title),
                    subtitle = stringResource(R.string.settings_overlay_behavior_subtitle)
                ) {
                    IntervalSettingItem(
                        intervalMinutes = currentIntervalMinutes,
                        onIntervalChange = { viewModel.setIntervalMinutes(it) }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    SnoozeDurationSettingItem(
                        durationMinutes = currentSnoozeDuration,
                        onDurationChange = { viewModel.setSnoozeDurationMinutes(it) }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (hasOverlayPermission) {
                        SupportSettingItem(
                            title = stringResource(R.string.settings_blocklist_title),
                            subtitle = stringResource(R.string.settings_blocklist_subtitle),
                            icon = Icons.Default.Warning,
                            onClick = onNavigateToBlocklist
                        )
                    } else {
                        SupportSettingItem(
                            title = stringResource(R.string.settings_overlay_permission_title),
                            subtitle = stringResource(R.string.settings_overlay_permission_subtitle),
                            icon = Icons.Default.Warning,
                            onClick = { viewModel.requestOverlayPermission() }
                        )
                    }
                }
            }
            
            item {
                AppSettingsSection(
                    title = stringResource(R.string.settings_backup_title),
                    subtitle = stringResource(R.string.settings_backup_subtitle)
                ) {
                    BackupSettingsContent(
                        state = backupState,
                        onChangeFolder = pickBackupFolder,
                        onBackUpNow = { backupViewModel.backUpNow() },
                        onShare = { backupViewModel.shareBackup() },
                        onRestore = { backupViewModel.restore() }
                    )
                }
            }

            item {
                AppSettingsSection(
                    title = stringResource(R.string.settings_support_title),
                    subtitle = stringResource(R.string.settings_support_subtitle)
                ) {
                    ContactDeveloperItem(
                        title = stringResource(R.string.settings_support_contact_title),
                        subtitle = stringResource(R.string.settings_support_contact_subtitle)
                    )
                }
            }
            
            item {
                AppSettingsSection(
                    title = stringResource(R.string.settings_about_title),
                    subtitle = stringResource(R.string.settings_about_subtitle)
                ) {
                    AboutSettingItem(
                        title = stringResource(R.string.settings_about_app_title),
                        subtitle = stringResource(R.string.settings_about_app_subtitle),
                        icon = Icons.Default.Info
                    )
                    
                    AboutSettingItem(
                        title = stringResource(R.string.settings_about_creator_title),
                        subtitle = stringResource(R.string.settings_about_creator_subtitle),
                        icon = Icons.Default.Person
                    )
                    
                    AboutSettingItem(
                        title = stringResource(R.string.settings_about_version_title),
                        subtitle = getAppVersion(LocalContext.current),
                        icon = Icons.Default.Build
                    )
                }
            }
        }
    }

    backupState.pendingFolder?.let { pending ->
        PendingFolderDialog(
            pending = pending,
            onRestore = { backupViewModel.restorePendingFolder() },
            onOverwrite = { backupViewModel.overwritePendingFolder() },
            onCancel = { backupViewModel.cancelPendingFolder() }
        )
    }

    // Language Selection Dialog  
    if (showLanguageDialog) {
        LanguageSelectionDialog(
            currentLanguage = currentLanguage,
            onLanguageSelected = { selectedLanguage ->
                // Apply the language change through SettingsRepository
                viewModel.setAppLocale(selectedLanguage)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }
}

/**
 * Reusable settings section component.
 * Follows app's card-based design patterns.
 */
@Composable
private fun AppSettingsSection(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            content()
        }
    }
}

/**
 * Interactive setting item for support actions.
 * Matches app's modern button design.
 */
@Composable
private fun SupportSettingItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f)
            )
        }
    }
}

/**
 * Static information setting item.
 * For displaying app information without interaction.
 */
@Composable
private fun AboutSettingItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Interactive contact developer item.
 * Opens GitHub issues page when clicked.
 * Moved to Support section for better organization and user experience.
 */
@Composable
private fun ContactDeveloperItem(
    title: String,
    subtitle: String
) {
    val context = LocalContext.current
    val githubRepoUrl = "https://github.com/Craeckie/CardPop"

    Card(
        onClick = {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("$githubRepoUrl/issues")
            }
            try {
                context.startActivity(intent)
            } catch (e: Exception) {
                // Handle case where no browser is available
            }
        },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Build,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.6f)
            )
        }
    }
}

/**
 * Theme selection component for the Appearance section.
 * Provides radio button selection for Light, Dark, and System themes.
 * Follows Material Design 3 principles and app's design patterns.
 */
@Composable
fun ThemeSelectionItem(
    currentTheme: AppTheme,
    onThemeSelected: (AppTheme) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
    ) {
        AppTheme.values().forEach { theme ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = (theme == currentTheme),
                        onClick = { onThemeSelected(theme) },
                        role = Role.RadioButton
                    )
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = (theme == currentTheme),
                    onClick = null // handled by selectable modifier
                )
                
                Spacer(modifier = Modifier.width(16.dp))
                
                Column {
                    Text(
                        text = when (theme) {
                            AppTheme.LIGHT -> stringResource(R.string.theme_light_name)
                            AppTheme.DARK -> stringResource(R.string.theme_dark_name)
                            AppTheme.BLACK -> stringResource(R.string.theme_black_name)
                            AppTheme.SYSTEM -> stringResource(R.string.theme_system_name)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    
                    Text(
                        text = when (theme) {
                            AppTheme.LIGHT -> stringResource(R.string.theme_light_description)
                            AppTheme.DARK -> stringResource(R.string.theme_dark_description)
                            AppTheme.BLACK -> stringResource(R.string.theme_black_description)
                            AppTheme.SYSTEM -> stringResource(R.string.theme_system_description)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Flashcard theme selection component for the Appearance section.
 * Provides radio button selection for Default, Light, and Dark flashcard themes.
 * Follows Material Design 3 principles and app's design patterns.
 * CRITICAL: Flashcard theme is independent from both app and device theme.
 */
@Composable
fun FlashcardThemeSelectionItem(
    currentTheme: FlashcardTheme,
    onThemeSelected: (FlashcardTheme) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
    ) {
        FlashcardTheme.values().forEach { theme ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = (theme == currentTheme),
                        onClick = { onThemeSelected(theme) },
                        role = Role.RadioButton
                    )
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = (theme == currentTheme),
                    onClick = null // handled by selectable modifier
                )
                
                Spacer(modifier = Modifier.width(16.dp))
                
                Column {
                    Text(
                        text = when (theme) {
                            FlashcardTheme.DEFAULT -> stringResource(R.string.flashcard_theme_default_name)
                            FlashcardTheme.LIGHT -> stringResource(R.string.flashcard_theme_light_name)
                            FlashcardTheme.DARK -> stringResource(R.string.flashcard_theme_dark_name)
                            FlashcardTheme.BLACK -> stringResource(R.string.flashcard_theme_black_name)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    
                    Text(
                        text = when (theme) {
                            FlashcardTheme.DEFAULT -> stringResource(R.string.flashcard_theme_default_description)
                            FlashcardTheme.LIGHT -> stringResource(R.string.flashcard_theme_light_description)
                            FlashcardTheme.DARK -> stringResource(R.string.flashcard_theme_dark_description)
                            FlashcardTheme.BLACK -> stringResource(R.string.flashcard_theme_black_description)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun FlashcardFontPickerItem(
    currentFont: FlashcardFont,
    customFontName: String?,
    onLoadFont: () -> Unit,
    onRemoveFont: () -> Unit
) {
    val label = if (currentFont == FlashcardFont.CUSTOM && customFontName != null)
        customFontName
    else
        stringResource(R.string.flashcard_font_none)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )

        if (currentFont == FlashcardFont.CUSTOM) {
            TextButton(onClick = onRemoveFont) {
                Text(stringResource(R.string.flashcard_font_remove_button))
            }
        }

        OutlinedButton(onClick = onLoadFont) {
            Text(stringResource(R.string.flashcard_font_load_button))
        }
    }
}

/**
 * Language setting item component for the Language section.
 * Shows current language with flag and name, clickable to open language selection dialog.
 * Matches the app's modern setting item design.
 */
@Composable
private fun LanguageSettingItem(
    currentLanguage: Language,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flag emoji
            Text(
                text = currentLanguage.flagEmoji,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(end = 16.dp)
            )
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_language_current),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                
                Text(
                    text = currentLanguage.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
            )
        }
    }
}

/**
 * Slider for FSRS target retention. Lives inside an AppSettingsSection card,
 * so this composable just supplies the label, current value, and the Slider
 * itself. Range 0.80..0.95 in 0.01 steps (15 discrete positions).
 *
 * Below the slider, shows the user's actual measured retention so the target
 * has feedback. Color-coded: green if meeting the target, amber if below.
 */
@Composable
private fun TargetRetentionSettingItem(
    retention: Double,
    actualRetention: RetentionData?,
    onRetentionChange: (Double) -> Unit
) {
    val percent = (retention * 100).toInt()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_target_retention_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.settings_target_retention_value, percent),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = stringResource(R.string.settings_target_retention_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        Slider(
            value = retention.toFloat(),
            onValueChange = { onRetentionChange(it.toDouble()) },
            valueRange = 0.80f..0.95f,
            // 15 positions inclusive on both ends ⇒ steps = 13 (Compose counts intermediate stops only).
            steps = 13
        )
        ActualRetentionReadout(
            actualRetention = actualRetention,
            target = retention
        )
    }
}

/**
 * Single-line readout under the target-retention slider. Color-codes the user's
 * actual retention against the target so the slider has feedback. Meeting or
 * exceeding the target is green; below the target is amber. Hidden until at
 * least one rating exists, since a 0/0 fraction is meaningless.
 */
@Composable
private fun ActualRetentionReadout(
    actualRetention: RetentionData?,
    target: Double
) {
    if (actualRetention == null) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.settings_actual_retention_label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (actualRetention.totalReviews == 0) {
            Text(
                text = stringResource(R.string.settings_actual_retention_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val actualPercent = (actualRetention.rate * 100).toInt()
            val color = if (actualRetention.rate >= target.toFloat()) {
                Color(0xFF388E3C) // green — meeting target
            } else {
                Color(0xFFF57C00) // amber — below target
            }
            Text(
                text = stringResource(
                    R.string.settings_actual_retention_value,
                    actualPercent,
                    actualRetention.totalReviews
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}

/**
 * Slider for flashcard overlay transparency. Range 0.1..1.0 in 5% increments
 * (18 discrete positions). 10% floor ensures the card stays visible.
 */
@Composable
private fun FlashcardOpacitySettingItem(
    opacity: Float,
    onOpacityChange: (Float) -> Unit
) {
    val percent = (opacity * 100).toInt()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_flashcard_opacity_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.settings_flashcard_opacity_value, percent),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = stringResource(R.string.settings_flashcard_opacity_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        Slider(
            value = opacity,
            onValueChange = onOpacityChange,
            valueRange = 0.1f..1.0f,
            // 18 positions inclusive ⇒ 16 intermediate stops.
            steps = 16
        )
    }
}

@Composable
private fun FlashcardFontSizeSettingItem(
    questionFontSize: Float,
    answerFontSize: Float,
    onQuestionFontSizeChange: (Float) -> Unit,
    onAnswerFontSizeChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        FontSizeSliderRow(
            label = stringResource(R.string.flashcard_question_font_size_label),
            fontSize = questionFontSize,
            onFontSizeChange = onQuestionFontSizeChange
        )
        Spacer(modifier = Modifier.height(8.dp))
        FontSizeSliderRow(
            label = stringResource(R.string.flashcard_answer_font_size_label),
            fontSize = answerFontSize,
            onFontSizeChange = onAnswerFontSizeChange
        )
    }
}

@Composable
private fun FontSizeSliderRow(
    label: String,
    fontSize: Float,
    onFontSizeChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.flashcard_font_size_value, fontSize.toInt()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = fontSize,
            onValueChange = onFontSizeChange,
            valueRange = 10f..40f,
            steps = 29
        )
    }
}

/**
 * Discrete slider for flashcard popup interval.
 * Options match IntervalConstants.PREDEFINED_INTERVALS: 1, 2, 3, 4, 5, 10, 15, 30 minutes.
 */
@Composable
private fun IntervalSettingItem(
    intervalMinutes: Int,
    onIntervalChange: (Int) -> Unit
) {
    val options = IntervalConstants.PREDEFINED_INTERVALS
    val currentIndex = options.indexOf(intervalMinutes).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_interval_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.settings_interval_value, options[currentIndex]),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = stringResource(R.string.settings_interval_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        Slider(
            value = currentIndex.toFloat(),
            onValueChange = { sliderValue ->
                val index = sliderValue.roundToInt().coerceIn(0, options.lastIndex)
                onIntervalChange(options[index])
            },
            valueRange = 0f..options.lastIndex.toFloat(),
            steps = options.lastIndex - 1
        )
    }
}

/**
 * 7-step discrete slider for the overlay snooze duration.
 * Options: 5 min, 10 min, 30 min, 1 h, 2 h, 6 h, 24 h.
 * Stored as minutes in SharedPreferences.
 */
@Composable
private fun SnoozeDurationSettingItem(
    durationMinutes: Int,
    onDurationChange: (Int) -> Unit
) {
    val snoozeOptions = listOf(5, 10, 30, 60, 120, 360, 1440)
    val currentIndex = snoozeOptions.indexOf(durationMinutes).coerceAtLeast(0)

    fun formatDuration(minutes: Int): String = if (minutes < 60) "$minutes min" else "${minutes / 60} h"

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_snooze_duration_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatDuration(snoozeOptions[currentIndex]),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = stringResource(R.string.settings_snooze_duration_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        Slider(
            value = currentIndex.toFloat(),
            onValueChange = { sliderValue ->
                val index = sliderValue.roundToInt().coerceIn(0, snoozeOptions.lastIndex)
                onDurationChange(snoozeOptions[index])
            },
            valueRange = 0f..6f,
            steps = 5 // 5 intermediate stops → 7 total positions
        )
    }
}

/**
 * Discrete selector for the daily new-card limit. Caps how many brand-new cards
 * the overlay introduces per day to prevent review pile-up. Last position (∞) maps
 * to the unlimited sentinel; the first (0) disables new cards entirely.
 */
@Composable
private fun NewCardLimitSettingItem(
    limit: Int,
    onLimitChange: (Int) -> Unit
) {
    val options = listOf(0, 1, 2, 5, 10, 20, 50, SettingsRepository.NEW_CARD_LIMIT_UNLIMITED)
    val currentIndex = options.indexOf(limit).let { if (it >= 0) it else options.indexOf(10) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_new_card_limit_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (options[currentIndex] < 0) {
                    stringResource(R.string.settings_new_card_limit_unlimited)
                } else {
                    options[currentIndex].toString()
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = stringResource(R.string.settings_new_card_limit_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        Slider(
            value = currentIndex.toFloat(),
            onValueChange = { sliderValue ->
                val index = sliderValue.roundToInt().coerceIn(0, options.lastIndex)
                onLimitChange(options[index])
            },
            valueRange = 0f..(options.lastIndex.toFloat()),
            steps = options.size - 2 // intermediate stops between the endpoints
        )
    }
}

/**
 * Toggle + hour selector for time-of-day new-card biasing. When enabled, new cards
 * are front-loaded before [hour] and suppressed afterwards (reviews only). When
 * disabled, only the daily limit applies and new cards keep their default priority.
 */
@Composable
private fun NewCardCutoffSettingItem(
    enabled: Boolean,
    hour: Int,
    onEnabledChange: (Boolean) -> Unit,
    onHourChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_new_card_cutoff_title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = stringResource(R.string.settings_new_card_cutoff_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChange
            )
        }
        if (enabled) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_new_card_cutoff_hour_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "%02d:00".format(hour),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = hour.toFloat(),
                onValueChange = { onHourChange(it.roundToInt().coerceIn(0, 23)) },
                valueRange = 0f..23f,
                steps = 22 // 24 hour positions (0..23)
            )
        }
    }
}

@Composable
private fun NotificationPermissionSettingItem(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_notification_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (hasPermission) stringResource(R.string.settings_notification_granted)
                               else stringResource(R.string.settings_notification_required),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!hasPermission) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_notification_button))
                }
            }
        }
    }
}

private fun getAppVersion(context: Context): String {
    return try {
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        packageInfo.versionName ?: "Unknown"
    } catch (e: PackageManager.NameNotFoundException) {
        "Unknown"
    }
}

@Composable
private fun SwipeToRateSettingItem(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_swipe_to_rate_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = stringResource(R.string.settings_swipe_to_rate_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = enabled,
            onCheckedChange = onToggle
        )
    }
}

// ── FSRS parameter import UI ─────────────────────────────────────────────────

/**
 * Setting row for displaying and editing custom FSRS weight parameters.
 *
 * Shows the active weight array (first five values as a monospace preview) with
 * a "Default"/"Custom" status chip, and three action controls:
 * - **Paste…** — opens [FsrsParametersPasteDialog] for direct text entry.
 * - **Import from file** — triggers a SAF file picker via [onImportFromFile].
 * - **Reset to defaults** — reverts to the built-in FSRS-6 weights (only shown
 *   when [isCustom] is true).
 */
@Composable
private fun FsrsParametersSettingItem(
    params: List<Double>,
    isCustom: Boolean,
    onPasteParams: (weightsText: String, retentionText: String?) -> Unit,
    onImportFromFile: () -> Unit,
    onReset: () -> Unit
) {
    var showPasteDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_fsrs_params_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isCustom) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = if (isCustom) stringResource(R.string.settings_fsrs_params_status_custom)
                           else stringResource(R.string.settings_fsrs_params_status_default),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCustom) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_fsrs_params_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
        )
        // First-5-values preview so the user can see what's active at a glance.
        Text(
            text = params.take(5).joinToString(", ") { it.toString() } + ", …",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showPasteDialog = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.settings_fsrs_params_paste),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            OutlinedButton(
                onClick = onImportFromFile,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FileUpload,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.settings_fsrs_params_import_file),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (isCustom) {
                OutlinedButton(
                    onClick = onReset,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.settings_fsrs_params_reset),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }

    if (showPasteDialog) {
        FsrsParametersPasteDialog(
            currentParams = params,
            onConfirm = { weightsText, retentionText ->
                onPasteParams(weightsText, retentionText)
                showPasteDialog = false
            },
            onDismiss = { showPasteDialog = false }
        )
    }
}

/**
 * Dialog for pasting FSRS weight parameters from the external optimizer.
 *
 * Pre-fills the weights field with the current parameter string (in canonical
 * comma-separated form) so the user can see and edit what is active.
 * Validates inline before confirming: an unparseable weights string or an
 * out-of-range retention value shows an error message without dismissing.
 */
@Composable
private fun FsrsParametersPasteDialog(
    currentParams: List<Double>,
    onConfirm: (weightsText: String, retentionText: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var weightsText by remember { mutableStateOf(FsrsParameterParser.format(currentParams)) }
    var retentionText by remember { mutableStateOf("") }
    var weightsError by remember { mutableStateOf<String?>(null) }
    var retentionError by remember { mutableStateOf<String?>(null) }
    val retentionRangeError = stringResource(R.string.settings_fsrs_params_paste_retention_error)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_fsrs_params_paste_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.settings_fsrs_params_paste_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = weightsText,
                    onValueChange = {
                        weightsText = it
                        weightsError = null
                    },
                    label = { Text(stringResource(R.string.settings_fsrs_params_paste_weights_label)) },
                    placeholder = { Text(stringResource(R.string.settings_fsrs_params_paste_weights_hint)) },
                    isError = weightsError != null,
                    supportingText = weightsError?.let { err -> { Text(err) } },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = retentionText,
                    onValueChange = {
                        retentionText = it
                        retentionError = null
                    },
                    label = { Text(stringResource(R.string.settings_fsrs_params_paste_retention_label)) },
                    placeholder = { Text(stringResource(R.string.settings_fsrs_params_paste_retention_hint)) },
                    isError = retentionError != null,
                    supportingText = retentionError?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parseResult = FsrsParameterParser.parse(weightsText)
                    if (parseResult.isFailure) {
                        weightsError = parseResult.exceptionOrNull()?.message
                        return@TextButton
                    }
                    val retText = retentionText.trim().takeIf { it.isNotEmpty() }
                    if (retText != null) {
                        val retDouble = retText.toDoubleOrNull()
                        if (retDouble == null || retDouble < 0.80 || retDouble > 0.95) {
                            retentionError = retentionRangeError
                            return@TextButton
                        }
                    }
                    onConfirm(weightsText, retText)
                }
            ) {
                Text(stringResource(R.string.settings_fsrs_params_paste_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
