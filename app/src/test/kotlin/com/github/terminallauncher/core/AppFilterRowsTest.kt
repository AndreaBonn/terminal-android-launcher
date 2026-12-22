package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AppFilterRowsTest {
    private val tailscale = AppEntry("Tailscale", "com.tailscale.ipn", "main", 0)
    private val chrome = AppEntry("Chrome", "com.android.chrome", "Main", 0)
    private val chromeWork = AppEntry("Chrome [lavoro]", "com.android.chrome", "Main", 10, ProfileKind.WORK)
    private val maps = AppEntry("Maps", "com.google.maps", "Maps", 0)
    private val guide = "tocca un'app per aprirla, o scrivi apri <n>"
    private val dispatcher = Dispatcher(
        apps = { listOf(tailscale, maps, chromeWork, chrome) },
        services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
            NoShortcuts, NoWidgets.controller(), { true }),
    )

    private fun run(line: String) = dispatcher.handle(line, emptyList())

    @Test
    fun ls_listsNumberedRowsUnderAGuideLine() {
        assertEquals(
            listOf(guide, "1  Chrome", "2  Chrome [lavoro]", "3  Maps", "4  Tailscale"),
            run("ls").lines.map { it.text },
        )
        assertEquals(run("ls").lines, run("app").lines)
    }

    @Test
    fun ls_everyRowOpensItsAppAtOnce() {
        val rows = run("ls").lines.drop(1)
        assertEquals(
            listOf("apri Chrome", "apri Chrome [lavoro]", "apri Maps", "apri Tailscale"),
            rows.map { it.action?.command },
        )
        assertEquals(listOf(true, true, true, true), rows.map { it.action?.runsAtOnce })
        assertEquals(listOf("Chrome", "Chrome [lavoro]", "Maps", "Tailscale"), rows.map { it.action?.label })
    }

    @Test
    fun ls_rowActionsReallyOpenTheirOwnApp() {
        val rows = run("ls").lines.drop(1)
        val opened = rows.map { run(it.action!!.command).lines.single().text }
        assertEquals(listOf("→ Chrome", "→ Chrome [lavoro]", "→ Maps", "→ Tailscale"), opened)
    }

    @Test
    fun ls_rowsKeepTheirIconAndTheGuideHasNone() {
        val lines = run("ls").lines
        assertEquals(null, lines.first().app)
        assertEquals(null, lines.first().action)
        assertEquals(
            listOf(chrome, chromeWork, maps, tailscale).map { AppRef(it.packageName, it.activityName, it.userSerial) },
            lines.drop(1).map { it.app },
        )
    }

    @Test
    fun lsFiltered_showsTheNumbersOfTheFullList() {
        assertEquals(listOf(guide, "3  Maps"), run("ls maps").lines.map { it.text })
        assertEquals(listOf(guide, "1  Chrome", "2  Chrome [lavoro]"), run("ls chr").lines.map { it.text })
        assertEquals("apri Maps", run("ls maps").lines.last().action?.command)
    }

    @Test
    fun lsFiltered_numbersOfDifferentWidthAreRightAligned() {
        val many = (1..12).map { AppEntry("App%02d".format(it), if (it in 9..10) "grp.p$it" else "pkg.a$it", "Main", 0) }
        val d = Dispatcher(
            apps = { many },
            services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
                NoShortcuts, NoWidgets.controller(), { true }),
        )
        assertEquals(listOf(guide, " 9  App09", "10  App10"), d.handle("ls grp", emptyList()).lines.map { it.text })
    }
}
