package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Characterization of [CommandParser]: every line it accepts today and the [Command] it yields. This file is the
 * contract of the table migration (invariant I1) and is not edited to fit new code.
 */
class CommandParseGoldenTest {
    private val bare: Map<String, Command> = mapOf(
        "" to Command.Empty,
        "   " to Command.Empty,
        "maps" to Command.Open("maps"),
        "google maps" to Command.Open("google maps"),
        "\"google maps\"" to Command.Open("google maps"),
        "app" to Command.ListApps(null),
        "aiuto" to Command.Help(null),
        "pulisci" to Command.Clear,
        "cronologia" to Command.History,
        "fav" to Command.Favorites,
        "profilo" to Command.Profile(null),
        "privato" to Command.Private(null),
        "tema" to Command.Theme(null),
        "prompt" to Command.Prompt(null),
        "utente" to Command.User(null),
        "avvio" to Command.Boot(null),
        "alias" to Command.Alias(null, null),
        "sc" to Command.Shortcut(emptyList()),
        "widget" to Command.Widget(WidgetAction.Toggle),
        "vpn" to Command.Vpn(VpnAction.OPEN),
        "voce" to Command.Voice,
        "calc" to Command.Open("calc"),
        "sysinfo" to Command.SysInfo,
        "cerca" to Command.Search(null),
        "naviga" to Command.Navigate(null),
        "timer" to Command.Timer(null),
        "sveglia" to Command.Alarm(null),
        "notifiche" to Command.Notifications(NotificationAction.List),
        "rm" to Command.Remove(null),
        "agenda" to Command.Agenda,
        "sfondo" to Command.Wallpaper(null),
        "impostazioni" to Command.Settings(null),
        "chiama" to Command.Reach(ContactKind.CALL, null),
        "sms" to Command.Reach(ContactKind.SMS, null),
        "whatsapp" to Command.Reach(ContactKind.WHATSAPP, null),
        "telegram" to Command.Reach(ContactKind.TELEGRAM, null),
        "signal" to Command.Reach(ContactKind.SIGNAL, null),
        "chi" to Command.Reach(ContactKind.WHO, null),
        "gmail" to Command.Reach(ContactKind.GMAIL, null),
        "protonmail" to Command.Reach(ContactKind.PROTONMAIL, null),
        "outlook" to Command.Reach(ContactKind.OUTLOOK, null),
        "slack" to Command.Reach(ContactKind.SLACK, null),
        "webex" to Command.Reach(ContactKind.WEBEX, null),
    )

    private val withArguments: Map<String, Command> = mapOf(
        "apri maps" to Command.Open("maps"),
        "apri calcolatrice" to Command.Open("calcolatrice"),
        "apri \"google maps\"" to Command.Open("google maps"),
        "app foto" to Command.ListApps("foto"),
        "help alias" to Command.Help("alias"),
        "aiuto rm" to Command.Help("rm"),
        "help sistema" to Command.Help("sistema"),
        "info chrome" to Command.Info("chrome"),
        "disinstalla vlc" to Command.Uninstall("vlc"),
        "impostazioni wifi" to Command.Settings("wifi"),
        "impostazioni home" to Command.Settings("home"),
        "tema ambra" to Command.Theme("ambra"),
        "tema mono" to Command.Theme("mono"),
        "prompt {utente}@{host}:~\$" to Command.Prompt("{utente}@{host}:~\$"),
        "prompt {ora} >" to Command.Prompt("{ora} >"),
        "utente mario" to Command.User("mario"),
        "alias wa=whatsapp" to Command.Alias("wa", "whatsapp"),
        "alias kasia='https://wa.me/39333123'" to Command.Alias("kasia", "https://wa.me/39333123"),
        "togli-alias kasia" to Command.Unalias("kasia"),
        "sc whatsapp" to Command.Shortcut(listOf("whatsapp")),
        "sc whatsapp kasia" to Command.Shortcut(listOf("whatsapp", "kasia")),
        "calc 2+3*4" to Command.Calculate("2+3*4"),
        "calc (12+8)/4" to Command.Calculate("(12+8)/4"),
        "cerca ricetta carbonara" to Command.Search("ricetta carbonara"),
        "naviga stazione Termini" to Command.Navigate("stazione Termini"),
        "timer 10m" to Command.Timer("10m"),
        "timer 1h30m" to Command.Timer("1h30m"),
        "sveglia 7:30" to Command.Alarm("7:30"),
        "chiama mario" to Command.Reach(ContactKind.CALL, "mario"),
        "chiama 3331234567" to Command.Reach(ContactKind.CALL, "3331234567"),
        "chiama mario 2" to Command.Reach(ContactKind.CALL, "mario 2"),
        "sms mario" to Command.Reach(ContactKind.SMS, "mario"),
        "sms 3331234567" to Command.Reach(ContactKind.SMS, "3331234567"),
        "sms mario 2" to Command.Reach(ContactKind.SMS, "mario 2"),
        "whatsapp mario" to Command.Reach(ContactKind.WHATSAPP, "mario"),
        "telegram mario" to Command.Reach(ContactKind.TELEGRAM, "mario"),
        "signal mario" to Command.Reach(ContactKind.SIGNAL, "mario"),
        "chi mario" to Command.Reach(ContactKind.WHO, "mario"),
        "gmail mario" to Command.Reach(ContactKind.GMAIL, "mario"),
        "gmail mario 2" to Command.Reach(ContactKind.GMAIL, "mario 2"),
        "protonmail mario" to Command.Reach(ContactKind.PROTONMAIL, "mario"),
        "protonmail mario 2" to Command.Reach(ContactKind.PROTONMAIL, "mario 2"),
        "outlook mario" to Command.Reach(ContactKind.OUTLOOK, "mario"),
        "outlook mario 2" to Command.Reach(ContactKind.OUTLOOK, "mario 2"),
    )

    private val subcommands: Map<String, Command> = mapOf(
        "cronologia pulisci" to Command.ClearHistory,
        "history clear" to Command.ClearHistory,
        "history pulisci" to Command.ClearHistory,
        "profilo lavoro pausa" to Command.Profile(ProfileAction.PAUSE),
        "profilo lavoro riprendi" to Command.Profile(ProfileAction.RESUME),
        "privato apri" to Command.Private(PrivateAction.OPEN),
        "privato chiudi" to Command.Private(PrivateAction.CLOSE),
        "avvio no" to Command.Boot(false),
        "avvio si" to Command.Boot(true),
        "avvio sì" to Command.Boot(true),
        "widget aggiungi" to Command.Widget(WidgetAction.Add(null)),
        "widget aggiungi meteo" to Command.Widget(WidgetAction.Add("meteo")),
        "widget aggiungi meteo roma" to Command.Widget(WidgetAction.Add("meteo roma")),
        "widget aggiungi meteo 2x2" to Command.Widget(WidgetAction.Add("meteo", CellSpan(2, 2))),
        "widget aggiungi 3 2x2" to Command.Widget(WidgetAction.Add("3", CellSpan(2, 2))),
        "widget dimensione 1 4x2" to Command.Widget(WidgetAction.Resize(1, CellSpan(4, 2))),
        "widget sposta 2 1" to Command.Widget(WidgetAction.Move(2, 1)),
        "widget dimensione 2 4x2" to Command.Widget(WidgetAction.Resize(2, CellSpan(4, 2))),
        "widget sposta 3 2" to Command.Widget(WidgetAction.Move(3, 2)),
        "widget rimuovi" to Command.Widget(WidgetAction.Remove(null)),
        "widget rimuovi 1" to Command.Widget(WidgetAction.Remove(1)),
        "widget pulisci" to Command.Widget(WidgetAction.Purge),
        "widget stato" to Command.Widget(WidgetAction.Status),
        "vpn su" to Command.Vpn(VpnAction.UP),
        "vpn giu" to Command.Vpn(VpnAction.DOWN),
        "vpn giù" to Command.Vpn(VpnAction.DOWN),
        "vpn nord" to Command.Vpn(VpnAction.NORD),
        "notifiche 2" to Command.Notifications(NotificationAction.Open(2)),
        "notifiche accesso" to Command.Notifications(NotificationAction.Access),
        "rm alert" to Command.Remove(AlertAction.List),
        "rm alert 2" to Command.Remove(AlertAction.One(2)),
        "rm alert tutto" to Command.Remove(AlertAction.All),
        "rm alert 0" to Command.Remove(null),
        "rm foo" to Command.Remove(null),
        "sfondo blocco" to Command.Wallpaper(WallpaperAction.LOCK),
        "sfondo ripristina" to Command.Wallpaper(WallpaperAction.RESTORE),
        "sfondo blocco conferma" to Command.Wallpaper(WallpaperAction.LOCK_CONFIRMED),
    )

    private val synonymsAndUpperCase: Map<String, Command> = mapOf(
        "clear" to Command.Clear,
        "history" to Command.History,
        "ls chrome" to Command.ListApps("chrome"),
        "ls" to Command.ListApps(null),
        "help" to Command.Help(null),
        "APRI Maps" to Command.Open("Maps"),
        "AIUTO Alias" to Command.Help("alias"),
        "HELP ALIAS" to Command.Help("alias"),
        "LS Chrome" to Command.ListApps("Chrome"),
        "CLEAR" to Command.Clear,
        "HISTORY CLEAR" to Command.ClearHistory,
        "TEMA AMBRA" to Command.Theme("ambra"),
        "AVVIO SÌ" to Command.Boot(true),
        "PROFILO LAVORO PAUSA" to Command.Profile(ProfileAction.PAUSE),
        "PRIVATO APRI" to Command.Private(PrivateAction.OPEN),
        "WIDGET AGGIUNGI Meteo" to Command.Widget(WidgetAction.Add("Meteo")),
        "WIDGET RIMUOVI 2" to Command.Widget(WidgetAction.Remove(2)),
        "WIDGET PULISCI" to Command.Widget(WidgetAction.Purge),
        "VPN SU" to Command.Vpn(VpnAction.UP),
        "NOTIFICHE ACCESSO" to Command.Notifications(NotificationAction.Access),
        "RM ALERT TUTTO" to Command.Remove(AlertAction.All),
        "SFONDO BLOCCO CONFERMA" to Command.Wallpaper(WallpaperAction.LOCK_CONFIRMED),
        "CALC 1+1" to Command.Calculate("1+1"),
    )

    private val rejected: List<String> = listOf(
        "apri",
        "cronologia clear",
        "cronologia altro",
        "profilo lavoro",
        "profilo pausa",
        "profilo lavoro dormi",
        "privato altro",
        "privato apri chiudi",
        "avvio forse",
        "alias nome",
        "alias wa=",
        "alias =whatsapp",
        "togli-alias",
        "widget foo",
        "widget rimuovi x",
        "widget rimuovi 1 2",
        "widget pulisci x",
        "vpn altro",
        "voce x",
        "sysinfo x",
        "agenda x",
        "fav x",
        "info",
        "disinstalla",
        "notifiche 0",
        "notifiche -1",
        "notifiche foo",
        "notifiche 1 2",
        "sfondo foo",
        "sfondo blocco foo",
        "sfondo ripristina conferma",
    )

    private fun assertParsesAll(table: Map<String, Command>) {
        val wrong = table.filter { (line, expected) -> CommandParser.parse(line) != expected }
            .map { (line, expected) -> "'$line' expected $expected but was ${CommandParser.parse(line)}" }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test
    fun parse_bareForms_yieldTheirCommand() = assertParsesAll(bare)

    @Test
    fun parse_forms_withArguments_keepThem() = assertParsesAll(withArguments)

    @Test
    fun parse_subcommands_yieldTheirAction() = assertParsesAll(subcommands)

    @Test
    fun parse_synonymsAndUpperCase_yieldTheSameCommand() = assertParsesAll(synonymsAndUpperCase)

    @Test
    fun parse_rejectedForms_areUnknownAndKeepTheTypedLine() {
        rejected.forEach { line -> assertEquals(line, Command.Unknown(line), CommandParser.parse(line)) }
        assertEquals(Command.Unknown("widget foo"), CommandParser.parse("  widget foo  "))
    }

    @Test
    fun parse_everyExampleOfTheHelpTable_isPinnedAbove() {
        val pinned = bare.keys + withArguments.keys + subcommands.keys + synonymsAndUpperCase.keys
        val missing = HELP_TABLE.flatMap { it.examples }.filter { it !in pinned }
        assertTrue("help examples not pinned: $missing", missing.isEmpty())
    }

    @Test
    fun parse_everyCommandWord_isPinnedBare() {
        val words = CommandNames.ALL.filter { it != CommandNames.CALC }
        val missing = words.filter { it !in bare.keys && it !in synonymsAndUpperCase.keys && it !in rejected }
        assertTrue("command words not pinned bare: $missing", missing.isEmpty())
    }
}
