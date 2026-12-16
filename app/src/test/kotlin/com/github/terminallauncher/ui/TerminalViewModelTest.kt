package com.github.terminallauncher.ui

import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.BootSequence
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.HistoryStore
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.SystemScreen
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.WidgetSlot
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalViewModelTest {
    private val settings = MutableStateFlow(LauncherSettings(prompt = "vecchio>", bootEffect = true))

    private fun viewModel(handler: CommandHandler) = TerminalViewModel(handler, apps = { emptyList() }, settings = settings)

    @Test
    fun echo_usesThePromptShownWhileTyping() {
        val vm = viewModel { _, _ -> settings.value = settings.value.copy(prompt = "nuovo>"); Reply.text("ok") }
        vm.onInputChange("prompt nuovo>")
        vm.submit()
        assertEquals("vecchio> prompt nuovo>", vm.ui.value.lines.first().text)
    }

    @Test
    fun enterDuringBoot_finishesBootBeforeTheReply() {
        val vm = viewModel { _, _ -> Reply.text("risposta") }
        vm.startBoot()
        vm.submit()
        val texts = vm.ui.value.lines.map { it.text }
        assertFalse(vm.ui.value.booting)
        assertEquals(BootSequence.LINES, texts.take(BootSequence.LINES.size))
        assertEquals("risposta", texts.last())
    }

    @Test
    fun newSystemRequest_cancelsThePendingOne() {
        val answers = mutableListOf<String>()
        var count = 0
        val vm = viewModel { _, _ ->
            count++
            val name = "r$count"
            Reply(effect = UiEffect.SystemRequest(SystemScreen.WidgetConfigure(count)) { ok -> answers += "$name=$ok"; Reply() })
        }
        vm.submit()
        vm.submit()
        assertEquals(listOf("r1=false"), answers)
        vm.onSystemResult(true)
        assertEquals(listOf("r1=false", "r2=true"), answers)
    }
    @Test
    fun systemScreenOpened_clearsTheScreen() {
        val vm = viewModel { _, _ -> Reply(effect = UiEffect.SystemRequest(SystemScreen.WidgetConfigure(1)) { Reply() }) }
        vm.submit()
        assertEquals(SystemScreen.WidgetConfigure(1), vm.ui.value.systemScreen)
        vm.onSystemScreenOpened()
        assertEquals(null, vm.ui.value.systemScreen)
    }

    @Test
    fun pickAndSubmit_multipleSuggestions_onlyPicks() {
        val apps = listOf(AppEntry("Calcio", "a", "a.Main", 0), AppEntry("Calcolatrice", "b", "b.Main", 0))
        val submitted = mutableListOf<String>()
        val vm = TerminalViewModel({ line, _ -> submitted += line; Reply() }, apps = { apps }, settings = settings)
        vm.onInputChange("cal")
        assertEquals(2, vm.ui.value.suggestions.size)
        vm.pickAndSubmit("Calcio")
        assertEquals("Calcio", vm.ui.value.input)
        assertEquals(emptyList<String>(), submitted)
    }

    @Test
    fun historyDown_afterGoingUp_showsNewerEntry() {
        val vm = viewModel { _, _ -> Reply() }
        vm.onInputChange("first"); vm.submit()
        vm.onInputChange("second"); vm.submit()
        vm.historyUp(); vm.historyUp(); vm.historyDown()
        assertEquals("second", vm.ui.value.input)
    }

    @Test
    fun onHome_removedWidgets_reportsThem() {
        var gone = emptyList<String>()
        val vm = TerminalViewModel({ _, _ -> Reply() }, apps = { emptyList() }, settings = settings,
            extras = TerminalExtras(pruneWidgets = { gone }))
        gone = listOf("widget rimosso")
        vm.onHome()
        assertEquals(listOf("widget rimosso"), vm.ui.value.lines.map { it.text })
    }

    @Test
    fun submit_clearScreen_removesEarlierLinesAndEcho() {
        val vm = viewModel { line, _ -> if (line == "clear") Reply(clearScreen = true) else Reply.text("old") }
        vm.submit()
        vm.onInputChange("clear"); vm.submit()
        assertEquals(emptyList<String>(), vm.ui.value.lines.map { it.text })
    }

    @Test
    fun systemResult_secondResultForTheSameRequest_isIgnored() {
        var results = 0
        val vm = viewModel { _, _ -> Reply(effect = UiEffect.SystemRequest(SystemScreen.WidgetConfigure(1)) { results++; Reply() }) }
        vm.submit()
        vm.onSystemResult(true)
        vm.onSystemResult(true)
        assertEquals(1, results)
    }

    /** Walk M8 trace typeC -> install: assets/plan.md:88, an installed app enters the chips without a key press. */
    @Test
    fun appsChanged_updatesTheChipsOfTheTypedText() {
        var apps = listOf(AppEntry("Camera", "pkg.camera", "pkg.Main", 0))
        val vm = TerminalViewModel({ _, _ -> Reply() }, { apps }, settings)
        vm.onInputChange("c")
        apps = apps + AppEntry("Chrome", "pkg.chrome", "pkg.Main", 0)
        vm.onAppsChanged()
        assertTrue("Chrome" in vm.ui.value.suggestions)
        assertEquals("c", vm.ui.value.input)
    }

    /** Walk M5 trace `add`: assets/plan.md:135, the added widget is shown in the panel above the prompt. */
    @Test
    fun widgetAdded_showsThePanel() {
        var slots = emptyList<WidgetSlot>()
        val extras = TerminalExtras(widgetSlots = { slots })
        val vm = TerminalViewModel({ _, _ -> slots = listOf(WidgetSlot(1, "clock/.Digital", 120)); Reply.text("ok") }, { emptyList() }, settings, extras)
        vm.submit()
        assertTrue(vm.ui.value.widgetsVisible)
        assertEquals(slots, vm.ui.value.widgetSlots)
    }

    @Test
    fun widgetRemoved_leavesTheVisibilityAlone() {
        var slots = listOf(WidgetSlot(1, "clock/.Digital", 120))
        val extras = TerminalExtras(widgetSlots = { slots })
        val vm = TerminalViewModel({ line, _ ->
            if (line == "widget") Reply(effect = UiEffect.ToggleWidgets) else Reply.text("ok").also { slots = emptyList() }
        }, { emptyList() }, settings, extras)
        vm.onInputChange("widget"); vm.submit()
        vm.onInputChange("widget rimuovi 1"); vm.submit()
        assertTrue(vm.ui.value.widgetsVisible)
        assertEquals(emptyList<WidgetSlot>(), vm.ui.value.widgetSlots)
    }

    @Test
    fun inputChange_duringBoot_finishesBootAndKeepsInput() {
        val vm = viewModel { _, _ -> Reply() }
        vm.startBoot()
        vm.onInputChange("ciao")
        assertFalse(vm.ui.value.booting)
        assertEquals(BootSequence.LINES, vm.ui.value.lines.map { it.text })
        assertEquals("ciao", vm.ui.value.input)
    }

    /** In-memory store: what was saved before is what the next ViewModel loads, as after a process restart. */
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
}
