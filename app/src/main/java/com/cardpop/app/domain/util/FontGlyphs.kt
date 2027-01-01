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

package com.cardpop.app.domain.util

import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Whether a TTF, OTF or TTC file itself has a glyph, read from its `cmap` table.
 * `Paint.hasGlyph` cannot tell: it also searches the system's fallback fonts.
 */
object FontGlyphs {

    private const val TTC = 0x74746366 // "ttcf"
    private const val CMAP = 0x636D6170 // "cmap"

    /** False for a file that cannot be read as a font. Of a collection, the first font counts. */
    fun has(file: File, codePoint: Int): Boolean = try {
        file.inputStream().channel.use {
            // Mapped: a large CJK font has thousands of entries to go through.
            it.map(FileChannel.MapMode.READ_ONLY, 0, it.size()).has(codePoint)
        }
    } catch (_: IOException) {
        false
    } catch (_: IndexOutOfBoundsException) {
        false
    }

    private fun ByteBuffer.has(codePoint: Int): Boolean {
        val font = if (getInt(0) == TTC) getInt(12) else 0
        val cmap = (0 until ushort(font + 4))
            .map { font + 12 + it * 16 }
            .firstOrNull { getInt(it) == CMAP }
            ?.let { getInt(it + 8) } ?: return false
        return (0 until ushort(cmap + 2)).any { index ->
            val subtable = cmap + getInt(cmap + 4 + index * 8 + 4)
            when (ushort(subtable)) {
                4 -> inSegments(subtable, codePoint)
                12 -> inGroups(subtable, codePoint)
                else -> false
            }
        }
    }

    /** Format 4: segments of the basic multilingual plane. */
    private fun ByteBuffer.inSegments(table: Int, codePoint: Int): Boolean {
        if (codePoint > 0xFFFF) return false
        val size = ushort(table + 6) // segment count * 2
        val ends = table + 14
        val starts = ends + size + 2
        val deltas = starts + size
        val offsets = deltas + size
        for (i in 0 until size step 2) {
            if (ushort(ends + i) < codePoint) continue
            val start = ushort(starts + i)
            if (start > codePoint) return false
            val offset = ushort(offsets + i)
            if (offset == 0) return (codePoint + ushort(deltas + i)) and 0xFFFF != 0
            return ushort(offsets + i + offset + (codePoint - start) * 2) != 0
        }
        return false
    }

    /** Format 12: groups over all of Unicode. */
    private fun ByteBuffer.inGroups(table: Int, codePoint: Int): Boolean =
        (0 until getInt(table + 12)).any {
            val group = table + 16 + it * 12
            codePoint >= getInt(group) && codePoint <= getInt(group + 4)
        }

    private fun ByteBuffer.ushort(at: Int): Int = getShort(at).toInt() and 0xFFFF
}
