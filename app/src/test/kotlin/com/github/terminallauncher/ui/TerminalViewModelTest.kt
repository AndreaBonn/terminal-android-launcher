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
    fun report_appendsTheLineWithItsKindAndScrollsToIt() {
        val vm = viewModel { _, _ -> Reply() }
        val before = vm.ui.value.scrollRequest
        vm.report(Reply.error("notifica non più disponibile"))
        assertEquals(listOf(TerminalLine("notifica non più disponibile", LineKind.ERROR)), vm.ui.value.lines)
        assertEquals(before + 1, vm.ui.value.scrollRequest)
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
    fun tapChip_appName_runsTheLine() {
        val apps = listOf(AppEntry("Calcio", "a", "a.Main", 0), AppEntry("Calcolatrice", "b", "b.Main", 0))
        val submitted = mutableListOf<String>()
        val vm = TerminalViewModel({ line, _ -> submitted += line; Reply() }, apps = { apps }, settings = settings)
        vm.onInputChange("cal")
        vm.tapChip("Calcio")
        assertEquals(listOf("Calcio"), submitted)
        assertEquals("", vm.ui.value.input)
    }

    @Test
    fun tapChip_destructiveCommand_onlyFillsThePrompt() {
        val apps = listOf(AppEntry("Chrome", "c", "c.Main", 0))
        val submitted = mutableListOf<String>()
        val vm = TerminalViewModel({ line, _ -> submitted += line; Reply() }, apps = { apps }, settings = settings)
        vm.onInputChange("disinstalla chr")
        vm.tapChip("Chrome")
        assertEquals("disinstalla Chrome", vm.ui.value.input)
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
        vm.onInputChange("ch")
        apps = apps + AppEntry("Chrome", "pkg.chrome", "pkg.Main", 0)
        vm.onAppsChanged()
        assertTrue("Chrome" in vm.ui.value.suggestions)
        assertEquals("ch", vm.ui.value.input)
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
            if (line == "widget") Reply(effect = UiEffect.ShowWidgetPage) else Reply.text("ok").also { slots = emptyList() }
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
    @Test
    fun ghost_uniqueCompletion_showsTheRestOfTheName() {
        val apps = listOf(AppEntry("Chrome", "c", "c.Main", 0), AppEntry("Calcolatrice", "k", "k.Main", 0))
        val vm = TerminalViewModel({ _, _ -> Reply() }, apps = { apps }, settings = settings)
        vm.onInputChange("chr")
        assertEquals("ome", vm.ui.value.ghost)
        vm.complete()
        assertEquals("Chrome", vm.ui.value.input)
        assertEquals("", vm.ui.value.ghost)
    }

    @Test
    fun ghost_emptyOrNothingToAdd_isEmpty() {
        val apps = listOf(AppEntry("Chrome", "c", "c.Main", 0))
        val vm = TerminalViewModel({ _, _ -> Reply() }, apps = { apps }, settings = settings)
        assertEquals("", vm.ui.value.ghost)
        vm.onInputChange("zzz")
        assertEquals("", vm.ui.value.ghost)
        vm.onInputChange("Chrome")
        assertEquals("", vm.ui.value.ghost)
    }

    @Test
    fun appsChanged_ghostFollowsTheCatalog() {
        var apps = listOf(AppEntry("Chrome", "c", "c.Main", 0))
        val vm = TerminalViewModel({ _, _ -> Reply() }, apps = { apps }, settings = settings)
        vm.onInputChange("chr")
        apps = emptyList()
        vm.onAppsChanged()
        assertEquals("", vm.ui.value.ghost)
    }

    @Test
    fun start_aliasShadowedByACommand_isReportedOnceAndKept() {
        val extras = TerminalExtras(aliasNames = { listOf("wa", "ls") })
        val vm = TerminalViewModel({ _, _ -> Reply() }, apps = { emptyList() }, settings = settings, extras = extras)
        vm.onHome()
        assertEquals(listOf(Messages.aliasShadowed("ls")), vm.ui.value.lines.map { it.text })
        assertEquals(
            "alias ls oscurato dal comando ls: togli-alias ls e ridefiniscilo con un altro nome",
            Messages.aliasShadowed("ls"),
        )
    }

    @Test
    fun start_noShadowedAlias_printsNothing() {
        val extras = TerminalExtras(aliasNames = { listOf("wa") })
        val vm = TerminalViewModel({ _, _ -> Reply() }, apps = { emptyList() }, settings = settings, extras = extras)
        assertEquals(emptyList<String>(), vm.ui.value.lines.map { it.text })
    }
}
