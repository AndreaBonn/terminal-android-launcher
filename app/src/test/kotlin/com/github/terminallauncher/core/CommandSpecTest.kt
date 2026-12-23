package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandSpecTest {
    private val widget = CommandSpec(
        name = CommandNames.WIDGET,
        synonyms = emptyList(),
        args = listOf(
            ArgNode.Word("aggiungi", next = ArgNode.FreeText("[nome|n]")),
            ArgNode.Word("rimuovi", next = ArgNode.Number),
            ArgNode.Word("pulisci"),
        ),
        help = "mostra o nasconde il pannello",
    )

    @Test
    fun widgetSpec_firstWords_areTheThreeSubcommands() {
        val words = widget.args.filterIsInstance<ArgNode.Word>().map { it.word }
        assertEquals(listOf("aggiungi", "rimuovi", "pulisci"), words)
    }

    @Test
    fun widgetSpec_wordsCarryTheirContinuation() {
        val byWord = widget.args.filterIsInstance<ArgNode.Word>().associate { it.word to it.next }
        assertEquals(ArgNode.FreeText("[nome|n]"), byWord["aggiungi"])
        assertEquals(ArgNode.Number, byWord["rimuovi"])
        assertEquals(null, byWord["pulisci"])
    }

    @Test
    fun argNode_choiceAndDynamic_exposeTheirValues() {
        val choice = ArgNode.Choice(values = listOf("su", "giu", "nord"))
        val dynamic = ArgNode.Dynamic(source = ValueSource.WIDGET_SLOTS, next = ArgNode.Number)
        assertEquals(listOf("su", "giu", "nord"), choice.values)
        assertEquals(ValueSource.WIDGET_SLOTS, dynamic.source)
        assertEquals(ArgNode.Number, dynamic.next)
    }

    @Test
    fun valueSource_listsEveryDynamicSourceOfTheTable() {
        val names = ValueSource.entries.map { it.name }
        assertEquals(
            listOf("WIDGET_PROVIDERS", "WIDGET_SLOTS", "WIDGET_SIZES", "APPS", "CONTACTS", "THEMES", "SETTINGS_PAGES", "COMMANDS", "NOTIFICATIONS"),
            names,
        )
    }
}
