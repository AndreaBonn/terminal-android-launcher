package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandMenuTest {
    private fun texts(lines: List<TerminalLine>) = lines.map { it.text }

    @Test
    fun widgetEntry_hasAGuideAndOneNumberedRowPerSubcommand() {
        val lines = CommandMenu.lines(CommandTable.widget)
        assertEquals(
            listOf(
                "tocca una riga o scrivi widget <scelta>",
                "1  aggiungi [nome|n] [LxA]",
                "2  dimensione <n> [LxA]",
                "3  sposta <n> <pagina>",
                "4  rimuovi <n>",
                "5  pulisci",
                "6  stato",
            ),
            texts(lines),
        )
    }

    @Test
    fun widgetEntry_everyRowFillsThePrompt_onlyTheReadOnlyStatusRunsAtOnce() {
        val actions = CommandMenu.lines(CommandTable.widget).drop(1).map { it.action }
        assertEquals(
            listOf(
                LineAction("widget aggiungi ", false, "aggiungi"),
                LineAction("widget dimensione ", false, "dimensione"),
                LineAction("widget sposta ", false, "sposta"),
                LineAction("widget rimuovi ", false, "rimuovi"),
                LineAction("widget pulisci", false, "pulisci"),
                LineAction("widget stato", true, "stato"),
            ),
            actions,
        )
    }

    @Test
    fun guideLine_isNotTappable() {
        assertEquals(null, CommandMenu.lines(CommandTable.widget).first().action)
    }

    /** A subcommand with no argument that [TapRun] runs at once keeps that decision; one needing an argument waits. */
    @Test
    fun fakeEntry_followsTapRunAndFreeArgumentWaitsInThePrompt() {
        val fake = CommandSpec(
            name = "aiuto",
            synonyms = emptyList(),
            args = listOf(
                ArgNode.Word("aggiungi"),
                ArgNode.Word("cerca", next = ArgNode.FreeText("<testo>")),
            ),
            help = "fake",
        )
        val lines = CommandMenu.lines(fake)
        assertEquals(listOf("tocca una riga o scrivi aiuto <scelta>", "1  aggiungi", "2  cerca <testo>"), texts(lines))
        assertEquals(LineAction("aiuto aggiungi", true, "aggiungi"), lines[1].action)
        assertEquals(LineAction("aiuto cerca ", false, "cerca"), lines[2].action)
    }

    @Test
    fun fakeEntry_choiceValuesAreRowsOfTheirOwn() {
        val fake = CommandSpec(
            name = "aiuto",
            synonyms = emptyList(),
            args = listOf(ArgNode.Choice(listOf("rm", "widget"))),
            help = "fake",
        )
        val lines = CommandMenu.lines(fake)
        assertEquals(listOf("tocca una riga o scrivi aiuto <scelta>", "1  rm", "2  widget"), texts(lines))
        assertEquals(LineAction("aiuto rm", true, "rm"), lines[1].action)
        assertEquals(LineAction("aiuto widget", true, "widget"), lines[2].action)
    }

    @Test
    fun entryWithoutArguments_isJustTheGuide() {
        val bare = CommandSpec(name = "aiuto", synonyms = emptyList(), args = emptyList(), help = "fake")
        assertEquals(1, CommandMenu.lines(bare).size)
    }

    @Test
    fun dynamicArgument_isOneRowPerValueWithItsNoteAndWaitsInThePrompt() {
        val spec = CommandSpec(name = "tema", synonyms = emptyList(), args = listOf(ArgNode.Dynamic(ValueSource.THEMES)), help = "fake")
        val lines = CommandMenu.lines(spec) { listOf(MenuValue("verde", "(attuale)"), MenuValue("ambra")) }
        assertEquals(listOf("tocca una riga e conferma con Invio, o scrivi tema <scelta>", "1  verde (attuale)", "2  ambra"), texts(lines))
        assertEquals(LineAction("tema verde", false, "verde"), lines[1].action)
        assertEquals(LineAction("tema ambra", false, "ambra"), lines[2].action)
    }

    @Test
    fun dynamicArgument_withoutValues_isJustTheGuide() {
        val spec = CommandSpec(name = "tema", synonyms = emptyList(), args = listOf(ArgNode.Dynamic(ValueSource.THEMES)), help = "fake")
        assertEquals(1, CommandMenu.lines(spec).size)
    }

    @Test
    fun rmEntry_isOneRowThatWaitsForItsArgument() {
        val lines = CommandMenu.lines(CommandTable.remove)
        assertEquals(listOf("tocca una riga e conferma con Invio, o scrivi rm <scelta>", "1  alert [tutto]"), texts(lines))
        assertEquals(LineAction("rm alert ", false, "alert"), lines[1].action)
    }
}
