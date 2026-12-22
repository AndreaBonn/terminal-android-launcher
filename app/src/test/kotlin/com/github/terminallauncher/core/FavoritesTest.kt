package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesTest {
    private class MemoryUsage(var saved: List<UsageEntry> = emptyList()) : UsageStore {
        var inBackground = 0
        override fun load() = saved
        override fun save(entries: List<UsageEntry>) = true.also { saved = entries }
        override fun saveInBackground(entries: List<UsageEntry>) {
            inBackground++
            saved = entries
        }
    }

    private fun dispatcher(usage: UsageBook) = Dispatcher(
        apps = { emptyList() },
        services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
            NoShortcuts, NoWidgets.controller(), { true }, usage = usage),
    )

    private fun Dispatcher.run(vararg lines: String) = lines.map { handle(it, emptyList()) }.last()

    @Test
    fun parse_fav_isFavorites_andWithAnArgumentUnknown() {
        assertEquals(Command.Favorites, CommandParser.parse("fav"))
        assertEquals(Command.Favorites, CommandParser.parse("FAV"))
        assertEquals(Command.Unknown("fav ls"), CommandParser.parse("fav ls"))
    }

    @Test
    fun fav_noData_saysSo() {
        val reply = dispatcher(UsageBook()).run("fav")
        assertEquals(listOf("ancora nessun comando"), reply.lines.map { it.text })
        assertEquals(emptyList<Chip>(), reply.chips)
    }

    @Test
    fun fav_listsTopFiveWithAlignedColumns() {
        val usage = UsageBook()
        val d = dispatcher(usage)
        repeat(23) { d.run("calc 10*10") }
        repeat(3) { d.run("ls") }
        d.run("calc 2+2"); d.run("calc 2+2")
        d.run("aiuto")
        val reply = d.run("fav")
        assertEquals(
            listOf(
                "1  calc 10*10  (23)",
                "2  ls           (3)",
                "3  calc 2+2     (2)",
                "4  aiuto        (1)",
            ),
            reply.lines.drop(1).map { it.text },
        )
    }

    @Test
    fun fav_rowsCarryTheirLineAsAction_followingTapRun() {
        val d = dispatcher(UsageBook())
        repeat(3) { d.run("ls") }
        repeat(2) { d.run("tema ambra") }
        val reply = d.run("fav")
        assertEquals(
            "tocca una riga: i comandi che aprono o mostrano partono subito, gli altri si scrivono qui sotto e li confermi con Invio",
            reply.lines.first().text,
        )
        assertEquals(null, reply.lines.first().action)
        val rows = reply.lines.drop(1)
        assertEquals(listOf("ls", "tema ambra"), rows.map { it.action?.command })
        assertEquals(listOf(true, false), rows.map { it.action?.runsAtOnce })
        assertEquals(listOf("ls", "tema ambra"), rows.map { it.action?.label })
    }

    @Test
    fun failedLines_areNotCounted_succeededOnesAre() {
        val usage = UsageBook()
        val d = dispatcher(usage)
        d.run("apri xyz", "chrmoe", "chiama sconosciuto", "calc 2+", "boh uno due", "calc 2+2")
        assertEquals(listOf("calc 2+2"), usage.top(5).map { it.line })
    }

    @Test
    fun countedLine_isWrittenInTheBackground() {
        val store = MemoryUsage()
        dispatcher(UsageBook(store)).run("ls")
        assertEquals(listOf(UsageEntry("ls", 1)) to 1, store.saved to store.inBackground)
    }

    @Test
    fun fav_isNotCountedAndNeitherIsHistory() {
        val usage = UsageBook()
        val d = dispatcher(usage)
        d.run("ls", "fav", "fav", "cronologia", "history")
        assertEquals(listOf("ls"), usage.top(5).map { it.line })
    }

    @Test
    fun fav_chipsCarryTheLine_labelShowsTheCount() {
        val d = dispatcher(UsageBook())
        val reply = d.run("ls", "ls", "calc 3*3", "fav")
        assertEquals(listOf("ls", "calc 3*3"), reply.chips.map { it.text })
        assertEquals(listOf("ls", "calc 3*3"), reply.chips.map { it.label })
    }

    @Test
    fun counts_surviveANewBookOverTheSameStore() {
        val store = MemoryUsage()
        val d = dispatcher(UsageBook(store))
        d.run("ls", "ls", "calc 2+2")
        val after = dispatcher(UsageBook(store)).run("fav")
        assertEquals(listOf("1  ls        (2)", "2  calc 2+2  (1)"), after.lines.drop(1).map { it.text })
    }

    @Test
    fun clear_emptiesMemoryAndStore() {
        val store = MemoryUsage()
        val book = UsageBook(store)
        dispatcher(book).run("ls")
        assertTrue(book.clear())
        assertEquals(emptyList<UsageEntry>(), store.saved)
        assertEquals("ancora nessun comando", dispatcher(book).run("fav").lines.single().text)
    }

    @Test
    fun quickRun_fav_runsAtOnce_soItsChipsListThemAtOnce() {
        assertTrue(QuickRun.runsAtOnce("fav"))
        assertTrue(QuickRun.runsAtOnce("ls"))
        // the chip of a favorite follows the existing rule: whatsapp fills the prompt, aiuto runs
        assertFalse(QuickRun.runsAtOnce("whatsapp kasia"))
        assertTrue(QuickRun.runsAtOnce("aiuto"))
    }
}
