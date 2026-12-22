package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class PromptFormatTest {
    private val time = LocalTime.of(21, 5)

    @Test
    fun render_replacesUserHostAndTime() {
        assertEquals("kasia pixel [21:05] >", PromptFormat.render("{utente} {host} [{ora}] >", time, user = "kasia", host = "pixel"))
    }

    @Test
    fun render_default_usesUserAndHost() {
        assertEquals("kasia@pixel-8:~$", PromptFormat.render(PromptFormat.DEFAULT, time, user = "kasia", host = "Pixel 8"))
    }

    @Test
    fun render_noUserAndNoHost_isTheLiteralFallback() {
        assertEquals("user@android:~$", PromptFormat.render(PromptFormat.DEFAULT, time, user = null, host = null))
    }

    @Test
    fun render_hostIsNormalizedAtEveryDraw() {
        assertEquals("user@pixel-8-pro-di-kasia:~$", PromptFormat.render(PromptFormat.DEFAULT, time, user = null, host = "Pixel 8 Pro di Kasia"))
    }

    @Test
    fun render_hostThatNormalizesToNothing_isAndroid() {
        assertEquals("user@android:~$", PromptFormat.render(PromptFormat.DEFAULT, time, user = null, host = "   "))
    }
}

class HostNameTest {
    @Test
    fun normalize_planExample() {
        assertEquals("pixel-8-pro-di-kasia", HostName.normalize("Pixel 8 Pro di Kasia"))
    }

    @Test
    fun normalize_lowercasesStripsAccentsAndPunctuation() {
        assertEquals("telefono-di-nicolos", HostName.normalize("Telefono di Nicolò's"))
    }

    @Test
    fun normalize_collapsesSeparatorsAndTrimsDashes() {
        assertEquals("a-b", HostName.normalize("  -a   _ b- "))
    }

    @Test
    fun normalize_cutsAtTwentyCharactersWithoutATrailingDash() {
        assertEquals("pixel-8-pro-di-kasia", HostName.normalize("pixel-8-pro-di-kasia-extra"))
        assertEquals("abcdefghi-abcdefghij", HostName.normalize("abcdefghi-abcdefghij-x"))
        assertEquals("abcdefghijklmnopqrs", HostName.normalize("abcdefghijklmnopqrs-tuvw"))
    }

    @Test
    fun normalize_nullBlankOrNothingUsable_isAndroid() {
        assertEquals("android", HostName.normalize(null))
        assertEquals("android", HostName.normalize(""))
        assertEquals("android", HostName.normalize("!!! ???"))
    }
}

class UserNameTest {
    @Test
    fun parse_acceptsLettersDigitsDotUnderscoreDash() {
        assertEquals("Kasia_9.x-y", UserName.parse("Kasia_9.x-y"))
    }

    @Test
    fun parse_stripsAccents() {
        assertEquals("Nicolo", UserName.parse("Nicolò"))
    }

    @Test
    fun parse_trimsSurroundingSpaces() {
        assertEquals("luca", UserName.parse("  luca "))
    }

    @Test
    fun parse_refusesSpacesSymbolsEmptyAndTooLong() {
        assertEquals(null, UserName.parse("a b"))
        assertEquals(null, UserName.parse("a@b"))
        assertEquals(null, UserName.parse("{ora}"))
        assertEquals(null, UserName.parse(""))
        assertEquals(null, UserName.parse("   "))
        assertEquals(null, UserName.parse("x".repeat(21)))
        assertEquals("x".repeat(20), UserName.parse("x".repeat(20)))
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
