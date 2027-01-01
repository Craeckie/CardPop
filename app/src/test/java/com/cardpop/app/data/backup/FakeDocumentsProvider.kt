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

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import org.robolectric.Robolectric
import java.io.File
import java.io.FileNotFoundException

/**
 * Stands in for a SAF documents provider over a temp directory; a document id is a path
 * below it. Not a DocumentsProvider: Robolectric calls its pre-O query, which is final
 * there and throws.
 */
class FakeDocumentsProvider : ContentProvider() {

    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val id = DocumentsContract.getDocumentId(uri)
        val file = File(root, id)
        val ids = if (uri.lastPathSegment == "children") {
            val names = file.list() ?: throw FileNotFoundException(id)
            names.map { "$id/$it" }
        } else {
            if (!file.exists()) throw FileNotFoundException(id)
            listOf(id)
        }
        return cursor(projection!!, ids)
    }

    /** DocumentsContract creates and deletes documents through here. */
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        @Suppress("DEPRECATION")
        val uri = extras!!.getParcelable<Uri>("uri")!!
        val id = DocumentsContract.getDocumentId(uri)
        return when (method) {
            "android:createDocument" -> {
                val childId = "$id/${extras.getString(Document.COLUMN_DISPLAY_NAME)}"
                val child = File(root, childId)
                if (!child.parentFile!!.isDirectory) throw FileNotFoundException(id)
                if (extras.getString(Document.COLUMN_MIME_TYPE) == Document.MIME_TYPE_DIR) child.mkdir()
                else child.createNewFile()
                Bundle().apply {
                    putParcelable("uri", DocumentsContract.buildDocumentUriUsingTree(uri, childId))
                }
            }
            "android:deleteDocument" -> {
                File(root, id).deleteRecursively()
                Bundle()
            }
            else -> throw UnsupportedOperationException(method)
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(
            File(root, DocumentsContract.getDocumentId(uri)), ParcelFileDescriptor.parseMode(mode)
        )

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?
    ) = 0

    private fun cursor(columns: Array<out String>, ids: List<String>): Cursor =
        MatrixCursor(columns).apply {
            ids.forEach { id ->
                val file = File(root, id)
                addRow(columns.map { column ->
                    when (column) {
                        Document.COLUMN_DOCUMENT_ID -> id
                        Document.COLUMN_DISPLAY_NAME -> file.name
                        Document.COLUMN_MIME_TYPE ->
                            if (file.isDirectory) Document.MIME_TYPE_DIR else "application/octet-stream"
                        Document.COLUMN_SIZE -> file.length()
                        Document.COLUMN_FLAGS -> Document.FLAG_SUPPORTS_WRITE or
                            Document.FLAG_SUPPORTS_DELETE or Document.FLAG_DIR_SUPPORTS_CREATE
                        else -> null
                    }
                }.toTypedArray<Any?>())
            }
        }

    companion object {
        private const val AUTHORITY = "com.cardpop.app.test.documents"
        lateinit var root: File

        fun install(directory: File) {
            root = directory
            val info = ProviderInfo().apply { authority = AUTHORITY }
            Robolectric.buildContentProvider(FakeDocumentsProvider::class.java).create(info)
        }

        /** The tree URI the folder picker would return for a folder below [root]. */
        fun treeUri(folder: String): String =
            DocumentsContract.buildTreeDocumentUri(AUTHORITY, folder).toString()
    }
}
