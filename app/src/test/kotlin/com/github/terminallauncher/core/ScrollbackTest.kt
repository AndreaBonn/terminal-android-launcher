package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollbackTest {
    @Test
    fun append_beyondLimit_keepsNewestLines() {
        val lines = (1..510).map { TerminalLine("l$it") }
        val result = Scrollback.append(emptyList(), lines)
        assertEquals(Scrollback.MAX_LINES, result.size)
        assertEquals("l11", result.first().text)
        assertEquals("l510", result.last().text)
    }
}
