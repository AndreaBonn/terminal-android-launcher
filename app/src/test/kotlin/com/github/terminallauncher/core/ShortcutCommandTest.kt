package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutCommandTest {
    private val chrome = AppEntry("Chrome", "com.android.chrome", "c.Main", 0)
    private val whatsapp = AppEntry("WhatsApp", "com.whatsapp", "w.Main", 0)

    private class FakeSource(var home: Boolean = true, val byApp: Map<String, List<ShortcutEntry>>) : ShortcutSource {
        val started = mutableListOf<String>()
        override fun isHome() = home
        override fun shortcutsOf(app: AppEntry) = byApp[app.packageName].orEmpty()
        override fun start(shortcut: ShortcutEntry) = TerminalLine(Messages.launched(shortcut.label)).also { started += shortcut.id }
    }

    private val source = FakeSource(
        byApp = mapOf(
            "com.android.chrome" to listOf(
                ShortcutEntry(chrome, "incognito", "Scheda in incognito", true, null),
                ShortcutEntry(chrome, "new", "Nuova scheda", true, null),
            ),
            "com.whatsapp" to listOf(
                ShortcutEntry(whatsapp, "kasia", "Kasia", true, null),
                ShortcutEntry(whatsapp, "old", "Gruppo vecchio", false, "chat archiviata"),
            ),
        ),
    )

    private fun run(line: String) =
        ShortcutCommands.reply(CommandParser.parse(line) as Command.Shortcut, listOf(chrome, whatsapp), source)
            .lines.map { it.text }

    @Test
    fun byNumber_startsTheRightShortcut() {
        run("sc chrome 2")
        assertEquals(listOf("incognito"), source.started)
    }

    @Test
    fun byName_insideTheApp() {
        assertEquals(listOf(Messages.launched("Kasia")), run("sc whatsapp kasia"))
        assertEquals(listOf("kasia"), source.started)
    }

    @Test
    fun appAlone_listsNumberedShortcuts() {
        assertEquals(listOf(Messages.shortcutsOf("Chrome"), "  1  Nuova scheda", "  2  Scheda in incognito"), run("sc chrome"))
    }

    @Test
    fun notHome_explainsAndStartsNothing() {
        source.home = false
        assertEquals(listOf(Messages.SHORTCUTS_NEED_HOME), run("sc chrome 2"))
        assertTrue(source.started.isEmpty())
    }

    @Test
    fun disabled_printsTheReasonAndStartsNothing() {
        assertEquals(listOf(Messages.shortcutDisabled("Gruppo vecchio", "chat archiviata")), run("sc whatsapp gruppo"))
        assertTrue(source.started.isEmpty())
    }

    @Test
    fun missingName_listsTheAvailableOnes() {
        val texts = run("sc whatsapp zzz")
        assertEquals(listOf(Messages.shortcutsOf("WhatsApp"), "  1  Gruppo vecchio (disattivata: chat archiviata)", "  2  Kasia"), texts)
        assertTrue(source.started.isEmpty())
    }
    @Test
    fun shortcut_noArguments_showsUsage() {
        assertEquals(listOf(
            "sc <app>                 elenca le scorciatoie dell'app, numerate",
            "sc <app> <numero|nome>   apre una scorciatoia (es. sc whatsapp kasia)",
        ), run("sc"))
    }

    @Test
    fun shortcut_appWithoutShortcuts_reportsEmpty() {
        val emptySource = FakeSource(byApp = emptyMap())
        val reply = ShortcutCommands.reply(Command.Shortcut(listOf("chrome")), listOf(chrome), emptySource)
        assertEquals(listOf("Chrome non pubblica scorciatoie"), reply.lines.map { it.text })
    }

    @Test
    fun shortcut_ambiguousSelector_listsMatches() {
        val reply = ShortcutCommands.reply(Command.Shortcut(listOf("chrome", "scheda")), listOf(chrome), source)
        assertEquals(listOf("più app corrispondono a \"scheda\":", "  Scheda in incognito", "  Nuova scheda"), reply.lines.map { it.text })
    }

    @Test
    fun ambiguousApp_listsTheAppsToChooseFrom() {
        val maps = AppEntry("Google Maps", "com.google.maps", "m.Main", 0)
        val photos = AppEntry("Google Foto", "com.google.photos", "p.Main", 0)
        val lines = ShortcutCommands.reply(CommandParser.parse("sc google 2") as Command.Shortcut, listOf(maps, photos), source)
            .lines.map { it.text }
        assertEquals(listOf("più app corrispondono a \"google\":", "  Google Foto", "  Google Maps"), lines)
    }
}
