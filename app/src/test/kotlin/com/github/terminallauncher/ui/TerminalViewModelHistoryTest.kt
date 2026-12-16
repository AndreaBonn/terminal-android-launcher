package com.github.terminallauncher.ui

import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.BootSequence
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.HistoryStore
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.TerminalLine
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.SystemScreen
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.WidgetSlot
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** History across restarts, failed lines and `cronologia pulisci`, seen from the ViewModel. */
class TerminalViewModelHistoryTest {
    private val settings = MutableStateFlow(LauncherSettings(prompt = "vecchio>", bootEffect = true))

    private class MemoryHistory(var saved: List<String> = emptyList()) : HistoryStore {
        var writes = 0
        override fun load() = saved
        override fun save(entries: List<String>) = true.also { saved = entries; writes++ }
    }

    @Test
    fun submit_unchangedHistory_isNotWrittenAgain() {
        val store = MemoryHistory()
        val vm = TerminalViewModel({ _, _ -> Reply() }, { emptyList() }, settings, TerminalExtras(history = store))
        vm.onInputChange("chrome"); vm.submit()
        vm.onInputChange("chrome"); vm.submit()
        vm.submit()
        assertEquals(1, store.writes)
    }

    @Test
    fun submit_savesTheHistory() {
        val store = MemoryHistory()
        val vm = TerminalViewModel({ _, _ -> Reply() }, { emptyList() }, settings, TerminalExtras(history = store))
        vm.onInputChange("chrome"); vm.submit()
        vm.onInputChange("maps"); vm.submit()
        assertEquals(listOf("chrome", "maps"), store.saved)
    }

    @Test
    fun restart_restoresChipsAndUpArrowFromTheSavedHistory() {
        val store = MemoryHistory(listOf("chrome", "maps"))
        val vm = TerminalViewModel({ _, _ -> Reply() }, { emptyList() }, settings, TerminalExtras(history = store))
        assertEquals(listOf("maps", "chrome"), vm.ui.value.suggestions)
        vm.historyUp()
        assertEquals("maps", vm.ui.value.input)
    }

    @Test
    fun restart_withEmptyStore_hasNoChips() {
        val vm = TerminalViewModel({ _, _ -> Reply() }, { emptyList() }, settings, TerminalExtras(history = MemoryHistory()))
        assertEquals(emptyList<String>(), vm.ui.value.suggestions)
    }

    @Test
    fun failedLine_staysOutOfChipsAndStorage() {
        val store = MemoryHistory()
        val vm = TerminalViewModel({ line, _ ->
            if (line == "chr") Reply.error("app non trovata: chr") else Reply.text("ok")
        }, { emptyList() }, settings, TerminalExtras(history = store))
        vm.onInputChange("maps"); vm.submit()
        vm.onInputChange("chr"); vm.submit()
        assertEquals(listOf("maps"), vm.ui.value.suggestions)
        assertEquals(listOf("maps"), store.saved)
        vm.historyUp()
        assertEquals("chr", vm.ui.value.input)
    }

    @Test
    fun failedLine_thatLaterWorks_returnsToChips() {
        var installed = false
        val vm = TerminalViewModel({ _, _ ->
            if (installed) Reply.text("ok") else Reply.error("app non trovata: wa")
        }, { emptyList() }, settings, TerminalExtras(history = MemoryHistory()))
        vm.onInputChange("wa"); vm.submit()
        installed = true
        vm.onInputChange("wa"); vm.submit()
        assertEquals(listOf("wa"), vm.ui.value.suggestions)
    }

    @Test
    fun clearHistory_emptiesChipsArrowsAndStorage() {
        val store = MemoryHistory(listOf("chrome", "maps"))
        val vm = TerminalViewModel({ line, _ ->
            if (line == "cronologia pulisci") Reply(listOf(TerminalLine("cancellata")), effect = UiEffect.ClearHistory) else Reply()
        }, { emptyList() }, settings, TerminalExtras(history = store))
        vm.onInputChange("cronologia pulisci"); vm.submit()
        assertEquals(emptyList<String>(), store.saved)
        assertEquals(emptyList<String>(), vm.ui.value.suggestions)
        vm.historyUp()
        assertEquals("", vm.ui.value.input)
    }

    @Test
    fun successWithAWarning_staysInChips() {
        val store = MemoryHistory()
        val vm = TerminalViewModel({ _, _ -> Reply(Reply.text("tema: ambra").lines + Reply.error("non salvato").lines) },
            { emptyList() }, settings, TerminalExtras(history = store))
        vm.onInputChange("tema ambra"); vm.submit()
        assertEquals(listOf("tema ambra"), vm.ui.value.suggestions)
    }

    @Test
    fun clearHistory_notWritten_saysSoInsteadOfConfirming() {
        val store = object : HistoryStore {
            override fun load() = listOf("chrome")
            override fun save(entries: List<String>) = false
        }
        val vm = TerminalViewModel({ _, _ -> Reply(effect = UiEffect.ClearHistory) }, { emptyList() }, settings, TerminalExtras(history = store))
        vm.onInputChange("cronologia pulisci"); vm.submit()
        val texts = vm.ui.value.lines.map { it.text }
        assertEquals(false, texts.contains(Messages.HISTORY_CLEARED))
        assertEquals(Messages.HISTORY_NOT_CLEARED, texts.last())
    }

    @Test
    fun clearHistory_written_confirmsAndLeavesNoLineBehind() {
        val store = MemoryHistory(listOf("chrome"))
        val vm = TerminalViewModel({ _, _ -> Reply(effect = UiEffect.ClearHistory) }, { emptyList() }, settings, TerminalExtras(history = store))
        vm.onInputChange("cronologia pulisci"); vm.submit()
        assertEquals(Messages.HISTORY_CLEARED, vm.ui.value.lines.last().text)
        assertEquals(1, store.writes)
        assertEquals(emptyList<String>(), store.saved)
    }
}
