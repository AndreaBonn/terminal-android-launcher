package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandMemoryTest {
    private class MemoryStore(var saved: List<String> = emptyList()) : HistoryStore {
        override fun load() = saved
        override fun save(entries: List<String>) = true.also { saved = entries }
    }

    @Test
    fun failedLine_isWalkedByArrowsButNotRecentOrSaved() {
        val store = MemoryStore()
        val memory = CommandMemory(store)
        memory.add("maps"); memory.settle("maps", hasFailed = false)
        memory.add("chr"); memory.settle("chr", hasFailed = true)
        assertEquals(listOf("maps"), memory.recent(5))
        assertEquals(listOf("maps"), store.saved)
        assertEquals("chr", memory.up())
    }

    @Test
    fun clear_thenNewLine_startsFromEmpty() {
        val store = MemoryStore(listOf("a", "b"))
        val memory = CommandMemory(store)
        memory.clear()
        memory.add("c"); memory.settle("c", hasFailed = false)
        assertEquals(listOf("c"), store.saved)
        assertEquals(listOf("c"), memory.recent(5))
    }
}
