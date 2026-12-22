package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SystemCommandTest {
    private val chrome = AppEntry("Chrome", "com.android.chrome", "com.google.Main", 0)
    private val calendar = AppEntry("Calendar", "com.google.android.calendar", "com.android.calendar.All", 0)
    private val camera = AppEntry("Camera", "com.android.camera2", "com.android.camera.CameraLauncher", 0)

    private class FakeSystem(var result: Boolean = true, var uninstall: UninstallResult = UninstallResult.CONFIRMING) :
        SystemActions {
        val calls = mutableListOf<String>()
        override fun appInfo(app: AppEntry) = result.also { calls += "info ${app.packageName}" }
        override fun uninstall(app: AppEntry) = uninstall.also { calls += "uninstall ${app.packageName}" }
        override fun openSettings(page: SettingsPage) = result.also { calls += "settings $page" }
        override fun view(link: LinkIntent) = result.also { calls += "view ${link.uri}" }
        override fun navigate(request: NavigationRequest): String? = null
        override fun clock(request: ClockRequest) = false
    }

    private val system = FakeSystem()
    private val dispatcher = Dispatcher(
        apps = { listOf(chrome, calendar, camera) },
        services = Services(
            opener = { TerminalLine("opened") },
            profiles = NoProfiles,
            system = system,
            settings = MemorySettings(),
            aliases = MemoryAliasStore(),
            shortcuts = NoShortcuts,
            widgets = NoWidgets.controller(),
            vpn = { false },
        ),
    )

    private fun run(line: String) = dispatcher.handle(line, listOf(line)).lines.map { it.text }

    @Test
    fun info_uniqueApp_opensItsInfoPage() {
        assertEquals(listOf(Messages.appInfoOpened("Chrome")), run("info chrome"))
        assertEquals(listOf("info com.android.chrome"), system.calls)
    }

    @Test
    fun info_ambiguousApp_listsCandidatesWithoutOpening() {
        assertEquals(listOf(Messages.closeMatches("ca"), "  Calendar", "  Camera"), run("info ca"))
        assertEquals(emptyList<String>(), system.calls)
    }

    @Test
    fun info_missingApp_saysNotFound() {
        assertEquals(Messages.appNotFound("xyz"), run("info xyz").first())
    }

    @Test
    fun uninstall_opensSystemConfirmation() {
        assertEquals(listOf(Messages.uninstallConfirm("Chrome")), run("disinstalla chrome"))
        assertEquals(listOf("uninstall com.android.chrome"), system.calls)
    }

    @Test
    fun uninstall_onlyFuzzyCandidate_listsItWithoutActing() {
        assertEquals(listOf(Messages.closeMatches("chorme"), "  Chrome"), run("disinstalla chorme"))
        assertEquals(emptyList<String>(), system.calls)
    }

    @Test
    fun uninstall_wordPrefix_acts() {
        run("disinstalla calendar")
        assertEquals(listOf("uninstall com.google.android.calendar"), system.calls)
    }

    @Test
    fun uninstall_systemApp_saysItCannot() {
        system.uninstall = UninstallResult.SYSTEM_APP
        assertEquals(listOf(Messages.uninstallSystemApp("Chrome")), run("disinstalla chrome"))
    }

    @Test
    fun settings_knownPage_opensIt() {
        assertEquals(listOf(Messages.settingsOpened("wifi")), run("impostazioni wifi"))
        assertEquals(listOf("settings WIFI"), system.calls)
    }

    @Test
    fun settings_noPage_opensMainSettings() {
        run("impostazioni")
        assertEquals(listOf("settings MAIN"), system.calls)
    }

    @Test
    fun settings_unknownPage_listsTheKnownOnes() {
        assertEquals(listOf(Messages.unknownSettingsPage("cucina")), run("impostazioni cucina"))
        assertEquals(emptyList<String>(), system.calls)
    }

    @Test
    fun settings_pageMissingOnPhone_saysSo() {
        system.result = false
        assertEquals(listOf(Messages.SETTINGS_UNAVAILABLE), run("impostazioni home"))
    }
    @Test
    fun info_unavailableApp_reportsFailure() {
        system.result = false
        assertEquals(listOf("impossibile aprire Chrome: l'app non è più disponibile"), run("info chrome"))
    }

    @Test
    fun uninstall_failed_reportsFailure() {
        system.uninstall = UninstallResult.FAILED
        assertEquals(listOf("impossibile aprire Chrome: l'app non è più disponibile"), run("disinstalla chrome"))
    }

    @Test
    fun settings_eachSpecifiedWord_opensItsPage() {
        val pages = listOf("wifi" to "WIFI", "bluetooth" to "BLUETOOTH", "schermo" to "DISPLAY", "suoni" to "SOUND", "batteria" to "BATTERY", "app" to "APPS", "home" to "HOME")
        pages.forEach { (word, page) ->
            system.calls.clear()
            run("impostazioni $word")
            assertEquals(listOf("settings $page"), system.calls)
        }
    }

    @Test
    fun settings_unknownWord_reportsKnownPages() {
        assertEquals(listOf("pagina sconosciuta: cucina (wifi, bluetooth, schermo, suoni, batteria, app, home)"), run("impostazioni cucina"))
    }

}
