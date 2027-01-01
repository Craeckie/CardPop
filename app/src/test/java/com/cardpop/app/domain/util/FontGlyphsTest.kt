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

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File

class FontGlyphsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun bytes(write: DataOutputStream.() -> Unit): ByteArray =
        ByteArrayOutputStream().also { DataOutputStream(it).write() }.toByteArray()

    /** A `cmap` subtable of format 4 with one segment and the closing one. */
    private fun format4(start: Int, end: Int) = bytes {
        listOf(4, 32, 0, 4, 4, 1, 0, end, 0xFFFF, 0, start, 0xFFFF, 1, 1, 0, 0).forEach { writeShort(it) }
    }

    private fun format12(start: Int, end: Int) = bytes {
        writeShort(12)
        writeShort(0)
        listOf(28, 0, 1, start, end, 1).forEach { writeInt(it) }
    }

    /** Just enough of a font file: the table directory and a `cmap` with one subtable. */
    private fun font(subtable: ByteArray, collection: Boolean = false): File {
        val start = if (collection) 16 else 0
        return folder.newFile().apply {
            writeBytes(bytes {
                if (collection) {
                    writeBytes("ttcf")
                    writeInt(0x00010000)
                    writeInt(1)
                    writeInt(start)
                }
                writeInt(0x00010000)
                listOf(1, 16, 0, 0).forEach { writeShort(it) }
                writeBytes("cmap")
                listOf(0, start + 28, 12 + subtable.size).forEach { writeInt(it) }
                listOf(0, 1, 3, 1).forEach { writeShort(it) }
                writeInt(12)
                write(subtable)
            })
        }
    }

    private val zhong = '中'.code

    @Test
    fun `format 4 tells a Chinese font from a Latin one`() {
        assertTrue(FontGlyphs.has(font(format4(0x4E00, 0x9FFF)), zhong))
        assertFalse(FontGlyphs.has(font(format4(0x20, 0x7E)), zhong))
    }

    @Test
    fun `format 12 and font collections are read`() {
        assertTrue(FontGlyphs.has(font(format12(0x4E00, 0x9FFF)), zhong))
        assertFalse(FontGlyphs.has(font(format12(0x20, 0x7E)), zhong))
        assertTrue(FontGlyphs.has(font(format4(0x4E00, 0x9FFF), collection = true), zhong))
    }

    @Test
    fun `a file that is no font has no glyphs`() {
        assertFalse(FontGlyphs.has(folder.newFile().apply { writeText("not a font") }, zhong))
        assertFalse(FontGlyphs.has(folder.newFile(), zhong))
        assertFalse(FontGlyphs.has(File(folder.root, "missing.ttf"), zhong))
    }
}
