package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryCodecTest {
    @Test
    fun roundTrip_keepsLinesInOrder() {
        val lines = listOf("chrome", "alias g=https://example.org", "tema ambra")
        assertEquals(lines, HistoryCodec.decode(HistoryCodec.encode(lines)))
    }

    @Test
    fun encode_aliasWithPasswordInUri_isNotWritten() {
        val lines = listOf("chrome", "alias nas=ssh://bonn:segreta@nas.local", "maps")
        val written = HistoryCodec.encode(lines)
        assertEquals(listOf("chrome", "maps"), HistoryCodec.decode(written))
        assertEquals(false, written.contains("segreta"))
    }

    @Test
    fun encode_anyLineWithPasswordInUri_isNotWritten() {
        val lines = listOf(
            "alias nas ssh://bonn:segreta@nas.local",
            "alias f=file://bonn:segreta@host/x",
            "apri \"https://bonn:segreta@example.org\"",
            "alias lungo=https://bonn:segreta@example.org/" + "a".repeat(AliasBook.MAX_DESTINATION),
        )
        assertEquals(false, HistoryCodec.encode(lines).contains("segreta"))
    }

    @Test
    fun encode_aliasWithUserButNoPassword_isWritten() {
        val lines = listOf("alias nas=ssh://bonn@nas.local")
        assertEquals(lines, HistoryCodec.decode(HistoryCodec.encode(lines)))
    }

    @Test
    fun decode_moreThanTheLimit_keepsTheNewest() {
        val lines = (1..History.MAX_ENTRIES + 5).map { "riga $it" }
        val decoded = HistoryCodec.decode(HistoryCodec.encode(lines))
        assertEquals(History.MAX_ENTRIES, decoded.size)
        assertEquals("riga 6", decoded.first())
        assertEquals("riga ${History.MAX_ENTRIES + 5}", decoded.last())
    }

    @Test
    fun decode_blankLines_areDropped() {
        assertEquals(listOf("maps"), HistoryCodec.decode("""["", "  ", "maps"]"""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_notJson_throws() {
        HistoryCodec.decode("{ non json")
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_objectInsteadOfArray_throws() {
        HistoryCodec.decode("{}")
    }
}
