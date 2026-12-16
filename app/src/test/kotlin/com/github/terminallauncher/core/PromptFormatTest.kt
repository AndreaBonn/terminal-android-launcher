package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class PromptFormatTest {
    private val time = LocalTime.of(21, 5)

    @Test
    fun render_replacesUserAndTime() {
        assertEquals("bonn [21:05] >", PromptFormat.render("{utente} [{ora}] >", time))
    }

    @Test
    fun render_default_isUnchanged() {
        assertEquals("bonn@telefono:~$", PromptFormat.render(PromptFormat.DEFAULT, time))
    }
}

class PromptCommandTest {
    private val settings = MemorySettings()
    private fun run(line: String) = SettingsCommands.reply(CommandParser.parse(line), settings).lines.map { it.text }

    @Test
    fun prompt_withText_setsIt() {
        assertEquals(listOf(Messages.promptSet("{utente}>")), run("prompt {utente}>"))
        assertEquals("{utente}>", settings.current.prompt)
    }

    @Test
    fun prompt_keepsCaseAndSpaces() {
        run("prompt \"Io Qui $ \"")
        assertEquals("Io Qui $ ", settings.current.prompt)
    }

    @Test
    fun prompt_alone_restoresDefault() {
        settings.update(LauncherSettings(prompt = "x>"))
        assertEquals(listOf(Messages.PROMPT_RESET), run("prompt"))
        assertEquals(PromptFormat.DEFAULT, settings.current.prompt)
    }

    @Test
    fun prompt_atMaximumLength_isAccepted() {
        val prompt = "x".repeat(PromptFormat.MAX_LENGTH)
        assertEquals(listOf("prompt: $prompt"), run("prompt $prompt"))
        assertEquals(prompt, settings.current.prompt)
    }

    @Test
    fun prompt_tooLong_isRefused() {
        val long = "x".repeat(PromptFormat.MAX_LENGTH + 1)
        assertEquals(listOf(Messages.PROMPT_TOO_LONG), run("prompt $long"))
        assertEquals(PromptFormat.DEFAULT, settings.current.prompt)
    }
}
