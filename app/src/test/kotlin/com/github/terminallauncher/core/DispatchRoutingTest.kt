package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DispatchRoutingTest {
    private val settings = MemorySettings()
    private val aliases = MemoryAliasStore()
    private val tailscale = AppEntry("Tailscale", "com.tailscale.ipn", "main", 0)
    private val sent = mutableListOf<VpnIntent>()
    private val dispatcher = Dispatcher(
        apps = { listOf(tailscale) },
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
        assertEquals(UiEffect.ToggleWidgets, run("widget").effect)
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
        val lines = dispatcher.handle("cronologia", history).lines.map { it.text }
        assertEquals(30, lines.size)
        assertEquals("16  cmd16", lines.first())
        assertEquals("45  cmd45", lines.last())
    }
    @Test fun dispatch_shortHistory_isShownWhole() {
        val lines = dispatcher.handle("history", listOf("a", "b")).lines.map { it.text }
        assertEquals(listOf("1  a", "2  b"), lines)
    }
    @Test fun dispatch_unaliasOfAShadowedName_stillRemovesIt() {
        aliases.save(AliasBook(mapOf("ls" to AliasTarget.App("files"))))
        assertEquals(listOf(Messages.aliasRemoved("ls")), texts("togli-alias ls"))
        assertEquals(emptyMap<String, AliasTarget>(), aliases.book.entries)
    }
}
