package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorRoutingTest {
    private val opened = mutableListOf<AppEntry>()
    private val apps = listOf(AppEntry("Calcolatrice", "calc.app", "Main", 0), AppEntry("Calcio Live", "calcio.app", "Main", 0))
    private val facts = SystemFacts("Google", "Pixel", "17", 37, BatteryFacts(87, true), 1_000_000_000, 2_000_000_000, 0)
    private val dispatcher = Dispatcher({ apps }, Services(
        { opened.add(it); TerminalLine(it.label) }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
        NoShortcuts, NoWidgets.controller(), { true }, systemInfo = SystemInfoSource { facts },
    ))
    private fun texts(line: String) = dispatcher.handle(line, emptyList()).lines.map { it.text }

    @Test fun calcEvaluatesExpressions() {
        assertEquals(listOf("= 4"), texts("calc 2+2"))
        assertEquals(listOf("= 6"), texts("calc \"2 * 3\""))
        assertEquals(listOf("divisione per zero"), texts("calc 5/0"))
    }
    @Test fun calcAloneListsMatchingApps() {
        assertEquals(Command.Open("calc"), CommandParser.parse("calc"))
        val result = texts("calc")
        assertTrue(result.any { it.contains("Calcolatrice") })
        assertTrue(result.any { it.contains("Calcio Live") })
        assertTrue(opened.isEmpty())
    }
    @Test fun sysinfoDisplaysFacts() {
        assertEquals(formatSystemFacts(facts), texts("sysinfo"))
        assertTrue(Completer.complete("sysi", emptyList()).candidates.contains("sysinfo"))
        assertTrue(HelpTexts.page("calc")!!.any { it.contains("calc") && it.contains("espressione") })
    }
}
