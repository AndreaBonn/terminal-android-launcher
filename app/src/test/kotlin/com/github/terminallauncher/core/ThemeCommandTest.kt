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
}
