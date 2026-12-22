package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Adding by name when two widgets of one app share a label: the size tells them apart, never the class name. */
class WidgetAddNamesTest {
    private class TwoClocks : WidgetHost {
        private var next = 1
        override fun providers() = listOf(
            WidgetProvider("Orologio", "a.clock/.W", 100, appLabel = "Clock", cells = "2x1"),
            WidgetProvider("Orologio", "b.clock/.W", 100, appLabel = "Clock", cells = "4x1"),
        )
        override fun allocate() = next++
        override fun bindIfAllowed(id: Int, provider: String) = true
        override fun needsConfigure(id: Int) = false
        override fun delete(id: Int) = Unit
        override fun isGone(slot: WidgetSlot) = false
        override fun hostedIds() = emptySet<Int>()
    }

    private class MemoryWidgets(override var board: WidgetBoard = WidgetBoard()) : WidgetStore {
        override fun save(board: WidgetBoard): Boolean {
            this.board = board
            return true
        }
    }

    private val store = MemoryWidgets()

    private fun controller() = WidgetController(TwoClocks(), store)

    @Test
    fun providersWithTheSameLabel_areTellApartBySize() {
        val step = controller().add("orologio 4x1")
        assertTrue(step.toString(), step is WidgetStep.Done)
        assertEquals("b.clock/.W", store.board.slots.single().provider)
    }

    @Test
    fun ambiguousName_listsOnlyTheCandidatesWithTheirNumbers() {
        val reply = WidgetCommands.reply(WidgetAction.Add("orologio"), controller())
        val texts = reply.lines.map { it.text }
        assertEquals(listOf("  1  Orologio 2x1", "  2  Orologio 4x1"), texts.takeLast(2))
        assertTrue(texts.none { "/." in it })
        assertTrue(store.board.slots.isEmpty())
    }
}
