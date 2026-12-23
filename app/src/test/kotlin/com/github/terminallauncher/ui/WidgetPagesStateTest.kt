package com.github.terminallauncher.ui

import com.github.terminallauncher.core.CellSpan
import com.github.terminallauncher.core.WidgetSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPagesStateTest {
    private fun slot(id: Int, page: Int) = WidgetSlot(appWidgetId = id, provider = "p/.W$id", heightDp = 100, span = CellSpan(4, 2), page = page)

    private val threePages = listOf(slot(1, 0), slot(2, 1), slot(3, 2))

    @Test
    fun startsOnTheTerminal() {
        assertNull(WidgetPagesState().page)
        assertFalse(WidgetPagesState().widgetsVisible)
    }

    @Test
    fun first_movesToTheFirstWidgetPage_fromAnyPage() {
        assertEquals(WidgetPagesState(1), WidgetPagesState().first())
        assertEquals(WidgetPagesState(1), WidgetPagesState(3).first())
    }

    @Test
    fun homeReturnsToTheTerminalFromAnyWidgetPage() {
        assertNull(WidgetPagesState(2).home().page)
        assertFalse(WidgetPagesState(2).home().widgetsVisible)
    }

    @Test
    fun settledAt_followsThePager_andNeverPastTheLastPage() {
        assertEquals(WidgetPagesState(3), WidgetPagesState().settledAt(3, pageCount = 3))
        assertNull(WidgetPagesState(3).settledAt(0, pageCount = 3).page)
        assertEquals(WidgetPagesState(2), WidgetPagesState(3).settledAt(3, pageCount = 2))
    }

    @Test
    fun pageCount_isOnePerDistinctPage_andNeverBelowOne() {
        assertEquals(3, WidgetPagesState.pageCount(threePages))
        assertEquals(1, WidgetPagesState.pageCount(emptyList()))
        assertEquals(2, WidgetPagesState.pageCount(listOf(slot(1, 0), slot(2, 0), slot(3, 5))))
    }

    @Test
    fun after_anAddedWidget_showsThePageItLandedOn() {
        val added = threePages + slot(4, 2)
        assertEquals(WidgetPagesState(3), WidgetPagesState().after(previous = threePages, slots = added))
        assertEquals(WidgetPagesState(3), WidgetPagesState(1).after(previous = threePages, slots = added))
    }

    @Test
    fun after_aWidgetOnAFreshPageAtTheEnd_showsThatPage() {
        val added = threePages + slot(4, 3)
        assertEquals(WidgetPagesState(4), WidgetPagesState().after(previous = threePages, slots = added))
    }

    @Test
    fun after_nothingAdded_leavesThePageAlone() {
        assertNull(WidgetPagesState().after(previous = threePages, slots = threePages).page)
        assertEquals(WidgetPagesState(2), WidgetPagesState(2).after(previous = threePages, slots = threePages))
    }

    @Test
    fun after_theOpenPageVanishes_staysOnThePreviousOne() {
        assertEquals(WidgetPagesState(2), WidgetPagesState(3).after(previous = threePages, slots = threePages.take(2)))
    }

    @Test
    fun after_allWidgetsGone_staysOnTheOneEmptyWidgetPage_notTheTerminal() {
        assertEquals(WidgetPagesState(1), WidgetPagesState(3).after(previous = threePages, slots = emptyList()))
    }
}
