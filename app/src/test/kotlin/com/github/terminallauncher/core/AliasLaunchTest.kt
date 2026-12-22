package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AliasLaunchTest {
    private class MemoryAliases(override var book: AliasBook = AliasBook()) : AliasStore {
        override fun save(book: AliasBook): Boolean {
            this.book = book
            return true
        }
    }

    private class RecordingSystem(var handles: Boolean = true) : SystemActions {
        val viewed = mutableListOf<String>()
        override fun appInfo(app: AppEntry) = false
        override fun uninstall(app: AppEntry) = UninstallResult.FAILED
        override fun openSettings(page: SettingsPage) = false
        override fun view(link: LinkIntent) = handles.also { viewed += link.uri }
        override fun navigate(request: NavigationRequest): String? = null
        override fun clock(request: ClockRequest) = false
    }

    private val whatsapp = AppEntry("WhatsApp", "com.whatsapp", "com.whatsapp.Main", 0)
    private var installed = listOf(whatsapp)
    private val opened = mutableListOf<AppEntry>()
    private val aliases = MemoryAliases()
    private val system = RecordingSystem()
    private val dispatcher = Dispatcher(
        apps = { installed },
        services = Services(
            opener = { opened += it; TerminalLine(Messages.launched(it.label)) },
            profiles = NoProfiles,
            system = system,
            settings = MemorySettings(),
            aliases = aliases,
            shortcuts = NoShortcuts,
            widgets = NoWidgets.controller(),
            vpn = { false },
        ),
    )

    private fun run(line: String) = dispatcher.handle(line, listOf(line)).lines.map { it.text }

    @Test
    fun appAlias_opensTheApp() {
        assertEquals(listOf(Messages.aliasAdded("wa", "whatsapp")), run("alias wa=whatsapp"))
        run("wa")
        assertEquals(listOf(whatsapp), opened)
    }

    @Test
    fun appAlias_toMissingApp_saysSoAndKeepsTheAlias() {
        run("alias wa=whatsapp")
        installed = emptyList()
        assertEquals(listOf(Messages.aliasAppMissing("wa")), run("wa"))
        assertTrue("wa" in aliases.book.entries)
    }

    @Test
    fun linkAlias_opensTheUriThroughTheSystem() {
        run("alias nas=ssh://bonn@nas.local")
        assertEquals(listOf(Messages.linkOpened("ssh://bonn@nas.local")), run("nas"))
        assertEquals(listOf("ssh://bonn@nas.local"), system.viewed)
    }

    @Test
    fun linkAlias_noAppForScheme_printsTheError() {
        run("alias pc=rdp://pc.local")
        system.handles = false
        assertEquals(listOf(Messages.noAppForLink("rdp://pc.local")), run("pc"))
    }

    @Test
    fun linkAlias_singleQuotes_areStripped() {
        run("alias pc='ssh://bonn@pc.local'")
        assertEquals(AliasTarget.Link("ssh://bonn@pc.local"), aliases.book.entries["pc"])
    }

    @Test
    fun commandWins_overAlias() {
        aliases.book = AliasBook(mapOf("app" to AliasTarget.App("whatsapp")))
        assertEquals(listOf(AppList.GUIDE, "1  WhatsApp"), run("app"))
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aliasList_andRemoval() {
        run("alias wa=whatsapp")
        assertEquals(listOf("wa = whatsapp"), run("alias"))
        assertEquals(listOf(Messages.aliasRemoved("wa")), run("togli-alias wa"))
        assertEquals(listOf(Messages.NO_ALIASES), run("alias"))
        assertEquals(listOf(Messages.aliasUnknown("wa")), run("togli-alias wa"))
    }

    @Test
    fun rejectedAlias_printsTheReason() {
        assertEquals(listOf(Messages.aliasRejected(AliasRejection.COMMAND_NAME)), run("alias aiuto=x"))
    }

    @Test
    fun appAlias_ambiguous_listsWithoutOpening() {
        installed = listOf(AppEntry("Signal", "org.signal", "s.Main", 0), AppEntry("Signature", "x.sig", "x.Main", 0))
        run("alias s=sig")
        assertEquals(Messages.closeMatches("sig"), run("s").first())
        assertTrue(opened.isEmpty())
    }

    @Test
    fun appAlias_oneStrongMatchAmongWeakOnes_opens() {
        val signal = AppEntry("Signal", "org.signal", "s.Main", 0)
        // "sig" is a prefix of Signal (strong) and only a subsequence of Settings (weak)
        installed = listOf(signal, AppEntry("Settings", "com.android.settings", "x.Main", 0))
        run("alias s=sig")
        run("s")
        assertEquals(listOf(signal), opened)
    }
}
