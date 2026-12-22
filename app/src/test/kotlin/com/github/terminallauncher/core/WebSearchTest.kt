package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WebSearchTest {
    private val viewed = mutableListOf<String>()
    private var accepted = true
    private val system = object : SystemActions by NoSystem {
        override fun view(link: LinkIntent) = accepted.also { viewed += link.uri }
    }
    private val dispatcher = Dispatcher({ emptyList() }, Services(
        opener = { TerminalLine("") }, profiles = NoProfiles, system = system,
        settings = MemorySettings(), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
        widgets = NoWidgets.controller(), vpn = { false },
    ))
    private fun run(line: String) = dispatcher.handle(line, emptyList()).lines.map { it.text }

    @Test fun search_encodesQuery() {
        run("cerca a&b=c #1")
        assertEquals(listOf("https://www.google.com/search?q=a%26b%3Dc+%231"), viewed)
    }
    @Test fun search_withoutBrowser_reportsError() {
        accepted = false
        assertEquals(listOf("nessun browser per la ricerca"), run("cerca prova"))
    }
    @Test fun search_withoutQuery_showsUsage() {
        assertEquals(listOf("uso: cerca <testo>"), run("cerca"))
    }
}
