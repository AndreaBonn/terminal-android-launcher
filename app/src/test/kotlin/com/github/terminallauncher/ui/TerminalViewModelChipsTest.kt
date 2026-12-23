package com.github.terminallauncher.ui

import com.github.terminallauncher.core.Chip
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.WidgetSlot
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalViewModelChipsTest {
    private val settings = MutableStateFlow(LauncherSettings())
    private val chips = listOf(Chip("1 wa Kasia", "rm alert 1"), Chip("tutto", "rm alert tutto"))

    private fun viewModel(runs: MutableList<String> = mutableListOf()) =
        TerminalViewModel({ line, _ -> runs += line; if (line == "rm alert") Reply(chips = chips) else Reply.text("ok") }, { emptyList() }, settings)

    @Test fun replyChips_areShownWithTheirOwnLabelAndText() {
        val vm = viewModel()
        vm.onInputChange("rm alert")
        vm.submit()
        assertEquals(chips, vm.ui.value.chips)
    }

    @Test fun tapOnAChip_putsItsTextInThePromptAndWaitsForEnter() {
        val runs = mutableListOf<String>()
        val vm = viewModel(runs)
        vm.onInputChange("rm alert"); vm.submit()
        vm.tapChip("rm alert 1")
        assertEquals("rm alert 1", vm.ui.value.input)
        assertEquals(listOf("rm alert"), runs)
        vm.submit()
        assertEquals(listOf("rm alert", "rm alert 1"), runs)
    }

    @Test fun typing_dropsTheReplyChips_andTheNextReplyWithoutChipsLeavesNone() {
        val vm = viewModel()
        vm.onInputChange("rm alert"); vm.submit()
        vm.onInputChange("a")
        assertEquals(emptyList<Chip>(), vm.ui.value.chips)
        vm.onInputChange("rm alert"); vm.submit()
        vm.onInputChange("x"); vm.submit()
        assertEquals(emptyList<Chip>(), vm.ui.value.chips)
    }

    @Test fun typingWidgetSpace_showsTheSubcommandChips_andTappingOneLeavesItInThePrompt() {
        val runs = mutableListOf<String>()
        val vm = viewModel(runs)
        vm.onInputChange("widget ")
        assertEquals(listOf("aggiungi", "dimensione", "sposta", "rimuovi", "pulisci"), vm.ui.value.suggestions)
        vm.tapChip("aggiungi")
        assertEquals("widget aggiungi ", vm.ui.value.input)
        assertEquals(emptyList<String>(), runs)
    }

    @Test fun typingWidgetRimuoviSpace_showsNumberedChips_andTappingOneFillsThePromptWithoutRunning() {
        val runs = mutableListOf<String>()
        val slots = listOf(WidgetSlot(7, "com.clock/.W", 100), WidgetSlot(8, "com.maps/.W", 100))
        val vm = TerminalViewModel({ line, _ -> runs += line; Reply.text("ok") }, { emptyList() }, settings, TerminalExtras(widgetSlots = { slots }))
        vm.onInputChange("widget rimuovi ")
        assertEquals(listOf("1 widget non più installato (com.clock)", "2 widget non più installato (com.maps)"), vm.ui.value.suggestions)
        vm.tapChip("2 widget non più installato (com.maps)")
        assertEquals("widget rimuovi 2", vm.ui.value.input)
        assertEquals(emptyList<String>(), runs)
    }
}
