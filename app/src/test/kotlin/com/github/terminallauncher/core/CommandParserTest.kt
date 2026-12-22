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
        assertEquals(Command.Open("spotify"), parse("spotify"))
        assertEquals(Command.Open("google maps"), parse("google   maps"))
    }

    @Test
    fun parse_commandNamesAreCaseInsensitive() {
        assertEquals(Command.Clear, parse("PULISCI"))
    }

    @Test
    fun parse_simpleCommands() {
        assertEquals(Command.ListApps(null), parse("app"))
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
    @Test
    fun parse_invalidProfiles_returnUnknown() {
        val inputs = listOf("profilo lavoro pausa extra", "profilo casa pausa", "profilo lavoro")
        assertEquals(inputs.map { Command.Unknown(it) }, inputs.map(::parse))
    }

    @Test
    fun parse_accentedArguments_matchUnaccentedForms() {
        assertEquals(listOf(parse("avvio si"), parse("vpn giu")), listOf(parse("avvio sì"), parse("vpn giù")))
    }

    @Test
    fun parse_uppercaseArguments_matchLowercaseForms() {
        val lower = listOf("aiuto sistema", "tema ambra", "impostazioni wifi", "profilo lavoro pausa")
        val upper = listOf("aiuto Sistema", "tema AMBRA", "impostazioni WIFI", "profilo LAVORO pausa")
        assertEquals(lower.map(::parse), upper.map(::parse))
    }

    @Test
    fun parse_widgetArguments_preserveNameAndRejectInvalidForms() {
        assertEquals(
            listOf(Command.Widget(WidgetAction.Add("a b")), Command.Widget(WidgetAction.Remove(null)), Command.Unknown("widget foo")),
            listOf("widget aggiungi a b", "widget rimuovi", "widget foo").map(::parse),
        )
    }

    @Test
    fun parse_invalidArguments_returnTrimmedUnknown() {
        val inputs = listOf("  profilo lavoro vola ", "disinstalla", "togli-alias", "alias =x", "alias x=", "privato apri x", "privato foo")
        assertEquals(inputs.map { Command.Unknown(it.trim()) }, inputs.map(::parse))
    }

    @Test
    fun parse_widgetPulisci_isPurge() {
        assertEquals(Command.Widget(WidgetAction.Purge), parse("widget pulisci"))
        assertEquals(Command.Unknown("widget pulisci tutto"), parse("widget pulisci tutto"))
    }

    @Test
    fun parse_englishSynonyms_actLikeTheItalianNames() {
        assertEquals(Command.Clear, parse("clear"))
        assertEquals(Command.History, parse("history"))
        assertEquals(Command.ListApps(null), parse("ls"))
        assertEquals(Command.ListApps(null), parse("LS"))
    }

    @Test
    fun parse_listAppsWithArguments_carriesTheFilterAsTyped() {
        assertEquals(Command.ListApps("chr"), parse("ls chr"))
        assertEquals(Command.ListApps("CHR"), parse("app CHR"))
        assertEquals(Command.ListApps("calcio live"), parse("ls calcio   live"))
        assertEquals(Command.ListApps("com.google"), parse("app com.google"))
    }

    @Test
    fun parse_historyClear_isClearHistoryOnlyUnderTheEnglishName() {
        assertEquals(Command.ClearHistory, parse("history clear"))
        assertEquals(Command.ClearHistory, parse("history pulisci"))
        assertEquals(Command.ClearHistory, parse("cronologia pulisci"))
        assertEquals(Command.Unknown("cronologia clear"), parse("cronologia clear"))
        assertEquals(Command.Unknown("history foo"), parse("history foo"))
    }
}
