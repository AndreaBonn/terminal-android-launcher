package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandParserTest {
    private fun parse(line: String) = CommandParser.parse(line)

    @Test
    fun parse_blankLine_isEmpty() {
        assertEquals(Command.Empty, parse("   "))
    }

    @Test
    fun parse_quotedWords_areOneArgument() {
        assertEquals(Command.Open("google maps"), parse("apri \"google maps\""))
        assertEquals(Command.Open("google maps"), parse("\"google maps\""))
    }

    @Test
    fun tokenize_unclosedQuote_takesTheRestOfTheLine() {
        assertEquals(listOf("apri", "google maps"), CommandParser.tokenize("apri \"google maps"))
    }

    @Test
    fun parse_settingsWithPage_keepsThePage() {
        assertEquals(Command.Settings("wifi"), parse("impostazioni wifi"))
        assertEquals(Command.Settings(null), parse("impostazioni"))
    }

    @Test
    fun parse_profileWorkPause_isPauseAction() {
        assertEquals(Command.Profile(ProfileAction.PAUSE), parse("profilo lavoro pausa"))
        assertEquals(Command.Profile(ProfileAction.RESUME), parse("profilo lavoro riprendi"))
        assertEquals(Command.Profile(null), parse("profilo"))
    }

    @Test
    fun parse_profileUnknownAction_isUnknown() {
        assertEquals(Command.Unknown("profilo lavoro vola"), parse("profilo lavoro vola"))
    }

    @Test
    fun parse_privateActions() {
        assertEquals(Command.Private(PrivateAction.OPEN), parse("privato apri"))
        assertEquals(Command.Private(PrivateAction.CLOSE), parse("privato chiudi"))
        assertEquals(Command.Private(null), parse("privato"))
    }

    @Test
    fun parse_wordThatIsNotACommand_opensTheApp() {
        assertEquals(Command.Open("whatsapp"), parse("whatsapp"))
        assertEquals(Command.Open("google maps"), parse("google   maps"))
    }

    @Test
    fun parse_commandNamesAreCaseInsensitive() {
        assertEquals(Command.Clear, parse("PULISCI"))
    }

    @Test
    fun parse_simpleCommands() {
        assertEquals(Command.ListApps, parse("app"))
        assertEquals(Command.Help(null), parse("aiuto"))
        assertEquals(Command.Help("sistema"), parse("aiuto sistema"))
        assertEquals(Command.Clear, parse("pulisci"))
        assertEquals(Command.History, parse("cronologia"))
        assertEquals(Command.Info("chrome"), parse("info chrome"))
        assertEquals(Command.Uninstall("calcio live"), parse("disinstalla calcio live"))
    }

    @Test
    fun parse_commandMissingItsArgument_isUnknown() {
        assertEquals(Command.Unknown("apri"), parse("apri"))
        assertEquals(Command.Unknown("info"), parse("info"))
    }
}
