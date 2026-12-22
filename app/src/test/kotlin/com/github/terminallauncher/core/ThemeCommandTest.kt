package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeCommandTest {
    private val settings = MemorySettings()

    private fun run(line: String) = SettingsCommands.reply(CommandParser.parse(line), settings).lines.map { it.text }

    @Test
    fun tema_alone_listsThemesAndCurrent() {
        assertEquals(listOf(Messages.themeList(listOf("verde", "ambra", "mono"), "verde")), run("tema"))
    }

    @Test
    fun tema_ambra_switchesAndConfirms() {
        assertEquals(listOf(Messages.themeSet("ambra")), run("tema ambra"))
        assertEquals("ambra", settings.current.theme)
    }

    @Test
    fun tema_unknown_keepsCurrent() {
        assertEquals(listOf(Messages.unknownTheme("rosa", listOf("verde", "ambra", "mono"))), run("tema rosa"))
        assertEquals("verde", settings.current.theme)
    }

    @Test
    fun tema_whenStorageFails_appliesAndWarns() {
        val failing = object : SettingsControl {
            override var current = LauncherSettings()
            override fun update(settings: LauncherSettings): Boolean {
                current = settings
                return false
            }
        }
        val texts = SettingsCommands.reply(CommandParser.parse("tema mono"), failing).lines.map { it.text }
        assertEquals(listOf(Messages.themeSet("mono"), Messages.NOT_SAVED), texts)
        assertEquals("mono", failing.current.theme)
    }

    private fun handle(line: String) = Dispatcher({ emptyList() }, Services({ TerminalLine("") }, NoProfiles, NoSystem, settings,
        MemoryAliasStore(), NoShortcuts, NoWidgets.controller(), { true })).handle(line, emptyList())

    @Test
    fun tema_alone_throughTheDispatcher_isANumberedMenuMarkingTheCurrentTheme() {
        val lines = handle("tema").lines
        assertEquals(
            listOf("tocca una riga e conferma con Invio, o scrivi tema <scelta>", "1  verde (attuale)", "2  ambra", "3  mono"),
            lines.map { it.text },
        )
        assertEquals(LineAction("tema ambra", false, "ambra"), lines[2].action)
        assertEquals(LineAction("tema verde", false, "verde"), lines[1].action)
    }

    @Test
    fun tema_menu_marksTheThemeThatIsCurrentNow() {
        run("tema mono")
        assertEquals(listOf("verde", "ambra", "mono (attuale)"), handle("tema").lines.drop(1).map { it.text.substring(3) })
    }

    @Test
    fun tema_menuRow_changesNothingUntilTheLineIsSent() {
        handle("tema")
        assertEquals("verde", settings.current.theme)
    }

    @Test
    fun tema_withAName_stillSwitchesThroughTheDispatcher() {
        assertEquals(listOf(Messages.themeSet("mono")), handle("tema mono").lines.map { it.text })
    }
}
