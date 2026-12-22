package com.github.terminallauncher.core

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The glyphs the table promises must exist in the bundled subset, one cell wide like the text font. */
class AppGlyphFontTest {
    private val font = ByteBuffer.wrap(File("src/main/res/font/nerd_icons_subset.ttf").readBytes())

    private fun table(tag: String): Int {
        val count = font.getShort(4).toInt()
        for (i in 0 until count) {
            val record = 12 + i * 16
            val name = String(ByteArray(4) { font.get(record + it) })
            if (name == tag) return font.getInt(record + 8)
        }
        error("no $tag table")
    }

    /** Glyph index of [code] in the first format 4 (BMP) subtable of `cmap`, 0 when absent. */
    private fun glyphOf(code: Int): Int {
        val cmap = table("cmap")
        for (i in 0 until font.getShort(cmap + 2).toInt()) {
            val sub = cmap + font.getInt(cmap + 4 + i * 8 + 4)
            if (font.getShort(sub).toInt() != 4) continue
            val segs = (font.getShort(sub + 6).toInt() and 0xFFFF) / 2
            val ends = sub + 14
            val starts = ends + segs * 2 + 2
            val deltas = starts + segs * 2
            val offsets = deltas + segs * 2
            for (s in 0 until segs) {
                val end = font.getShort(ends + s * 2).toInt() and 0xFFFF
                val start = font.getShort(starts + s * 2).toInt() and 0xFFFF
                if (code !in start..end) continue
                val delta = font.getShort(deltas + s * 2).toInt()
                val rangeOffset = font.getShort(offsets + s * 2).toInt() and 0xFFFF
                if (rangeOffset == 0) return (code + delta) and 0xFFFF
                val at = offsets + s * 2 + rangeOffset + (code - start) * 2
                val glyph = font.getShort(at).toInt() and 0xFFFF
                return if (glyph == 0) 0 else (glyph + delta) and 0xFFFF
            }
        }
        return 0
    }

    private fun advanceOf(glyph: Int): Int {
        val hhea = table("hhea")
        val metrics = font.getShort(hhea + 34).toInt() and 0xFFFF
        return font.getShort(table("hmtx") + minOf(glyph, metrics - 1) * 4).toInt() and 0xFFFF
    }

    private fun unitsPerEm() = font.getShort(table("head") + 18).toInt() and 0xFFFF

    @Test
    fun everyGlyphOfTheTable_isInTheSubset() {
        assertTrue(AppGlyphs.ALL.isNotEmpty())
        AppGlyphs.ALL.forEach { code -> assertTrue("U+%04X".format(code.code), glyphOf(code.code) != 0) }
    }

    @Test
    fun codeNotInTheTable_isNotInTheSubset() {
        assertEquals(0, glyphOf(0xF012))
    }

    @Test
    fun everyGlyph_takesOneTextCell() {
        // JetBrains Mono advances 600 of 1000 units; the Mono variant of the Nerd Font keeps the same advance
        AppGlyphs.ALL.forEach { code ->
            assertEquals("U+%04X".format(code.code), 600.0 / 1000, advanceOf(glyphOf(code.code)).toDouble() / unitsPerEm(), 0.0)
        }
    }
}
