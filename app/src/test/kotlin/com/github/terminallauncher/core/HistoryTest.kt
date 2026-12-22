package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryTest {
    @Test
    fun add_consecutiveDuplicate_isStoredOnce() {
        val history = History().add("chrome").add("chrome").add("maps").add("chrome")
        assertEquals(listOf("chrome", "maps", "chrome"), history.entries)
    }

    @Test
    fun add_blankLine_isIgnored() {
        assertEquals(emptyList<String>(), History().add("  ").entries)
    }

    @Test
    fun add_beyondCapacity_dropsOldest() {
        val history = (1..55).fold(History()) { h, i -> h.add("cmd$i") }
        assertEquals(History.MAX_ENTRIES, history.entries.size)
        assertEquals("cmd6", history.entries.first())
    }

    @Test
    fun up_walksBackFromNewest_andStopsAtOldest() {
        var history = History().add("a").add("b")
        history = history.up(); assertEquals("b", history.current)
        history = history.up(); assertEquals("a", history.current)
        history = history.up(); assertEquals("a", history.current)
    }

    @Test
    fun down_pastNewest_returnsEmptyInput() {
        val history = History().add("a").add("b").up().up().down()
        assertEquals("b", history.current)
        assertEquals("", history.down().current)
    }

    @Test
    fun up_onEmptyHistory_hasNoCurrent() {
        assertNull(History().up().current)
    }

    @Test
    fun add_afterNavigation_resetsCursor() {
        val history = History().add("a").up().add("b")
        assertNull(history.current)
        assertEquals("b", history.up().current)
    }
    @Test
    fun down_withoutNavigation_hasNoCurrent() {
        assertNull(History().add("a").down().current)
    }

    @Test
    fun add_blankAfterNavigation_resetsCursor() {
        assertNull(History().add("a").up().add("").current)
    }

    @Test
    fun up_after55Adds_reachesTheOldestOfTheKept50() {
        var history = (1..55).fold(History()) { h, i -> h.add("cmd$i") }
        repeat(60) { history = history.up() }
        assertEquals("cmd6", history.current)
    }
}
