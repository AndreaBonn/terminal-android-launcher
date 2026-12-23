package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandTableTest {
    @Test
    fun everyCommandName_hasAnEntryInTheParserTable() {
        val missing = CommandNames.ALL.filter { it !in CommandParser.commandWords }
        assertTrue("no parser entry for $missing", missing.isEmpty())
    }

    @Test
    fun tableEntries_areAllListedInAll() {
        val extra = CommandParser.commandWords.filter { it !in CommandNames.ALL }
        assertTrue("entries not in ALL: $extra", extra.isEmpty())
    }

    @Test
    fun widgetSubcommands_comeFromTheTable() {
        val widget = CommandTable.spec(CommandNames.WIDGET)!!
        val words = widget.args.filterIsInstance<ArgNode.Word>()
        assertEquals(listOf("aggiungi", "dimensione", "sposta", "rimuovi", "pulisci", "stato"), words.map { it.word })
        assertEquals(ArgNode.FreeText("[nome|n] [LxA]"), words[0].next)
        assertEquals(ArgNode.FreeText("<n> [LxA]"), words[1].next)
        assertEquals(ArgNode.FreeText("<n> <pagina>"), words[2].next)
        assertEquals(ArgNode.Number, words[3].next)
        assertEquals(null, words[4].next)
        assertEquals(Command.Widget(WidgetAction.Add("meteo")), CommandParser.parse("widget aggiungi meteo"))
        assertEquals(Command.Widget(WidgetAction.Remove(2)), CommandParser.parse("WIDGET Rimuovi 2"))
        assertEquals(Command.Widget(WidgetAction.Purge), CommandParser.parse("widget pulisci"))
        assertEquals(Command.Widget(WidgetAction.Toggle), CommandParser.parse("widget"))
        assertTrue(CommandParser.parse("widget sparisci") is Command.Unknown)
    }

    @Test
    fun spec_ofACommandNotInTheTable_isNull() {
        assertEquals(null, CommandTable.spec(CommandNames.PROMPT))
    }

    @Test
    fun everyTableSynopsis_parsesToAKnownCommand() {
        // A word added to the table but not to the parser would show in chips and help and answer Unknown
        val lines = CommandTable.specs.flatMap(CommandTable::synopsis)
            .map { it.replace("<n>", "1").replace("<pagina>", "1").replace("[LxA]", "2x2").replace(Regex("\\[([^|\\]]+)[^\\]]*\\]"), "$1") }
        val unknown = lines.filter { CommandParser.parse(it) is Command.Unknown }
        assertEquals(emptyList<String>(), unknown)
    }

    @Test
    fun batchA_themeBootAndPrivate_areInTheTable() {
        assertEquals(listOf(ArgNode.Dynamic(ValueSource.THEMES)), CommandTable.spec("tema")!!.args)
        assertEquals(listOf(ArgNode.Choice(listOf("si", "no"))), CommandTable.spec("avvio")!!.args)
        assertEquals(listOf("apri", "chiudi"), CommandTable.words(CommandTable.spec("privato")!!).map { it.word })
    }

    @Test
    fun batchB_vpnProfileAndWallpaper_areInTheTable() {
        assertEquals(listOf("su", "giu", "nord"), CommandTable.words(CommandTable.spec("vpn")!!).map { it.word })
        val work = CommandTable.words(CommandTable.spec("profilo")!!).single()
        assertEquals("lavoro", work.word)
        assertEquals(ArgNode.Choice(listOf("pausa", "riprendi")), work.next)
        val wallpaper = CommandTable.words(CommandTable.spec("sfondo")!!)
        assertEquals(listOf("blocco", "ripristina"), wallpaper.map { it.word })
        assertEquals(ArgNode.Choice(listOf("conferma")), wallpaper[0].next)
    }

    @Test
    fun accentedSpellings_parseAsTheTableWord() {
        assertEquals(Command.Boot(true), CommandParser.parse("avvio sì"))
        assertEquals(Command.Boot(true), CommandParser.parse("AVVIO Si"))
        assertEquals(Command.Boot(false), CommandParser.parse("avvio no"))
        assertEquals(Command.Vpn(VpnAction.DOWN), CommandParser.parse("vpn giù"))
        assertTrue(CommandParser.parse("avvio forse") is Command.Unknown)
        assertTrue(CommandParser.parse("avvio si no") is Command.Unknown)
    }

    @Test
    fun batchC_historyRemoveAndNotifications_areInTheTable() {
        assertEquals(listOf("pulisci"), CommandTable.words(CommandTable.spec("cronologia")!!).map { it.word })
        assertEquals(CommandTable.history, CommandTable.spec("history"))
        assertEquals(ArgNode.Choice(listOf("tutto")), CommandTable.words(CommandTable.spec("rm")!!).single().next)
        assertEquals(listOf("accesso"), CommandTable.words(CommandTable.spec("notifiche")!!).map { it.word })
    }

    @Test
    fun batchC_parserReadsTheTable() {
        assertEquals(Command.ClearHistory, CommandParser.parse("history clear"))
        assertEquals(Command.ClearHistory, CommandParser.parse("cronologia Pulisci"))
        assertTrue(CommandParser.parse("cronologia clear") is Command.Unknown)
        assertEquals(Command.Remove(AlertAction.All), CommandParser.parse("RM alert Tutto"))
        assertEquals(Command.Remove(AlertAction.One(3)), CommandParser.parse("rm alert 3"))
        assertEquals(Command.Remove(null), CommandParser.parse("rm alert tutto 2"))
        assertEquals(Command.Notifications(NotificationAction.Access), CommandParser.parse("notifiche ACCESSO"))
        assertEquals(Command.Notifications(NotificationAction.Open(4)), CommandParser.parse("notifiche 4"))
        assertTrue(CommandParser.parse("notifiche 0") is Command.Unknown)
    }

    private fun complete(line: String) = Completer.complete(line, CompletionSources())

    @Test
    fun batchD_helpAndSettings_areInTheTable() {
        assertEquals(listOf(ArgNode.Dynamic(ValueSource.COMMANDS)), CommandTable.spec("aiuto")!!.args)
        assertEquals(CommandTable.help, CommandTable.spec("help"))
        assertEquals(listOf(ArgNode.Dynamic(ValueSource.SETTINGS_PAGES)), CommandTable.spec("impostazioni")!!.args)
    }

    @Test
    fun batchD_helpCompletion_offersCommandNamesAndTheTwoExtraTopics() {
        val result = complete("aiuto wi")
        assertEquals("aiuto widget", result.text)
        assertEquals(listOf("widget"), result.candidates)
        assertEquals("help widget", complete("help wi").text)
        assertEquals(listOf("licenze"), complete("aiuto lic").candidates)
        assertEquals(listOf("sistema"), complete("aiuto sist").candidates)
        assertEquals(Completer.MAX_CANDIDATES, complete("aiuto ").candidates.size)
        assertEquals(emptyList<String>(), complete("aiuto widget ").candidates)
        assertEquals("aiuto widget", Completer.replaceWord("aiuto wi", "widget"))
    }

    @Test
    fun batchD_settingsCompletion_offersThePages() {
        assertEquals(listOf("schermo", "suoni"), complete("impostazioni s").candidates)
        assertEquals("impostazioni wifi", complete("impostazioni wi").text)
        assertEquals(listOf("bluetooth", "batteria"), complete("impostazioni b").candidates)
        assertEquals(emptyList<String>(), complete("impostazioni zzz").candidates)
    }

    @Test
    fun batchD_parserKeepsTheOldReading() {
        assertEquals(Command.Help("widget"), CommandParser.parse("AIUTO Widget"))
        assertEquals(Command.Help(null), CommandParser.parse("help"))
        assertEquals(Command.Settings("wifi"), CommandParser.parse("impostazioni WIFI"))
        assertEquals(Command.Settings(null), CommandParser.parse("impostazioni"))
    }

    @Test
    fun batchE_appCommands_areInTheTableAndParseAsBefore() {
        listOf("apri", "info", "disinstalla", "sc").forEach {
            assertEquals(it, listOf(ArgNode.Dynamic(ValueSource.APPS)), CommandTable.spec(it)!!.args)
        }
        assertEquals(Command.Open("chrome"), CommandParser.parse("apri chrome"))
        assertEquals(Command.Info("chrome"), CommandParser.parse("info chrome"))
        assertEquals(Command.Unknown("info"), CommandParser.parse("info"))
        assertEquals(Command.Unknown("togli-alias"), CommandParser.parse("togli-alias"))
    }

    @Test
    fun everyChoiceValueOfTheTable_parsesToAKnownCommand() {
        val lines = CommandTable.specs.flatMap { spec ->
            CommandTable.words(spec).flatMap { word ->
                val choice = word.next as? ArgNode.Choice ?: return@flatMap emptyList()
                choice.values.map { "${spec.name} ${word.word} $it" }
            }
        }
        assertTrue("the table has no choice under a subcommand", lines.isNotEmpty())
        assertEquals(emptyList<String>(), lines.filter { CommandParser.parse(it) is Command.Unknown })
    }

    @Test
    fun helpPageOfEveryCommandWithSubcommands_listsTheTableSynopsisInOrder() {
        CommandTable.specs.filter { CommandTable.words(it).isNotEmpty() }.forEach { spec ->
            val lines = HelpTexts.page(spec.name)!!.map { it.trim() }
            val positions = CommandTable.synopsis(spec).map { line -> lines.indexOf(line) }
            assertTrue("${spec.name}: synopsis missing in $positions", positions.all { it >= 0 })
            assertEquals("${spec.name}: synopsis out of order", positions.sorted(), positions)
        }
    }

    @Test
    fun helpPage_saysThatNumberedRowsCanBeTapped() {
        val text = HelpTexts.page(CommandNames.HELP)!!.joinToString("\n")
        assertTrue(text.contains("le righe numerate si toccano"))
    }
}
