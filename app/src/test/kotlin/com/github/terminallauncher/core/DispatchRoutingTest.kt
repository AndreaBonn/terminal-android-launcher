package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DispatchRoutingTest {
    private val settings = MemorySettings()
    private val aliases = MemoryAliasStore()
    private val tailscale = AppEntry("Tailscale", "com.tailscale.ipn", "main", 0)
    private val chrome = AppEntry("Chrome", "com.android.chrome", "Main", 0)
    private val chromeWork = AppEntry("Chrome [lavoro]", "com.android.chrome", "Main", 10, ProfileKind.WORK)
    private val maps = AppEntry("Maps", "com.google.maps", "Maps", 0)
    private val sent = mutableListOf<VpnIntent>()
    private val dispatcher = Dispatcher(
        apps = { listOf(tailscale, maps, chromeWork, chrome) },
        services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, settings, aliases,
            NoShortcuts, NoWidgets.controller(), { sent += it; true }),
    )
    private fun run(line: String) = dispatcher.handle(line, emptyList())
    private fun texts(line: String) = run(line).lines.map { it.text }

    @Test fun dispatch_theme_updatesSettings() {
        run("tema ambra")
        assertEquals("ambra", settings.current.theme)
    }
    @Test fun dispatch_prompt_updatesSettings() {
        run("prompt hello")
        assertEquals("hello", settings.current.prompt)
    }
    @Test fun dispatch_boot_updatesSettings() {
        run("avvio si")
        assertEquals(true, settings.current.bootEffect)
    }
    @Test fun dispatch_alias_savesDefinition() {
        run("alias ts=tailscale")
        assertEquals(AliasTarget.App("tailscale"), aliases.book.entries["ts"])
    }
    @Test fun dispatch_shortcut_reportsHomeRequirement() {
        assertEquals(listOf("scorciatoie disponibili solo con Terminal Launcher come Home (impostazioni home)"), texts("sc"))
    }
    @Test fun dispatch_widget_togglesPanel() {
        assertEquals(UiEffect.ShowWidgetPage, run("widget").effect)
    }
    @Test fun dispatch_vpn_sendsConnectIntent() {
        run("vpn su")
        assertEquals(listOf(VpnIntent("com.tailscale.ipn.CONNECT_VPN", "com.tailscale.ipn")), sent)
    }
    @Test fun dispatch_help_returnsGeneralPage() {
        assertEquals(HelpTexts.GENERAL, texts("aiuto"))
    }
    @Test fun dispatch_helpSystem_returnsSystemPage() {
        assertEquals(HelpTexts.SYSTEM, texts("aiuto sistema"))
    }
    @Test fun dispatch_emptyHistory_reportsEmpty() {
        assertEquals(listOf("cronologia vuota"), texts("cronologia"))
    }

    @Test fun dispatch_historyShowsOnlyTheLast30WithTheirRealNumbers() {
        val history = (1..45).map { "cmd$it" }
        val lines = dispatcher.handle("cronologia", history).lines.drop(1).map { it.text }
        assertEquals(30, lines.size)
        assertEquals("16  cmd16", lines.first())
        assertEquals("45  cmd45", lines.last())
    }
    @Test fun dispatch_shortHistory_isShownWhole() {
        val lines = dispatcher.handle("history", listOf("a", "b")).lines.drop(1).map { it.text }
        assertEquals(listOf("1  a", "2  b"), lines)
    }
    @Test fun dispatch_unaliasOfAShadowedName_stillRemovesIt() {
        aliases.save(AliasBook(mapOf("ls" to AliasTarget.App("files"))))
        assertEquals(listOf(Messages.aliasRemoved("ls")), texts("togli-alias ls"))
        assertEquals(emptyMap<String, AliasTarget>(), aliases.book.entries)
    }

    @Test fun dispatch_appWithoutFilter_listsEverythingAlphabetically() {
        assertEquals(listOf("1  Chrome", "2  Chrome [lavoro]", "3  Maps", "4  Tailscale"), texts("app").drop(1))
        assertEquals(texts("app"), texts("ls"))
    }
    @Test fun dispatch_appWithFilter_listsOnlyTheMatches() {
        assertEquals(listOf("1  Chrome", "2  Chrome [lavoro]"), texts("ls CHR").drop(1))
        assertEquals(listOf("3  Maps"), texts("app com.google").drop(1))
    }
    @Test fun dispatch_appFilterWithoutMatches_saysSo() {
        val reply = run("ls zzz")
        assertEquals(listOf("nessuna app contiene \"zzz\""), reply.lines.map { it.text })
        assertEquals(listOf(LineKind.OUTPUT), reply.lines.map { it.kind })
        assertEquals(listOf(null), reply.lines.map { it.app })
    }
    @Test fun dispatch_listedLines_carryTheirAppReference() {
        val lines = run("app").lines.drop(1)
        assertEquals(listOf(chrome, chromeWork, maps, tailscale).map { AppRef(it.packageName, it.activityName, it.userSerial) }, lines.map { it.app })
    }
    @Test fun dispatch_otherOutput_carriesNoAppReference() {
        assertEquals(listOf(null, null), dispatcher.handle("cronologia", listOf("ls")).lines.map { it.app })
        assertEquals(HelpTexts.GENERAL.map { null }, run("aiuto").lines.map { it.app })
    }
    @Test fun dispatch_openingAnApp_carriesNoAppReference() {
        assertEquals(listOf(null), run("tailscale").lines.map { it.app })
    }

    @Test fun info_alone_showsAMenu() {
        val reply = run("info")
        assertEquals(
            listOf(
                "info <app>: informazioni dell'app",
                "scrivi info e il nome dell'app, per esempio: info chrome",
                "per l'elenco delle app scrivi ls",
            ),
            reply.lines.map { it.text },
        )
        assertEquals(listOf(LineKind.OUTPUT, LineKind.OUTPUT, LineKind.OUTPUT), reply.lines.map { it.kind })
    }
    @Test fun appCommands_alone_showAMenuNotAnError() {
        listOf("apri", "disinstalla", "INFO").forEach { line ->
            val lines = run(line).lines
            assertEquals(line, LineKind.OUTPUT, lines.first().kind)
            assertEquals(line, "per l'elenco delle app scrivi ls", lines.last().text)
        }
    }
    @Test fun unalias_alone_showsAMenuThatPointsToAlias() {
        assertEquals(
            listOf("togli-alias <alias>: toglie un alias", "scrivi togli-alias e il nome dell'alias; per vederli scrivi alias"),
            texts("togli-alias"),
        )
    }
    @Test fun badArguments_stayErrors() {
        assertEquals(listOf(Messages.commandNotFound("alias wa=")), texts("alias wa="))
        assertEquals(LineKind.ERROR, run("cronologia altro").lines.first().kind)
    }
}
