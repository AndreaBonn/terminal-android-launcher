package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetControllerTest {
    private class Host(private val provider: WidgetProvider) : WidgetHost {
        private var next = 1
        override fun providers() = listOf(provider)
        override fun allocate() = next++
        override fun bindIfAllowed(id: Int, provider: String) = true
        override fun needsConfigure(id: Int) = false
        override fun delete(id: Int) = Unit
        override fun isGone(slot: WidgetSlot) = false
        override fun hostedIds(): Set<Int> = emptySet()
    }

    private class Store(override var board: WidgetBoard = WidgetBoard()) : WidgetStore {
        override fun save(board: WidgetBoard): Boolean {
            this.board = board
            return true
        }
    }

    private fun addOne(provider: WidgetProvider): WidgetSlot {
        val store = Store()
        WidgetController(Host(provider), store).add(provider.label)
        return store.board.slots.single()
    }

    @Test
    fun add_savesTheDeclaredDefaultSpan_notOneDeducedFromHeight() {
        val slot = addOne(WidgetProvider("Orologio", "clock/.Digital", heightDp = 250, defaultSpan = CellSpan(2, 2)))
        assertEquals(CellSpan(2, 2), slot.span)
    }

    @Test
    fun add_withoutDeclaredSpan_usesFullWidthAndRowsFromHeight() {
        val slot = addOne(WidgetProvider("Orologio", "clock/.Digital", heightDp = 120))
        assertEquals(CellSpan(4, 2), slot.span)
    }
}
