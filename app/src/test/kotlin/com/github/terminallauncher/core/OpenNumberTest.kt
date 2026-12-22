package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenNumberTest {
    private val tailscale = AppEntry("Tailscale", "com.tailscale.ipn", "main", 0)
    private val chrome = AppEntry("Chrome", "com.android.chrome", "Main", 0)
    private val maps = AppEntry("Maps", "com.google.maps", "Maps", 0)

    private fun dispatcher(vararg apps: AppEntry) = Dispatcher(
        apps = { apps.toList() },
        services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
            NoShortcuts, NoWidgets.controller(), { true }),
    )

    private fun Dispatcher.run(line: String) = handle(line, emptyList())

    @Test
    fun apriNumber_opensTheAppOfTheFullList() {
        val d = dispatcher(tailscale, maps, chrome)
        assertEquals(listOf("→ Chrome"), d.run("apri 1").lines.map { it.text })
        assertEquals(listOf("→ Maps"), d.run("apri 2").lines.map { it.text })
        assertEquals(listOf("→ Tailscale"), d.run("APRI 3").lines.map { it.text })
    }

    @Test
    fun apriNumber_matchesTheNumberShownByAFilteredLs() {
        val d = dispatcher(tailscale, maps, chrome)
        assertEquals("2  Maps", d.run("ls maps").lines.last().text)
        assertEquals(listOf("→ Maps"), d.run("apri 2").lines.map { it.text })
    }

    @Test
    fun apriNumber_anAppNamedLikeTheNumberWins() {
        val three = AppEntry("3", "com.example.three", "Main", 0)
        val d = dispatcher(tailscale, maps, chrome, three)
        assertEquals(listOf("→ 3"), d.run("apri 3").lines.map { it.text })
        // the number still works for the others: the list is 3, Chrome, Maps, Tailscale (no app is named "2")
        assertEquals(listOf("→ Chrome"), d.run("apri 2").lines.map { it.text })
    }

    @Test
    fun apriNumber_outOfRange_saysTheRange() {
        val d = dispatcher(tailscale, maps, chrome)
        for (line in listOf("apri 4", "apri 0", "apri 99999999999999999999")) {
            val reply = d.run(line)
            assertEquals(listOf("numero fuori lista: scegli da 1 a 3"), reply.lines.map { it.text })
            assertEquals(listOf(LineKind.ERROR), reply.lines.map { it.kind })
        }
    }

    @Test
    fun apriNumber_noApps_saysTheListIsEmpty() {
        val reply = dispatcher().run("apri 1")
        assertEquals(listOf("nessuna app nella lista"), reply.lines.map { it.text })
        assertEquals(listOf(LineKind.ERROR), reply.lines.map { it.kind })
    }

    @Test
    fun apriNumber_onlyAfterApri_aBareNumberIsNotAListPosition() {
        val d = dispatcher(tailscale, maps, chrome)
        assertEquals(listOf("→ Maps"), d.run("apri 2").lines.map { it.text })
        assertEquals(false, d.run("2").lines.any { it.text.startsWith("→") })
    }

    @Test
    fun apriName_stillOpensByName() {
        assertEquals(listOf("→ Maps"), dispatcher(tailscale, maps, chrome).run("apri maps").lines.map { it.text })
    }
}
