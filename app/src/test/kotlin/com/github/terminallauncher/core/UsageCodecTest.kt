package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UsageCodecTest {
    @Test
    fun encodeThenDecode_keepsLinesCountsAndOrder() {
        val entries = listOf(UsageEntry("whatsapp kasia", 23), UsageEntry("ls", 3))
        assertEquals(entries, UsageCodec.decode(UsageCodec.encode(entries)))
    }

    @Test
    fun encode_lineWithAPasswordUri_isNotWritten() {
        val entries = listOf(UsageEntry("alias nas=https://u:pw@nas.local", 4), UsageEntry("ls", 1))
        assertEquals(listOf(UsageEntry("ls", 1)), UsageCodec.decode(UsageCodec.encode(entries)))
    }

    @Test
    fun decode_dropsBlankLinesAndNonPositiveCounts() {
        val text = """[{"line":" ","count":2},{"line":"ls","count":0},{"line":"maps","count":2}]"""
        assertEquals(listOf(UsageEntry("maps", 2)), UsageCodec.decode(text))
    }

    @Test
    fun decode_notAnArrayOfObjects_throws() {
        assertThrows(IllegalArgumentException::class.java) { UsageCodec.decode("invalid") }
        assertThrows(IllegalArgumentException::class.java) { UsageCodec.decode("""["ls"]""") }
    }
}
