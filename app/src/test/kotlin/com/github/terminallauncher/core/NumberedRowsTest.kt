package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberedRowsTest {
    private fun texts(lines: List<TerminalLine>) = lines.map { it.text }

    @Test
    fun aFlatList_isNumberedFromOneWithoutIndent() {
        val lines = NumberedRows.format(listOf(NumberedRows.Group(null, listOf("Meteo", "Orologio").map { item(it) })))
        assertEquals(listOf("1  Meteo", "2  Orologio"), texts(lines))
    }

    @Test
    fun nineItems_needOneDigit() {
        val lines = NumberedRows.format(listOf(NumberedRows.Group(null, (1..9).map { item("v$it") })))
        assertEquals("1  v1", lines.first().text)
        assertEquals("9  v9", lines.last().text)
    }

    @Test
    fun tenOrMoreItems_alignNumbersToTheRight() {
        val lines = NumberedRows.format(listOf(NumberedRows.Group(null, (1..10).map { item("v$it") })))
        assertEquals(" 1  v1", lines.first().text)
        assertEquals(" 9  v9", lines[8].text)
        assertEquals("10  v10", lines.last().text)
    }

    @Test
    fun aHeader_isPrintedFlushAndItsItemsAreIndentedUnderIt() {
        val groups = listOf(
            NumberedRows.Group("Orologio", listOf(item("Sveglia 4x2"), item("Mondo 2x2"))),
            NumberedRows.Group("Ricerca", listOf(item("Ricerca"))),
        )
        assertEquals(
            listOf("Orologio", "  1  Sveglia 4x2", "  2  Mondo 2x2", "Ricerca", "  3  Ricerca"),
            texts(NumberedRows.format(groups)),
        )
    }

    @Test
    fun numbersContinueAcrossGroups_andAlignToTheWidestOfTheWholeList() {
        val groups = listOf(
            NumberedRows.Group("A", (1..9).map { item("a$it") }),
            NumberedRows.Group("B", listOf(item("b1"), item("b2"))),
        )
        val lines = texts(NumberedRows.format(groups))
        assertEquals("   1  a1", lines[1])
        assertEquals("  10  b1", lines[11])
        assertEquals("  11  b2", lines.last())
    }

    @Test
    fun theGuide_isTheFirstLineAndNotNumbered() {
        val lines = NumberedRows.format(listOf(NumberedRows.Group(null, listOf(item("Meteo")))), guide = "tocca una riga o scrivi widget aggiungi <n>")
        assertEquals(listOf("tocca una riga o scrivi widget aggiungi <n>", "1  Meteo"), texts(lines))
        assertNull(lines.first().action)
    }

    @Test
    fun explicitNumbers_keepTheirValueAndSetTheWidth() {
        val lines = NumberedRows.format(listOf(NumberedRows.Group(null, listOf(item("Ricerca", number = 12), item("Ricerca 2x1", number = 7)))))
        assertEquals(listOf("12  Ricerca", " 7  Ricerca 2x1"), texts(lines))
    }

    @Test
    fun eachItemRow_carriesItsOwnActionAndHeadersCarryNone() {
        val run = LineAction(command = "widget aggiungi 1", runsAtOnce = true, label = "Aggiungi Meteo")
        val groups = listOf(NumberedRows.Group("Meteo", listOf(item("Meteo", run), item("Note"))))
        val lines = NumberedRows.format(groups)
        assertNull(lines[0].action)
        assertEquals(run, lines[1].action)
        assertNull(lines[2].action)
    }

    @Test
    fun emptyList_givesOnlyTheGuideOrNothing() {
        assertEquals(emptyList<TerminalLine>(), NumberedRows.format(emptyList()))
        assertEquals(emptyList<TerminalLine>(), NumberedRows.format(listOf(NumberedRows.Group("Vuoto", emptyList()))))
        assertEquals(listOf("guida"), texts(NumberedRows.format(emptyList(), guide = "guida")))
    }

    @Test
    fun linesAreOutputKind() {
        val lines = NumberedRows.format(listOf(NumberedRows.Group("H", listOf(item("x")))), guide = "g")
        assertEquals(listOf(LineKind.OUTPUT), lines.map { it.kind }.distinct())
    }

    private fun item(text: String, action: LineAction? = null, number: Int? = null) = NumberedRows.Item(text, action, number)

    @Test
    fun appItem_keepsItsAppForTheIcon() {
        val app = AppRef("com.android.chrome", "Main", 0)
        val lines = NumberedRows.format(listOf(NumberedRows.Group(null, listOf(NumberedRows.Item("Chrome", app = app)))))
        assertEquals(app, lines.single().app)
    }
}
