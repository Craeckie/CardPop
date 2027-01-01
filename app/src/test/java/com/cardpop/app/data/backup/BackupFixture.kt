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

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.cardpop.app.data.database.FloatingLearningDatabase
import com.cardpop.app.data.entity.CategoryEntity
import com.cardpop.app.data.entity.FlashcardEntity
import com.cardpop.app.data.repository.SettingsRepository
import com.cardpop.app.data.source.BackupPreferences
import com.cardpop.app.data.source.FlashcardUiPreferences
import com.cardpop.app.data.source.ReviewHistoryPreferences
import com.cardpop.app.data.source.StreakPreferences
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files

/** A real [BackupManager] on an in-memory database and two fake folders, "a" and "b". */
class BackupFixture {
    val context: Context = ApplicationProvider.getApplicationContext()
    val root: File = Files.createTempDirectory("backup").toFile()
    val database = Room.inMemoryDatabaseBuilder(context, FloatingLearningDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    val preferences = BackupPreferences(context)
    private val uiPreferences = FlashcardUiPreferences(context)
    val manager = BackupManager(
        context, database.flashcardDao(), database.categoryDao(), StreakPreferences(context),
        preferences, SettingsRepository(context, uiPreferences), uiPreferences,
        ReviewHistoryPreferences(context), database
    )

    init {
        File(root, "a").mkdirs()
        File(root, "b").mkdirs()
        FakeDocumentsProvider.install(root)
    }

    fun uri(folder: String) = FakeDocumentsProvider.treeUri(folder)

    fun backupFile(folder: String) = File(root, "$folder/backup.json")

    /** Replaces all cards with one category holding [questions]. */
    fun setCards(vararg questions: String, image: String? = null) = runBlocking {
        database.flashcardDao().deleteAllFlashcards()
        database.categoryDao().deleteAllCategories()
        val category = database.categoryDao().insertCategory(CategoryEntity(name = "Words"))
        questions.forEach {
            database.flashcardDao().insertFlashcard(
                FlashcardEntity(categoryId = category, question = it, answer = "-", questionImagePath = image)
            )
        }
    }

    fun cards(): List<String> = runBlocking {
        database.flashcardDao().getAllFlashcardsForStatistics().map { it.question }.sorted()
    }

    /** Makes inserting a card with this question fail, as a full disk would. */
    fun failInsertOf(question: String) {
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_insert BEFORE INSERT ON flashcards " +
                "WHEN NEW.question = '$question' BEGIN SELECT RAISE(ABORT, 'insert failed'); END"
        )
    }

    fun close() {
        database.close()
        root.deleteRecursively()
    }
}
