package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MessagesSpecTest {
    private val dispatcher = Dispatcher(
        apps = { emptyList() },
        services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(),
            MemoryAliasStore(), NoShortcuts, NoWidgets.controller(), { false }),
    )
    private fun texts(line: String) = dispatcher.handle(line, emptyList()).lines.map { it.text }

    @Test fun dispatch_unknownCommand_printsSpecifiedMessage() {
        assertEquals(listOf("comando non trovato: profilo vola (aiuto)"), texts("profilo vola"))
    }
    @Test fun dispatch_missingAliasApp_printsSpecifiedMessage() {
        texts("alias wa=whatsapp")
        assertEquals(listOf("alias wa: app non installata"), texts("wa"))
    }
    @Test fun dispatch_unknownApp_printsSpecifiedMessage() {
        assertEquals(listOf("app non trovata: xyz (scrivi app per l'elenco)"), texts("xyz"))
    }
    @Test fun dispatch_aliasWithPassword_printsSpecifiedRejection() {
        assertEquals(listOf("alias rifiutato: niente password nel link: la chiede l'app che lo apre"), texts("alias nas=https://u:pw@nas.local"))
    }
    @Test fun dispatch_unhandledLink_printsSpecifiedMessage() {
        texts("alias nas=ssh://bonn@nas.local")
        assertEquals(listOf("nessuna app apre questo link: ssh://bonn@nas.local"), texts("nas"))
    }

}
