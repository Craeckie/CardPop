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

package com.cardpop.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.room.withTransaction
import java.io.File
import com.cardpop.app.data.dao.CategoryDao
import com.cardpop.app.data.dao.FlashcardDao
import com.cardpop.app.data.database.FloatingLearningDatabase
import com.cardpop.app.data.entity.CategoryEntity
import com.cardpop.app.data.entity.FlashcardEntity
import com.cardpop.app.data.model.AppTheme
import com.cardpop.app.data.model.FlashcardFont
import com.cardpop.app.data.model.FlashcardTheme
import com.cardpop.app.data.model.Language
import com.cardpop.app.data.repository.SettingsRepository
import com.cardpop.app.data.source.BackupPreferences
import com.cardpop.app.data.source.FlashcardUiPreferences
import com.cardpop.app.data.source.ReviewHistoryPreferences
import com.cardpop.app.data.source.StreakPreferences
import com.cardpop.app.domain.model.StreakData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SAF-based backup manager following SOLID principles.
 * Single responsibility: Handle backup creation, restoration, and file operations using SAF.
 */
@Singleton
class BackupManager @Inject constructor(
    private val context: Context,
    private val flashcardDao: FlashcardDao,
    private val categoryDao: CategoryDao,
    private val streakPreferences: StreakPreferences,
    private val backupPreferences: BackupPreferences,
    private val settingsRepository: SettingsRepository,
    private val flashcardUiPreferences: FlashcardUiPreferences,
    private val reviewHistoryPreferences: ReviewHistoryPreferences,
    private val database: FloatingLearningDatabase
) {
    companion object {
        private const val BACKUP_FILENAME = "backup.json"
        private const val IMAGES_FOLDER = "images"
        /** Below cacheDir; must match res/xml/shared_files.xml. */
        private const val SHARE_FOLDER = "shared_backups"
    }
    /** Keeps an automatic backup from running while another one or a restore is. */
    private val mutex = Mutex()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    /**
     * Gets the backup document using SAF, by default from the configured folder.
     * Returns null if there is no folder or no backup file in it.
     */
    private fun getBackupDocument(
        treeUriString: String? = backupPreferences.getSafTreeUri()
    ): DocumentFile? {
        if (treeUriString == null) return null
        val treeDocument = DocumentFile.fromTreeUri(context, Uri.parse(treeUriString)) ?: return null

        // Find existing backup file - don't create it here to distinguish between exists/not exists
        return treeDocument.findFile(BACKUP_FILENAME)
    }

    /**
     * Gets or creates the backup document using SAF.
     */
    private fun getOrCreateBackupDocument(): DocumentFile? {
        val treeUriString = backupPreferences.getSafTreeUri() ?: return null
        val treeUri = Uri.parse(treeUriString)
        val treeDocument = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        
        // Find existing backup file or create new one
        return treeDocument.findFile(BACKUP_FILENAME) 
            ?: treeDocument.createFile("application/json", BACKUP_FILENAME)
    }

    /**
     * Checks if backup file exists.
     */
    suspend fun hasExistingBackup(): Boolean = withContext(Dispatchers.IO) {
        val backupDocument = getBackupDocument()
        backupDocument?.exists() == true
    }

    /**
     * Gets backup file information for UI display.
     */
    suspend fun getBackupInfo(
        treeUri: String? = backupPreferences.getSafTreeUri()
    ): BackupInfo = withContext(Dispatchers.IO) {
        // Not while a backup is half written.
        mutex.withLock { readBackupInfo(treeUri) }
    }

    private fun readBackupInfo(treeUri: String?): BackupInfo {
        val backupDocument = getBackupDocument(treeUri)
        
        if (backupDocument == null || !backupDocument.exists()) {
            return BackupInfo(
                exists = false,
                filePath = "No backup folder selected"
            )
        }

        return try {
            val inputStream = context.contentResolver.openInputStream(backupDocument.uri)
            val backupContent = inputStream?.bufferedReader()?.use { it.readText() } ?: ""
            val backupData = json.decodeFromString<BackupData>(backupContent)
            
            BackupInfo(
                exists = true,
                readable = true,
                filePath = backupDocument.uri.toString(),
                createdAt = backupData.createdAt,
                updatedAt = backupData.updatedAt,
                categoryCount = backupData.categories.size,
                flashcardCount = backupData.flashcards.size,
                totalReviews = backupData.metadata.totalReviews,
                fileSize = backupDocument.length()
            )
        } catch (e: Exception) {
            BackupInfo(
                exists = true,
                filePath = backupDocument.uri.toString(),
                fileSize = backupDocument.length()
            )
        }
    }

    /**
     * Ensure .nomedia file exists in images folder to prevent gallery indexing.
     */
    private fun ensureNoMediaInImagesFolder(imagesFolder: DocumentFile) {
        try {
            val noMediaFile = imagesFolder.findFile(".nomedia")
            if (noMediaFile == null) {
                // Create .nomedia file
                val created = imagesFolder.createFile("application/octet-stream", ".nomedia")
                if (created != null) {
                    android.util.Log.d("BackupManager", ".nomedia file created in backup images folder")
                } else {
                    android.util.Log.e("BackupManager", "Failed to create .nomedia file in backup folder")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("BackupManager", "Error creating .nomedia in backup folder", e)
            e.printStackTrace()
        }
    }
    
    /**
     * Copies an image file to backup images folder.
     * Returns the relative path (e.g., "images/question_123.jpg") or null if copy fails.
     */
    private fun copyImageToBackup(imagePath: String?, treeDocument: DocumentFile): String? {
        if (imagePath == null) return null
        
        val sourceFile = File(imagePath)
        if (!sourceFile.exists()) return null
        
        try {
            // Get or create images subfolder
            val imagesFolder = treeDocument.findFile(IMAGES_FOLDER) 
                ?: treeDocument.createDirectory(IMAGES_FOLDER) ?: return null
            
            // Ensure .nomedia file exists to prevent gallery indexing
            ensureNoMediaInImagesFolder(imagesFolder)
            
            // Generate filename from source
            val filename = sourceFile.name
            
            // Delete existing file if it exists (overwrite)
            imagesFolder.findFile(filename)?.delete()
            
            // Create new file in backup images folder
            val backupFile = imagesFolder.createFile("image/jpeg", filename) ?: return null
            
            // Copy file content
            context.contentResolver.openOutputStream(backupFile.uri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            }
            
            // Return relative path for JSON
            return "$IMAGES_FOLDER/$filename"
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }
    
    /**
     * Restores an image from backup folder to internal storage.
     * Returns the new internal storage path or null if restore fails.
     */
    private fun restoreImageFromBackup(relativePath: String?, treeDocument: DocumentFile, flashcardId: Long, isQuestion: Boolean): String? {
        if (relativePath == null) return null
        
        try {
            // Find the image in backup folder
            val pathParts = relativePath.split("/")
            if (pathParts.size != 2 || pathParts[0] != IMAGES_FOLDER) return null
            
            val filename = pathParts[1]
            val imagesFolder = treeDocument.findFile(IMAGES_FOLDER) ?: return null
            
            // Ensure .nomedia exists in backup images folder
            ensureNoMediaInImagesFolder(imagesFolder)
            
            val backupFile = imagesFolder.findFile(filename) ?: return null
            
            // Create new filename for internal storage
            val prefix = if (isQuestion) "question" else "answer"
            val timestamp = System.currentTimeMillis()
            val newFilename = "${prefix}_${flashcardId}_${timestamp}.jpg"
            
            // Create internal storage directory
            val internalDir = File(context.filesDir, "flashcard_images")
            internalDir.mkdirs()
            
            val destFile = File(internalDir, newFilename)
            
            // Copy file from backup to internal storage
            context.contentResolver.openInputStream(backupFile.uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            
            return destFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }
    
    /**
     * Creates or updates the backup file in the configured folder and records the outcome,
     * so that a failing automatic backup shows up in the settings.
     */
    suspend fun createBackup(): Result<String> = withContext(Dispatchers.IO) {
        if (!backupPreferences.hasSafFolderConfigured()) {
            return@withContext Result.failure(IllegalStateException("Backup folder not selected"))
        }
        mutex.withLock {
            val result = writeBackup()
            result.fold(
                onSuccess = { backupPreferences.recordBackupSuccess(System.currentTimeMillis()) },
                onFailure = { backupPreferences.recordBackupFailure(it.message ?: it.javaClass.simpleName) }
            )
            result
        }
    }

    private suspend fun writeBackup(): Result<String> {
        try {
            // Get tree document for image copying
            val treeUri = Uri.parse(backupPreferences.getSafTreeUri()!!)
            val treeDocument = DocumentFile.fromTreeUri(context, treeUri)!!

            val backupData = collectBackupData { copyImageToBackup(it, treeDocument) }

            // Write to SAF document
            val backupDocument = getOrCreateBackupDocument()
                ?: return Result.failure(IllegalStateException("Cannot write to the backup folder"))

            val jsonString = json.encodeToString(backupData)
            val outputStream = context.contentResolver.openOutputStream(backupDocument.uri, "wt")
                ?: return Result.failure(IllegalStateException("Cannot write the backup file"))
            outputStream.bufferedWriter().use { writer ->
                writer.write(jsonString)
            }

            return Result.success(backupDocument.uri.toString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Writes a fresh backup to the app cache for sharing; no backup folder needed.
     * Without pictures that is `backup.json`, otherwise a ZIP holding `backup.json` and
     * `images/`, which unpacked into a folder can be restored like any backup folder.
     */
    suspend fun createShareableBackup(): Result<File> = withContext(Dispatchers.IO) {
        try {
            val images = mutableMapOf<String, File>()
            val backupData = mutex.withLock {
                collectBackupData { path ->
                    path?.let(::File)?.takeIf { it.exists() }?.let { file ->
                        "$IMAGES_FOLDER/${file.name}".also { images[it] = file }
                    }
                }
            }
            val jsonString = json.encodeToString(backupData)

            val folder = File(context.cacheDir, SHARE_FOLDER)
            folder.deleteRecursively()
            if (!folder.mkdirs()) throw IllegalStateException("Cannot create the export folder")

            val file = if (images.isEmpty()) {
                File(folder, BACKUP_FILENAME).apply { writeText(jsonString) }
            } else {
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                File(folder, "cardpop-backup-$date.zip").also { zipFile ->
                    ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
                        zip.putNextEntry(ZipEntry(BACKUP_FILENAME))
                        zip.write(jsonString.toByteArray())
                        zip.closeEntry()
                        images.forEach { (name, image) ->
                            zip.putNextEntry(ZipEntry(name))
                            image.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            }
            Result.success(file)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Reads everything that goes into a backup. [storeImage] gets each card's image path
     * and returns the path to write into the backup.
     */
    private suspend fun collectBackupData(storeImage: (String?) -> String?): BackupData {
        // Get all data from database
        val categories = categoryDao.getAllCategoriesForBackup()
        val flashcards = flashcardDao.getAllFlashcardsForStatistics()

        // Create UUID mapping for categories
        val categoryUuidMap = categories.associate { it.id to UUID.randomUUID().toString() }

        // Convert to backup format
        val categoryBackups = categories.map { category ->
            CategoryBackup(
                id = category.id,
                uuid = categoryUuidMap[category.id] ?: UUID.randomUUID().toString(),
                name = category.name,
                isEnabled = category.isEnabled,
                createdAt = category.createdAt,
                updatedAt = category.updatedAt
            )
        }

        val flashcardBackups = flashcards.map { flashcard ->
            // Store the images and get their relative paths
            val questionImageBackupPath = storeImage(flashcard.questionImagePath)
            val answerImageBackupPath = storeImage(flashcard.answerImagePath)
            
            FlashcardBackup(
                id = flashcard.id,
                uuid = UUID.randomUUID().toString(),
                categoryId = flashcard.categoryId,
                categoryUuid = categoryUuidMap[flashcard.categoryId] ?: "",
                question = flashcard.question,
                answer = flashcard.answer,
                questionImagePath = questionImageBackupPath,  // Relative path in backup folder
                answerImagePath = answerImageBackupPath,       // Relative path in backup folder
                isEnabled = flashcard.isEnabled,
                correctCount = flashcard.correctCount,
                incorrectCount = flashcard.incorrectCount,
                hardCount = flashcard.hardCount,
                easyCount = flashcard.easyCount,
                stability = flashcard.stability,
                difficulty = flashcard.difficulty,
                scheduledDays = flashcard.scheduledDays,
                reps = flashcard.reps,
                lapses = flashcard.lapses,
                state = flashcard.state,
                lastReviewedAt = flashcard.lastReviewedAt,
                dueAt = flashcard.dueAt,
                createdAt = flashcard.createdAt,
                updatedAt = flashcard.updatedAt
            )
        }

        // Calculate total reviews
        val totalReviews = flashcards.sumOf { it.correctCount + it.incorrectCount + it.hardCount + it.easyCount }

        // Get current streak data
        val currentStreakData = streakPreferences.getStreakData()
        val streakBackup = StreakBackup(
            currentStreak = currentStreakData.currentStreak,
            highestStreak = currentStreakData.highestStreak,
            lastActivityTimestamp = currentStreakData.lastActivityTimestamp
        )

        // Snapshot user-visible settings (transient runtime flags omitted —
        // see SettingsBackup KDoc).
        val settingsBackup = SettingsBackup(
            intervalMinutes = settingsRepository.getIntervalMinutes(),
            appTheme = settingsRepository.getAppTheme().name,
            flashcardTheme = settingsRepository.getFlashcardTheme().name,
            appLocale = settingsRepository.getAppLocale().code,
            targetRetention = settingsRepository.getTargetRetention(),
            blocklist = settingsRepository.getBlocklist().toList().sorted(),
            snoozeDurationMinutes = settingsRepository.getSnoozeDurationMinutes(),
            flashcardFont = settingsRepository.getFlashcardFont().name,
            customFontName = settingsRepository.customFontName.value,
            questionFontSize = settingsRepository.questionFontSize.value,
            answerFontSize = settingsRepository.answerFontSize.value,
            // Only include custom weights — null means "use built-in defaults" on restore.
            fsrsParameters = if (settingsRepository.hasCustomFsrsParameters())
                settingsRepository.getFsrsParameters() else null,
        )

        val uiSnapshot = flashcardUiPreferences.getPercentSnapshot()
        val flashcardUiBackup = FlashcardUiBackup(
            positionXPercent = uiSnapshot.positionXPercent,
            positionYPercent = uiSnapshot.positionYPercent,
            widthPercent = uiSnapshot.widthPercent,
            heightPercent = uiSnapshot.heightPercent,
            opacity = uiSnapshot.opacity
        )

        val reviewHistoryBackup = reviewHistoryPreferences.exportAll().map {
            ReviewHistoryEntryBackup(
                dateKey = it.dateKey,
                reviews = it.reviews,
                masteredTotal = it.masteredTotal
            )
        }

        return BackupData(
            categories = categoryBackups,
            flashcards = flashcardBackups,
            streakData = streakBackup,
            settings = settingsBackup,
            flashcardUi = flashcardUiBackup,
            reviewHistory = reviewHistoryBackup,
            metadata = BackupMetadata(
                totalCategories = categories.size,
                totalFlashcards = flashcards.size,
                totalReviews = totalReviews
            )
        )
    }

    /**
     * Replaces all data with the backup in [fromFolder] (default: the configured folder).
     * [fromFolder] becomes the configured folder once its cards are in the database.
     * Cards and categories change in one transaction, so a failure keeps the old ones.
     */
    suspend fun restoreBackup(fromFolder: String? = null): Result<RestoreResult> =
        // Not cancellable: leaving the screen must not stop it between cards and settings.
        withContext(Dispatchers.IO + NonCancellable) { mutex.withLock { replaceData(fromFolder) } }

    private suspend fun replaceData(fromFolder: String?): Result<RestoreResult> {
        try {
            val folder = fromFolder ?: backupPreferences.getSafTreeUri()
            val backupDocument = getBackupDocument(folder)
            if (backupDocument == null || !backupDocument.exists()) {
                return Result.failure(
                    IllegalStateException("Backup file not found")
                )
            }

            // Get tree document for image restoration
            val treeUri = Uri.parse(folder!!)
            val treeDocument = DocumentFile.fromTreeUri(context, treeUri)!!
            
            val inputStream = context.contentResolver.openInputStream(backupDocument.uri)
            val backupContent = inputStream?.bufferedReader()?.use { it.readText() }
                ?: return Result.failure(IllegalStateException("Cannot read backup file"))
            val backupData = json.decodeFromString<BackupData>(backupContent)

            var categoriesRestored = 0
            var flashcardsRestored = 0

            database.withTransaction {
                // REPLACE MODE: Clear all existing data and restore everything from backup

                // Clear all flashcards first (due to foreign key constraints)
                flashcardDao.deleteAllFlashcards()

                // Clear all categories
                categoryDao.deleteAllCategories()

                // Restore all categories from backup
                for (categoryBackup in backupData.categories) {
                    val categoryEntity = CategoryEntity(
                        name = categoryBackup.name,
                        isEnabled = categoryBackup.isEnabled,
                        createdAt = categoryBackup.createdAt,
                        updatedAt = categoryBackup.updatedAt
                    )
                    categoryDao.insertCategory(categoryEntity)
                    categoriesRestored++
                }

                // Get all restored categories for flashcard mapping
                val allCategories = categoryDao.getAllCategoriesForBackup()
                val categoryNameToIdMap = allCategories.associate { it.name to it.id }

                // Restore all flashcards from backup
                for (flashcardBackup in backupData.flashcards) {
                    // Find category by name (more reliable than UUID for restore)
                    val categoryName = backupData.categories.find { 
                        it.uuid == flashcardBackup.categoryUuid 
                    }?.name

                    val categoryId = categoryName?.let { categoryNameToIdMap[it] }

                    if (categoryId != null) {
                        // Insert flashcard first to get the ID
                        val flashcardEntity = FlashcardEntity(
                            categoryId = categoryId,
                            question = flashcardBackup.question,
                            answer = flashcardBackup.answer,
                            questionImagePath = null,  // Will be updated after image restore
                            answerImagePath = null,     // Will be updated after image restore
                            isEnabled = flashcardBackup.isEnabled,
                            correctCount = flashcardBackup.correctCount,
                            incorrectCount = flashcardBackup.incorrectCount,
                            hardCount = flashcardBackup.hardCount,
                            easyCount = flashcardBackup.easyCount,
                            // FSRS fields. v1 backups deserialize with the entity-default
                            // FSRS-New state, so legacy cards re-enter the FSRS pipeline as
                            // unseen — the algorithm builds stability/difficulty from scratch
                            // on the next review rather than guessing from SM-2's EF.
                            stability = flashcardBackup.stability,
                            difficulty = flashcardBackup.difficulty,
                            scheduledDays = flashcardBackup.scheduledDays,
                            reps = flashcardBackup.reps,
                            lapses = flashcardBackup.lapses,
                            state = flashcardBackup.state,
                            lastReviewedAt = flashcardBackup.lastReviewedAt,
                            dueAt = flashcardBackup.dueAt,
                            createdAt = flashcardBackup.createdAt,
                            updatedAt = flashcardBackup.updatedAt
                        )
                        val insertedId = flashcardDao.insertFlashcard(flashcardEntity)

                        // Restore images from backup folder to internal storage
                        val restoredQuestionPath = restoreImageFromBackup(
                            flashcardBackup.questionImagePath, 
                            treeDocument, 
                            insertedId, 
                            isQuestion = true
                        )
                        val restoredAnswerPath = restoreImageFromBackup(
                            flashcardBackup.answerImagePath, 
                            treeDocument, 
                            insertedId, 
                            isQuestion = false
                        )

                        // Update flashcard with restored image paths if any were restored
                        if (restoredQuestionPath != null || restoredAnswerPath != null) {
                            val updatedEntity = flashcardEntity.copy(
                                id = insertedId,
                                questionImagePath = restoredQuestionPath,
                                answerImagePath = restoredAnswerPath
                            )
                            flashcardDao.updateFlashcard(updatedEntity)
                        }

                        flashcardsRestored++
                    }
                }
            }
            // From here on the data is the one of this folder.
            fromFolder?.let(backupPreferences::setSafTreeUri)

            // Restore streak data with gap detection logic
            backupData.streakData?.let { streakBackup ->
                // Create StreakData from backup
                val backupStreakData = StreakData(
                    currentStreak = streakBackup.currentStreak,
                    highestStreak = streakBackup.highestStreak,
                    lastActivityTimestamp = streakBackup.lastActivityTimestamp
                )
                
                // Apply gap detection - use existing logic in StreakData.getCurrentValidStreak()
                val currentTime = System.currentTimeMillis()
                val validCurrentStreak = backupStreakData.getCurrentValidStreak(currentTime)
                
                // If there's a gap (validCurrentStreak = 0), preserve highest but reset current
                val finalStreakData = if (validCurrentStreak == 0 && streakBackup.currentStreak > 0) {
                    StreakData(
                        currentStreak = 0,
                        highestStreak = streakBackup.highestStreak,
                        lastActivityTimestamp = streakBackup.lastActivityTimestamp
                    )
                } else {
                    backupStreakData
                }

                streakPreferences.saveStreakData(finalStreakData)
            }

            // Restore v3+ sections. v1/v2 backups have these as null and are
            // simply left at the device's current values.
            backupData.settings?.let { s ->
                settingsRepository.setIntervalMinutes(s.intervalMinutes)
                settingsRepository.setAppTheme(AppTheme.fromString(s.appTheme))
                settingsRepository.setFlashcardTheme(FlashcardTheme.fromString(s.flashcardTheme))
                val locale = Language.fromCode(s.appLocale)
                if (locale != settingsRepository.getAppLocale()) {
                    // Recreates the activities, which only the main thread may do.
                    withContext(Dispatchers.Main) { settingsRepository.setAppLocale(locale) }
                }
                settingsRepository.setTargetRetention(s.targetRetention)
                settingsRepository.setBlocklist(s.blocklist.toSet())
                settingsRepository.setSnoozeDurationMinutes(s.snoozeDurationMinutes)
                settingsRepository.setFlashcardFont(FlashcardFont.fromString(s.flashcardFont))
                settingsRepository.setCustomFontName(s.customFontName)
                settingsRepository.setQuestionFontSize(s.questionFontSize)
                settingsRepository.setAnswerFontSize(s.answerFontSize)
                // v4+: restore custom FSRS weights; null means use defaults.
                val restoredParams = s.fsrsParameters
                if (restoredParams != null) {
                    settingsRepository.setFsrsParameters(restoredParams)
                } else {
                    settingsRepository.resetFsrsParameters()
                }
            }

            backupData.flashcardUi?.let { ui ->
                flashcardUiPreferences.savePercentSnapshot(
                    FlashcardUiPreferences.PercentSnapshot(
                        positionXPercent = ui.positionXPercent,
                        positionYPercent = ui.positionYPercent,
                        widthPercent = ui.widthPercent,
                        heightPercent = ui.heightPercent,
                        opacity = ui.opacity
                    )
                )
                // Keep the SettingsRepository opacity StateFlow in sync so the
                // settings slider reflects the restored value immediately.
                settingsRepository.setFlashcardOpacity(ui.opacity)
            }

            backupData.reviewHistory?.let { history ->
                reviewHistoryPreferences.importAll(
                    history.map {
                        ReviewHistoryPreferences.RawEntry(
                            dateKey = it.dateKey,
                            reviews = it.reviews,
                            masteredTotal = it.masteredTotal
                        )
                    }
                )
            }

            return Result.success(
                RestoreResult(
                    success = true,
                    categoriesRestored = categoriesRestored,
                    flashcardsRestored = flashcardsRestored
                )
            )
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    /**
     * Deletes the backup file.
     */
    suspend fun deleteBackup(): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val backupDocument = getBackupDocument()
            val deleted = if (backupDocument?.exists() == true) {
                backupDocument.delete()
            } else {
                true // Already doesn't exist
            }
            Result.success(deleted)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
