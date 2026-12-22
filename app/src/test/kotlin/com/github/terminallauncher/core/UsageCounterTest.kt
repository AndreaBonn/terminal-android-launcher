package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageCounterTest {
    private fun counterOf(vararg lines: String) = lines.fold(UsageCounter()) { counter, line -> counter.record(line) }

    private fun UsageCounter.topLines(limit: Int = 5) = top(limit).map { it.line to it.count }

    @Test
    fun top_orderedByCount() {
        val counter = counterOf("ls", "calc 2+2", "ls", "aiuto", "ls", "calc 2+2")
        assertEquals(listOf("ls" to 3, "calc 2+2" to 2, "aiuto" to 1), counter.topLines())
    }

    @Test
    fun top_tie_mostRecentFirst() {
        val counter = counterOf("chrome", "maps", "chrome", "maps", "gmail")
        assertEquals(listOf("maps" to 2, "chrome" to 2, "gmail" to 1), counter.topLines())
    }

    @Test
    fun top_limitsTheList() {
        val counter = counterOf("a1", "a2", "a3", "a4", "a5", "a6", "a6")
        assertEquals(listOf("a6", "a5", "a4", "a3", "a2"), counter.top(5).map { it.line })
    }

    @Test
    fun record_caseAndSpacingDoNotMatter() {
        val counter = counterOf("WhatsApp  Kasia", "whatsapp kasia", "  whatsapp\tkasia ")
        assertEquals(listOf("whatsapp kasia" to 3), counter.topLines())
    }

    @Test
    fun record_excludedLines_areNotCounted() {
        val counter = counterOf("", "   ", "fav", "FAV", "history", "cronologia", "cronologia pulisci", "history clear", "fav extra")
        assertEquals(emptyList<Pair<String, Int>>(), counter.topLines())
    }

    @Test
    fun record_commandThatIsOnlyLookedLikeExcluded_isCounted() {
        // `fav` with an argument is unknown (excluded); a line that merely starts like an excluded word is not
        assertEquals(listOf("favola" to 1), counterOf("favola").topLines())
    }

    @Test
    fun record_lineWithAPasswordUri_isNotCounted() {
        assertEquals(emptyList<Pair<String, Int>>(), counterOf("alias nas=https://user:secret@nas.local").topLines())
    }

    @Test
    fun record_overTheCap_dropsTheLeastUsedAndKeepsTheNewcomer() {
        val full = (1..UsageCounter.MAX_ENTRIES).fold(UsageCounter()) { counter, n -> counter.record("cmd$n").record("cmd$n") }
        val withOneSingle = full.record("solo")
        val afterNew = withOneSingle.record("new")
        assertEquals(UsageCounter.MAX_ENTRIES, afterNew.entries.size)
        val lines = afterNew.entries.map { it.line }
        assertEquals(listOf(true, false, true), listOf("new" in lines, "solo" in lines, "cmd2" in lines))
    }

    @Test
    fun record_overTheCap_leastUsedTie_dropsTheOldest() {
        val full = (1..UsageCounter.MAX_ENTRIES).fold(UsageCounter()) { counter, n -> counter.record("cmd$n") }
        val lines = full.record("new").entries.map { it.line }
        assertEquals(listOf(false, true, true), listOf("cmd1" in lines, "cmd2" in lines, "new" in lines))
    }
}
