package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpPagesTest {
    private val widthLimit = 40
    private val longPages = setOf(CommandNames.SHORTCUT, CommandNames.NOTIFICATIONS)

    private fun page(topic: String) = HelpTexts.page(topic)!!

    @Test
    fun help_isASynonymOfAiuto() {
        assertEquals(Command.Help(null), CommandParser.parse("help"))
        assertEquals(Command.Help("alias"), CommandParser.parse("help alias"))
        assertEquals(Command.Help("alias"), CommandParser.parse("HELP Alias"))
        assertEquals(CommandParser.parse("aiuto alias"), CommandParser.parse("help alias"))
    }

    @Test
    fun index_hasNoLineWiderThanTheScreen() {
        HelpTexts.GENERAL.forEach { assertTrue("${it.length}: $it", it.length <= widthLimit) }
    }

    @Test
    fun index_listsEveryCommandName_andEverySynonymNextToItsCommand() {
        val lines = HelpTexts.GENERAL.map { it.trim() }
        (CommandNames.ALL - CommandNames.SYNONYMS.keys).forEach { name ->
            assertTrue("no index line for $name", lines.any { it.startsWith("$name ") })
        }
        CommandNames.SYNONYMS.forEach { (synonym, name) ->
            assertTrue("synonym $synonym not shown next to $name", lines.any { it.startsWith("$name ") && it.contains("($synonym)") })
        }
    }

    @Test
    fun index_pointsToTheDetailPagesAndTheOtherTopics() {
        val text = HelpTexts.GENERAL.joinToString("\n")
        listOf("help <comando>", "help sistema", "help licenze").forEach { assertTrue("missing $it", text.contains(it)) }
    }

    @Test
    fun everyCommandNameHasAPageWithExamples() {
        CommandNames.ALL.forEach { name ->
            val text = HelpTexts.page(name)?.joinToString("\n")
            assertNotNull("no page for $name", text)
            assertTrue("no examples for $name", text!!.contains("esempi:"))
        }
    }

    @Test
    fun theTableCoversEveryCommandWithAtLeastOneExample() {
        assertEquals((CommandNames.ALL - CommandNames.SYNONYMS.keys).toSet(), HelpTexts.COMMANDS.map { it.name }.toSet())
        HelpTexts.COMMANDS.forEach { assertTrue("no example for ${it.name}", it.examples.isNotEmpty()) }
    }

    @Test
    fun everyExample_isAcceptedByTheParser() {
        val examples = HelpTexts.COMMANDS.flatMap { help -> help.examples.map { help.name to it } }
        assertTrue(examples.size >= CommandNames.ALL.size - CommandNames.SYNONYMS.size)
        examples.forEach { (name, example) ->
            val first = CommandParser.tokenize(example).first().lowercase()
            assertTrue("$name: '$example' does not start with a command word", first in CommandParser.commandWords)
            assertFalse("$name: '$example' is Unknown", CommandParser.parse(example) is Command.Unknown)
        }
    }

    @Test
    fun everyTableWord_appearsInItsHelpPage() {
        CommandTable.specs.forEach { spec ->
            val lines = page(spec.name).map { it.trim() }
            CommandTable.synopsis(spec).forEach { assertTrue("${spec.name}: no line '$it'", it in lines) }
            CommandTable.words(spec).forEach { word -> assertTrue("${spec.name}: no ${word.word}", lines.any { word.word in it }) }
        }
        assertTrue(page("widget").contains("widget aggiungi [nome|n] [LxA]"))
    }

    @Test
    fun synonymsShowTheirCommandsPage() {
        CommandNames.SYNONYMS.forEach { (synonym, name) -> assertEquals(synonym, page(name), page(synonym)) }
    }

    @Test
    fun pagesFitTheScreen() {
        (CommandNames.ALL - longPages).forEach { name ->
            page(name).forEach { assertTrue("$name ${it.length}: $it", it.length <= widthLimit) }
        }
    }

    @Test
    fun widgetPage_showsAddResizeAndMoveByNumber() {
        listOf("widget aggiungi 3 2x2", "widget dimensione 1 4x2", "widget sposta 2 1").forEach {
            assertTrue("no example $it", page("widget").contains("  $it"))
        }
    }

    @Test
    fun helpPage_describesThePreviousCommandButton() {
        assertTrue(page("aiuto").any { it.contains("[↑]") && it.contains("comando precedente") })
    }

    @Test
    fun theExamplesTheUserAskedFor_arePresent() {
        assertTrue(page("alias").contains("  alias wa=whatsapp"))
        assertTrue(page("alias").any { it.startsWith("  alias kasia='https://wa.me/") })
        assertTrue(page("togli-alias").contains("  togli-alias kasia"))
        assertTrue(page("prompt").contains("  prompt {utente}@{host}:~\$"))
        assertTrue(page("timer").contains("  timer 1h30m"))
        assertTrue(page("rm").contains("  rm alert tutto"))
    }

    @Test
    fun existingTopicPagesRemain() {
        assertEquals(HelpTexts.SYSTEM, page("sistema"))
        assertEquals(HelpTexts.LICENSES, page("licenze"))
        assertTrue(page("sc").joinToString("\n").contains("sc <app> <numero|nome>"))
        assertTrue(page("notifiche").joinToString("\n").contains("impostazioni con restrizioni"))
    }

    @Test
    fun unknownTopic_hasNoPage() {
        assertEquals(null, HelpTexts.page("cucina"))
    }
}
