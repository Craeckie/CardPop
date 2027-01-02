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

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.cardpop.app.R
import com.cardpop.app.data.csv.CsvFlashcard
import com.cardpop.app.presentation.component.UnifiedDialog
import com.cardpop.app.presentation.component.EmptyStateCard
import com.cardpop.app.presentation.component.ContentCard
import com.cardpop.app.presentation.component.getCardContainerColor
import com.cardpop.app.presentation.component.getCardBorder
import com.cardpop.app.presentation.component.getHeaderContainerColor
import com.cardpop.app.presentation.component.getHeaderContentColor
import com.cardpop.app.presentation.viewmodel.CategoryViewModel
import com.cardpop.app.presentation.viewmodel.CsvImportViewModel
import com.cardpop.app.presentation.viewmodel.CsvImportUiState
import com.cardpop.app.presentation.viewmodel.ImportStep
import com.cardpop.app.util.SharedImport
import com.cardpop.app.util.resolveDisplayName

/**
 * CSV Import screen with file picker, preview, category selection, and import execution.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CsvImportScreen(
    onNavigateBack: () -> Unit,
    sharedImport: SharedImport? = null,
    viewModel: CsvImportViewModel = hiltViewModel(),
    categoryViewModel: CategoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val categoryUiState by categoryViewModel.uiState.collectAsState()
    val context = LocalContext.current
    var skipDuplicates by remember { mutableStateOf(true) }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var pendingNewCategoryName by remember { mutableStateOf<String?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    // Auto-select first category when loaded (only when no pending new-category is typed)
    LaunchedEffect(categoryUiState.categories) {
        if (selectedCategoryId == null && pendingNewCategoryName == null && categoryUiState.categories.isNotEmpty()) {
            selectedCategoryId = categoryUiState.categories.first().id
        }
    }

    LaunchedEffect(sharedImport) {
        sharedImport?.let { viewModel.loadShared(it, context.contentResolver) }
    }

    // SAF file picker launcher
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            selectedFileUri = it
            selectedFileName = resolveDisplayName(context.contentResolver, it)
            viewModel.setFile(it, selectedFileName!!, context.contentResolver)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.csv_import_title)) },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.reset()
                        onNavigateBack()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.csv_import_back)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (uiState.step) {
                ImportStep.IDLE -> {
                    FileSelectionStep(
                        onPickFile = {
                            filePickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/tab-separated-values", "text/xml", "application/xml", "text/*", "application/octet-stream", "application/zip"))
                        },
                        fileName = selectedFileName ?: uiState.fileName,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                ImportStep.PARSING -> LoadingStep()
                ImportStep.PREVIEW_READY -> {
                    uiState.parseResult?.let { result ->
                        PreviewStep(
                            validCards = result.validCards,
                            errorCount = result.errors.size,
                            skipDuplicates = skipDuplicates,
                            onSkipDuplicatesChanged = { skipDuplicates = it },
                            selectedCategoryId = selectedCategoryId,
                            categories = categoryUiState.categories,
                            onCategoryChanged = {
                                selectedCategoryId = it
                                pendingNewCategoryName = null
                            },
                            pendingNewCategoryName = pendingNewCategoryName,
                            onCreateCategoryClick = { showAddCategoryDialog = true },
                            onImport = {
                                viewModel.executeImport(selectedCategoryId, pendingNewCategoryName, skipDuplicates)
                            },
                            onPickAnotherFile = {
                                filePickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/tab-separated-values", "text/xml", "application/xml", "text/*", "application/octet-stream", "application/zip"))
                            },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
                ImportStep.NO_VALID_CARDS -> {
                    NoValidCardsStep(
                        onPickAnotherFile = {
                            filePickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/tab-separated-values", "text/xml", "application/xml", "text/*", "application/octet-stream", "application/zip"))
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                ImportStep.IMPORTING -> LoadingStep()
                ImportStep.IMPORT_COMPLETE -> {
                    uiState.importResult?.let { result ->
                        ImportCompleteStep(
                            result = result,
                            onDone = {
                                viewModel.reset()
                                onNavigateBack()
                            },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
                ImportStep.ERROR -> {
                    ErrorStep(
                        error = uiState.error ?: "Unknown error",
                        onClose = {
                            viewModel.reset()
                            onNavigateBack()
                        }
                    )
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            onConfirm = { name ->
                pendingNewCategoryName = name.trim()
                selectedCategoryId = null
                showAddCategoryDialog = false
            },
            onDismiss = { showAddCategoryDialog = false }
        )
    }
}

@Composable
private fun FileSelectionStep(
    onPickFile: () -> Unit,
    fileName: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "📥",
            style = MaterialTheme.typography.displayMedium
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.csv_import_select_file),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.csv_import_file_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.csv_import_supported_formats),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onPickFile,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("📁 " + stringResource(R.string.csv_import_pick_file_button))
        }

        AnimatedVisibility(visible = fileName != null) {
            fileName?.let { name ->
                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(2.dp, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(
                        containerColor = getCardContainerColor(isEnabled = true)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = getCardBorder(isEnabled = true),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingStep() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.csv_import_parsing_file),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PreviewStep(
    validCards: List<CsvFlashcard>,
    errorCount: Int,
    skipDuplicates: Boolean,
    onSkipDuplicatesChanged: (Boolean) -> Unit,
    selectedCategoryId: Long?,
    categories: List<com.cardpop.app.data.entity.CategoryEntity>,
    onCategoryChanged: (Long) -> Unit,
    pendingNewCategoryName: String?,
    onCreateCategoryClick: () -> Unit,
    onImport: () -> Unit,
    onPickAnotherFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Scrollable content area
        Column(
            modifier = modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Summary card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(
                    containerColor = getHeaderContainerColor()
                ),
                shape = RoundedCornerShape(16.dp),
                border = getCardBorder(isEnabled = true),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = stringResource(R.string.csv_import_preview_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = getHeaderContentColor()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.csv_import_valid_cards, validCards.size), style = MaterialTheme.typography.bodyMedium)
                        }

                        if (errorCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.csv_import_parse_errors, errorCount), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Category selector
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.csv_import_into_category),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Category chips for selection
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                categories.forEach { category ->
                    FilterChip(
                        selected = category.id == selectedCategoryId,
                        onClick = { onCategoryChanged(category.id) },
                        label = { Text(category.name, maxLines = 1) },
                        leadingIcon = if (category.id == selectedCategoryId) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else null
                    )
                }
                // "New category" chip: shows typed name (selected) or an add button
                if (pendingNewCategoryName != null) {
                    FilterChip(
                        selected = true,
                        onClick = onCreateCategoryClick,
                        label = { Text(pendingNewCategoryName, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                } else {
                    FilterChip(
                        selected = false,
                        onClick = onCreateCategoryClick,
                        label = { Text(stringResource(R.string.csv_import_new_category), maxLines = 1) },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }
            }

            // Preview table
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.csv_import_preview_label, minOf(validCards.size, 10), validCards.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Table header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = stringResource(R.string.csv_import_question_header), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = stringResource(R.string.csv_import_answer_header), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Preview rows using ContentCard for consistent styling
            validCards.take(10).forEachIndexed { index, card ->
                ContentCard(
                    isEnabled = true,
                    primaryContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = card.question, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(text = card.answer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (index < 9) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            if (validCards.size > 10) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = stringResource(R.string.csv_import_and_more, validCards.size - 10), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Options
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(checked = skipDuplicates, onCheckedChange = onSkipDuplicatesChanged)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = stringResource(R.string.csv_import_skip_duplicates), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(text = stringResource(R.string.csv_import_skip_duplicates_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Sticky bottom bar with action buttons
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Import button — disabled until a category (existing or new) is selected
                Button(
                    onClick = onImport,
                    enabled = selectedCategoryId != null || pendingNewCategoryName != null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Done, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.csv_import_import_button, validCards.size))
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(onClick = onPickAnotherFile, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.csv_import_pick_another))
                }
            }
        }
    }
}

@Composable
private fun NoValidCardsStep(onPickAnotherFile: () -> Unit, modifier: Modifier = Modifier) {
    EmptyStateCard(
        title = stringResource(R.string.csv_import_no_valid_cards),
        description = stringResource(R.string.csv_import_supported_formats),
        buttonText = "Pick Another File",
        onButtonClick = onPickAnotherFile,
        icon = Icons.Default.Warning,
        modifier = modifier.then(Modifier.padding(16.dp))
    )
}

@Composable
private fun ImportingStep() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.csv_import_importing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ImportCompleteStep(
    result: com.cardpop.app.data.csv.CsvImportResult,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(80.dp))

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.csv_import_done),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(
                containerColor = getHeaderContainerColor()
            ),
            shape = RoundedCornerShape(16.dp),
            border = getCardBorder(isEnabled = true),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = stringResource(R.string.csv_import_success, result.successCount), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)

                if (result.skippedCount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = stringResource(R.string.csv_import_skipped, result.skippedCount), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (result.errorCount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = stringResource(R.string.csv_import_parsing_errors_detail, result.errorCount), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(stringResource(R.string.csv_import_done_button))
        }
    }
}

@Composable
private fun ErrorStep(
    error: String,
    onClose: () -> Unit
) {
    UnifiedDialog(
        title = stringResource(R.string.csv_import_error_title),
        confirmButtonText = stringResource(R.string.csv_import_error_close),
        onConfirm = onClose,
        onDismiss = onClose
    ) {
        Text(error)
    }
}
