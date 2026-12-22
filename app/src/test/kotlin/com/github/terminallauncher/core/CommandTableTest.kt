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
        assertEquals(listOf("aggiungi", "rimuovi", "pulisci"), words.map { it.word })
        assertEquals(ArgNode.FreeText("[nome|n]"), words[0].next)
        assertEquals(ArgNode.Number, words[1].next)
        assertEquals(null, words[2].next)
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
            .map { it.replace("<n>", "1").replace(Regex("\\[([^|\\]]+)[^\\]]*\\]"), "$1") }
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
}
