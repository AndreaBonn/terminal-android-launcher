package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryClearTest {
    @Test
    fun parse_historyAlone_isHistory() {
        assertEquals(Command.History, CommandParser.parse("cronologia"))
    }

    @Test
    fun parse_historyPulisci_isClearHistory() {
        assertEquals(Command.ClearHistory, CommandParser.parse("cronologia pulisci"))
        assertEquals(Command.ClearHistory, CommandParser.parse("Cronologia PULISCI"))
    }

    @Test
    fun parse_historyWithOtherWord_isUnknown() {
        assertEquals(Command.Unknown("cronologia tutto"), CommandParser.parse("cronologia tutto"))
    }

    @Test
    fun dispatch_clearHistory_confirmsAndAsksTheScreenToClear() {
        val dispatcher = Dispatcher(
            apps = { emptyList() },
            services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
                NoShortcuts, NoWidgets.controller(), { true }),
        )
        val reply = dispatcher.handle("cronologia pulisci", emptyList())
        // The screen prints the outcome, which only it knows: cleared, or not written to the phone
        assertEquals(emptyList<TerminalLine>(), reply.lines)
        assertEquals(UiEffect.ClearHistory, reply.effect)
    }

    @Test
    fun quickRun_opensAndShows_runAtOnce() {
        listOf("chrome", "apri maps", "info chrome", "impostazioni wifi", "aiuto", "cronologia", "app").forEach {
            assertTrue(it, QuickRun.runsAtOnce(it))
        }
    }

    @Test
    fun quickRun_changesAndBrokenLines_wait() {
        listOf("disinstalla chrome", "cronologia pulisci", "alias g=https://x.org", "tema ambra", "pulisci", "info", "")
            .forEach { assertFalse(it, QuickRun.runsAtOnce(it)) }
    }

    @Test
    fun voiceGate_clearHistory_waitsInThePrompt() {
        assertEquals(VoiceAction.Fill("cronologia pulisci"), VoiceGate.decide("cronologia pulisci"))
    }
}
