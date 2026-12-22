package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalLaunchTest {
    private fun app(label: String, pkg: String) = AppEntry(label, pkg, "$pkg.Main", 0)

    private val calculator = app("Calcolatrice", "com.google.android.calculator")
    private val calcio = app("Calcio Live", "it.calcio.live")
    private val chrome = app("Chrome", "com.android.chrome")
    private val opened = mutableListOf<AppEntry>()
    private val dispatcher = Dispatcher(
        apps = { listOf(calculator, calcio, chrome) },
        services = Services(
            opener = { app -> opened += app; TerminalLine(Messages.launched(app.label)) },
            profiles = NoProfiles,
            system = NoSystem,
            settings = MemorySettings(),
            aliases = MemoryAliasStore(),
            shortcuts = NoShortcuts,
            widgets = NoWidgets.controller(),
            vpn = { false },
        ),
    )

    private fun run(line: String, history: List<String> = listOf(line)) = dispatcher.handle(line, history)
    private fun texts(reply: Reply) = reply.lines.map { it.text }

    @Test
    fun sharedPrefix_listsCandidates_withoutLaunching() {
        val reply = run("calc")
        assertEquals(listOf(Messages.closeMatches("calc"), "  Calcio Live", "  Calcolatrice"), texts(reply))
        assertTrue(opened.isEmpty())
    }

    @Test
    fun exactName_launchesOnce() {
        assertEquals(listOf("→ Calcolatrice"), texts(run("calcolatrice")))
        assertEquals(listOf(calculator), opened)
    }

    @Test
    fun openCommand_launchesOnce() {
        run("apri chrome")
        assertEquals(listOf(chrome), opened)
    }

    @Test
    fun uniqueFuzzyMatch_launches() {
        run("chorme")
        assertEquals(listOf(chrome), opened)
    }

    @Test
    fun noMatch_printsErrorAndLaunchesNothing() {
        val reply = run("xyz")
        assertEquals(Messages.appNotFound("xyz"), texts(reply).first())
        assertEquals(LineKind.ERROR, reply.lines.first().kind)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun clear_clearsTheScreen() {
        assertTrue(run("pulisci").clearScreen)
    }

    @Test
    fun apps_listsEveryLabelSorted() {
        assertEquals(listOf(AppList.GUIDE, "1  Calcio Live", "2  Calcolatrice", "3  Chrome"), texts(run("app")))
    }

    @Test
    fun history_printsNumberedLines() {
        assertEquals(listOf(HistoryRows.GUIDE, "1  chrome", "2  cronologia"), texts(run("cronologia", listOf("chrome", "cronologia"))))
    }

    @Test
    fun help_unknownTopic_saysSo() {
        assertEquals(listOf(Messages.noHelp("xyz")) + HelpTexts.GENERAL, texts(run("aiuto xyz")))
    }

    @Test
    fun help_withACommandOrItsSynonym_printsThatCommandsPage() {
        assertEquals(HelpTexts.page("alias"), texts(run("help alias")))
        assertEquals(HelpTexts.page("pulisci"), texts(run("help clear")))
        assertEquals(HelpTexts.GENERAL, texts(run("help")))
    }

    @Test
    fun profileCommand_isRoutedToProfiles() {
        assertEquals(listOf(Messages.NO_WORK_PROFILE), texts(run("profilo")))
    }

    @Test
    fun knownCommandWithWrongArguments_isCommandNotFound() {
        assertEquals(listOf(Messages.commandNotFound("profilo vola")), texts(run("profilo vola")))
    }

    @Test
    fun emptyLine_printsNothing() {
        assertTrue(run("").lines.isEmpty())
    }
}

/** A phone with neither work profile nor Private space. */
object NoProfiles : ProfileControl {
    override fun workState() = ProfileState.ABSENT
    override fun privateState() = ProfileState.ABSENT
    override fun setWorkPaused(paused: Boolean) = ProfileResult.DENIED
    override fun setPrivateOpen(open: Boolean) = ProfileResult.DENIED
    override fun openPrivateSettings() = false
}

/** System pages that are never there. */
object NoSystem : SystemActions {
    override fun appInfo(app: AppEntry) = false
    override fun uninstall(app: AppEntry) = UninstallResult.FAILED
    override fun openSettings(page: SettingsPage) = false
    override fun view(link: LinkIntent) = false
    override fun navigate(request: NavigationRequest): String? = null
    override fun clock(request: ClockRequest) = false
}

/** Settings kept in memory only. */
class MemorySettings(override var current: LauncherSettings = LauncherSettings()) : SettingsControl {
    override fun update(settings: LauncherSettings): Boolean {
        current = settings
        return true
    }
}

/** Aliases kept in memory only. */
class MemoryAliasStore(override var book: AliasBook = AliasBook()) : AliasStore {
    override fun save(book: AliasBook): Boolean {
        this.book = book
        return true
    }
}

/** A launcher that is not the Home app: no shortcut is readable. */
object NoShortcuts : ShortcutSource {
    override fun isHome() = false
    override fun shortcutsOf(app: AppEntry) = emptyList<ShortcutEntry>()
    override fun start(shortcut: ShortcutEntry) = TerminalLine("")
}

/** No widget provider installed. */
object NoWidgets : WidgetHost, WidgetStore {
    override val board = WidgetBoard()
    override fun save(board: WidgetBoard) = true
    override fun providers() = emptyList<WidgetProvider>()
    override fun allocate() = 0
    override fun bindIfAllowed(id: Int, provider: String) = false
    override fun needsConfigure(id: Int) = false
    override fun delete(id: Int) = Unit
    override fun isGone(slot: WidgetSlot) = false
    override fun hostedIds() = emptySet<Int>()

    fun controller() = WidgetController(this, this)
}
