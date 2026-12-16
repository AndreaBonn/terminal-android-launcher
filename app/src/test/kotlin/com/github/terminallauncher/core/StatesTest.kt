package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatesTest {
    private fun app(label: String) = AppEntry(label, "pkg.${label.lowercase()}", "pkg.Main", 0)

    private val dispatcher = Dispatcher(
        apps = { listOf(app("Chrome"), app("Calendar"), app("Camera"), app("Clock"), app("Maps")) },
        services = Services(
            opener = { TerminalLine("opened") },
            profiles = NoProfiles,
            system = NoSystem,
            settings = MemorySettings(),
            aliases = MemoryAliasStore(),
            shortcuts = NoShortcuts,
            widgets = NoWidgets.controller(),
            vpn = { false },
        ),
    )

    private fun run(line: String) = dispatcher.handle(line, listOf(line))

    @Test
    fun emptyLine_printsNothingAndNoError() {
        val reply = run("")
        assertTrue(reply.lines.isEmpty())
        assertEquals(false, reply.clearScreen)
    }

    @Test
    fun appNotFound_suggestsAtMostThreeClosestApps() {
        val texts = run("xyzcamera").lines.map { it.text }
        assertEquals(Messages.appNotFound("xyzcamera"), texts.first())
        assertTrue(texts.toString(), texts.size == 2 && texts[1].startsWith(Messages.SUGGESTIONS_PREFIX))
        val suggested = texts[1].removePrefix(Messages.SUGGESTIONS_PREFIX).split(", ")
        assertEquals(3, suggested.size)
        assertEquals("Camera", suggested.first())
    }

    @Test
    fun severalWordsWithoutAnyMatch_isCommandNotFound() {
        val reply = run("ls -la")
        assertEquals(listOf(Messages.commandNotFound("ls")), reply.lines.map { it.text })
        assertEquals(LineKind.ERROR, reply.lines.single().kind)
    }
}
