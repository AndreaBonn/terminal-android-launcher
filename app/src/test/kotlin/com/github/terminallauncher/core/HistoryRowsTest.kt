package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryRowsTest {
    private val guide = "tocca una riga: i comandi che aprono o mostrano partono subito, gli altri si scrivono qui sotto e li confermi con Invio"
    private val dispatcher = Dispatcher(
        apps = { emptyList() },
        services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
            NoShortcuts, NoWidgets.controller(), { true }),
    )

    private fun history(vararg lines: String) = dispatcher.handle("cronologia", lines.toList())

    @Test
    fun cronologia_rowsAreNumberedUnderAGuide() {
        assertEquals(listOf(guide, "1  ls", "2  tema ambra"), history("ls", "tema ambra").lines.map { it.text })
    }

    @Test
    fun cronologia_aLineThatShowsRunsAtOnce_aLineThatChangesWaitsInThePrompt() {
        val rows = history("ls", "tema ambra", "alias x=y").lines.drop(1)
        assertEquals(listOf("ls", "tema ambra", "alias x=y"), rows.map { it.action?.command })
        assertEquals(listOf(true, false, false), rows.map { it.action?.runsAtOnce })
        assertEquals(listOf("ls", "tema ambra", "alias x=y"), rows.map { it.action?.label })
    }

    @Test
    fun cronologia_theGuideIsNotATapTarget() {
        assertEquals(null, history("ls").lines.first().action)
    }

    @Test
    fun cronologia_longHistory_keepsTheRealNumbersOfTheLast30() {
        val lines = history(*(1..45).map { "cmd$it" }.toTypedArray()).lines
        assertEquals(31, lines.size)
        assertEquals("16  cmd16", lines[1].text)
        assertEquals("45  cmd45", lines.last().text)
        assertEquals("cmd16", lines[1].action?.command)
    }

    @Test
    fun cronologia_numbersOfDifferentWidthAreRightAligned() {
        val lines = history(*(1..10).map { "cmd$it" }.toTypedArray()).lines.map { it.text }
        assertEquals(" 9  cmd9", lines[9])
        assertEquals("10  cmd10", lines[10])
    }

    @Test
    fun cronologia_empty_hasNoGuide() {
        assertEquals(listOf("cronologia vuota"), history().lines.map { it.text })
    }
}
