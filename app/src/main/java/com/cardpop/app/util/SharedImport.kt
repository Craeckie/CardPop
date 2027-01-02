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

package com.cardpop.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** What another app sent to be imported, through the share sheet or "Open with". */
sealed interface SharedImport {

    data class File(val uri: Uri) : SharedImport

    data class Text(val text: String) : SharedImport

    /** Nothing was sent, or a file we do not open. */
    data object Unreadable : SharedImport

    companion object {

        fun from(context: Context, intent: Intent): SharedImport {
            when (intent.action) {
                Intent.ACTION_SEND -> {
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                        ?.let { return file(context, it) }
                    val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    if (!text.isNullOrBlank()) return Text(text)
                }
                Intent.ACTION_VIEW -> intent.data?.let { return file(context, it) }
            }
            return Unreadable
        }

        /**
         * Any app can start the activity with a URI of its choice, so only `content://` is
         * opened (a `file://` path could name our own database), and none of our own providers.
         */
        private fun file(context: Context, uri: Uri): SharedImport {
            // The authority may carry a user id ("0@authority"), which the resolver strips.
            val authority = uri.authority?.substringAfterLast('@')
            if (uri.scheme != "content" || authority == null) return Unreadable
            val owner = context.packageManager.resolveContentProvider(authority, 0)?.packageName
            return if (owner == context.packageName) Unreadable else File(uri)
        }
    }
}
