package com.github.terminallauncher.ui

import com.github.terminallauncher.core.Chip
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.UsageBook
import com.github.terminallauncher.core.UsageEntry
import com.github.terminallauncher.core.UsageStore
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalViewModelFavoritesTest {
    private val settings = MutableStateFlow(LauncherSettings())

    private class MemoryUsage(var saved: List<UsageEntry> = emptyList(), val writable: Boolean = true) : UsageStore {
        override fun load() = saved
        override fun save(entries: List<UsageEntry>) = writable.also { if (it) saved = entries }
    }

    @Test
    fun clearHistory_alsoForgetsTheUsageCounts() {
        val store = MemoryUsage(listOf(UsageEntry("ls", 3)))
        val book = UsageBook(store)
        val vm = TerminalViewModel({ _, _ -> Reply(effect = UiEffect.ClearHistory) }, { emptyList() }, settings, TerminalExtras(usage = book))
        vm.onInputChange("cronologia pulisci"); vm.submit()
        assertEquals(emptyList<UsageEntry>(), book.top(5))
        assertEquals(emptyList<UsageEntry>(), store.saved)
        assertEquals(Messages.HISTORY_CLEARED, vm.ui.value.lines.last().text)
    }

    @Test
    fun clearHistory_usageNotWritten_saysSoInsteadOfConfirming() {
        val book = UsageBook(MemoryUsage(listOf(UsageEntry("ls", 3)), writable = false))
        val vm = TerminalViewModel({ _, _ -> Reply(effect = UiEffect.ClearHistory) }, { emptyList() }, settings, TerminalExtras(usage = book))
        vm.onInputChange("cronologia pulisci"); vm.submit()
        assertEquals(Messages.HISTORY_NOT_CLEARED, vm.ui.value.lines.last().text)
    }

    @Test
    fun tapOnAFavoriteChip_runsWhatRunsAtOnce_andFillsThePromptForTheRest() {
        val runs = mutableListOf<String>()
        val chips = listOf(Chip("ls"), Chip("whatsapp kasia"))
        val vm = TerminalViewModel({ line, _ -> runs += line; if (line == "fav") Reply(chips = chips) else Reply.text("ok") }, { emptyList() }, settings)
        vm.onInputChange("fav"); vm.submit()
        vm.tapChip("whatsapp kasia")
        assertEquals(listOf("fav"), runs)
        assertEquals("whatsapp kasia", vm.ui.value.input)
        vm.onInputChange(""); vm.tapChip("ls")
        assertEquals(listOf("fav", "ls"), runs)
    }
}
