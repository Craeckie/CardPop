package com.cardpop.app.data.importer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.cardpop.app.data.anki.AnkiParser
import com.cardpop.app.data.csv.CsvExporter
import com.cardpop.app.data.csv.CsvParser
import com.cardpop.app.data.database.FloatingLearningDatabase
import com.cardpop.app.data.entity.CategoryEntity
import com.cardpop.app.data.pleco.PlecoXmlParser
import com.cardpop.app.domain.usecase.csv.ExportCsvUseCase
import com.cardpop.app.domain.usecase.csv.ImportCsvUseCase
import com.cardpop.app.domain.util.ChoiceOptions
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The options line of a choice card survives CSV import, a second import and export. */
@RunWith(RobolectricTestRunner::class)
class ChoiceCardImportTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val database =
        Room.inMemoryDatabaseBuilder(context, FloatingLearningDatabase::class.java).build()
    private val csvParser = CsvParser()
    private val parser = ImportFileParser(AnkiParser(), PlecoXmlParser(), csvParser)
    private val import = ImportCsvUseCase(csvParser, database.flashcardDao(), database.categoryDao())

    @After
    fun close() = database.close()

    private val csv = "question,answer\r\n" +
        "\"You did not get any.\r\n羊肉＿＿。\r\n[没买到 | 买不了]\",\"羊肉没买到。\r\nYángròu méi mǎidào.\"\r\n" +
        "\"我＿＿中文。\n【看得懂｜听得懂】\",我看得懂中文。\n"

    private suspend fun importInto(category: Long, text: String) = import.importFromParsed(
        (parser.parse(text.byteInputStream(), context.cacheDir) as ImportParseOutcome.Parsed).result,
        category
    ).getOrThrow()

    private suspend fun fronts() = database.flashcardDao().getAllFlashcards()
        .map { ChoiceOptions.parse(it.question)!!.options }
        .sortedBy { it.first() }

    @Test
    fun `options survive import, a second import adds nothing, and export`() = runBlocking {
        val category = database.categoryDao().insertCategory(CategoryEntity(name = "c"))
        val options = listOf(listOf("没买到", "买不了"), listOf("看得懂", "听得懂"))

        assertEquals(2, importInto(category, csv).successCount)
        assertEquals(options.sortedBy { it.first() }, fronts())

        val again = importInto(category, csv)
        assertEquals(0, again.successCount)
        assertEquals(2, again.skippedCount)

        val exported = ExportCsvUseCase(database.flashcardDao(), CsvExporter())
            .exportToString(category).getOrThrow()
        assertEquals(0, importInto(category, exported).successCount)
        assertEquals(options.sortedBy { it.first() }, fronts())
    }
}
