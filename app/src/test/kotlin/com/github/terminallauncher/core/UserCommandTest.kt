package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserCommandTest {
    private val settings = MemorySettings()
    private fun run(line: String) = SettingsCommands.reply(CommandParser.parse(line), settings)
    private fun texts(line: String) = run(line).lines.map { it.text }

    @Test
    fun parse_utente_isACommand() {
        assertEquals(Command.User(null), CommandParser.parse("utente"))
        assertEquals(Command.User("kasia"), CommandParser.parse("utente kasia"))
    }

    @Test
    fun utente_withName_setsItAndMarksTheQuestionAsked() {
        assertEquals(listOf(Messages.userSet("kasia")), texts("utente kasia"))
        assertEquals("kasia", settings.current.user)
        assertTrue(settings.current.userAsked)
    }

    @Test
    fun utente_stripsAccentsFromTheName() {
        texts("utente Nicolò")
        assertEquals("Nicolo", settings.current.user)
    }

    @Test
    fun utente_withSpaces_isAnErrorAndChangesNothing() {
        val reply = run("utente \"a b\"")
        assertEquals(listOf(Messages.USER_INVALID), reply.lines.map { it.text })
        assertEquals(LineKind.ERROR, reply.lines.single().kind)
        assertEquals(null, settings.current.user)
    }

    @Test
    fun utente_tooLong_isRefused() {
        assertEquals(listOf(Messages.USER_INVALID), texts("utente " + "x".repeat(21)))
    }

    @Test
    fun utente_alone_printsTheName() {
        settings.update(LauncherSettings(user = "kasia"))
        assertEquals(listOf(Messages.userIs("kasia")), texts("utente"))
    }

    @Test
    fun utente_aloneWithoutName_saysWhichFallbackThePromptUses() {
        assertEquals(listOf(Messages.USER_NONE), texts("utente"))
    }
}

class NameQuestionTest {
    private val settings = MemorySettings()

    @Test
    fun answer_name_setsItAndMarksAsked() {
        val reply = NameQuestion.answer("kasia", settings)
        assertEquals(listOf(Messages.userSet("kasia")), reply.lines.map { it.text })
        assertEquals(LauncherSettings(user = "kasia", userAsked = true), settings.current)
    }

    @Test
    fun answer_blank_skipsButMarksAsked() {
        val reply = NameQuestion.answer("  ", settings)
        assertTrue(reply.lines.isEmpty())
        assertEquals(LauncherSettings(user = null, userAsked = true), settings.current)
    }

    @Test
    fun takes_emptyOrValidNonCommandName() {
        val words = setOf("ls", "apri")
        assertTrue(NameQuestion.takes("", words))
        assertTrue(NameQuestion.takes("luca", words))
        assertTrue(!NameQuestion.takes("ls", words))
        assertTrue(!NameQuestion.takes("LS", words))
        assertTrue(!NameQuestion.takes("apri chrome", words))
        assertTrue(!NameQuestion.takes("a b", words))
    }

    @Test
    fun close_marksAskedWithoutAName() {
        NameQuestion.close(settings)
        assertEquals(LauncherSettings(user = null, userAsked = true), settings.current)
    }
}
