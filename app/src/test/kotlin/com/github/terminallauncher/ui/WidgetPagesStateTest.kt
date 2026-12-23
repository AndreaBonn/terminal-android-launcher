package com.github.terminallauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPagesStateTest {
    @Test
    fun startsOnTheTerminal() {
        assertNull(WidgetPagesState().page)
        assertFalse(WidgetPagesState().widgetsVisible)
    }

    @Test
    fun shownMovesToTheFirstWidgetPage() {
        val state = WidgetPagesState().shown()
        assertEquals(1, state.page)
        assertTrue(state.widgetsVisible)
    }

    @Test
    fun shownKeepsTheCurrentWidgetPage() {
        assertEquals(WidgetPagesState(2), WidgetPagesState(2).shown())
    }

    @Test
    fun homeReturnsToTheTerminalFromAnyWidgetPage() {
        assertNull(WidgetPagesState(2).home().page)
        assertFalse(WidgetPagesState(2).home().widgetsVisible)
    }

    @Test
    fun settledFollowsThePager() {
        assertTrue(WidgetPagesState().settled(widgets = true).widgetsVisible)
        assertFalse(WidgetPagesState(1).settled(widgets = false).widgetsVisible)
    }

    @Test
    fun replyThatAddedAWidgetShowsThePanel() {
        assertTrue(WidgetPagesState().afterReply(widgetAdded = true).widgetsVisible)
    }

    @Test
    fun replyWithoutAnAddedWidgetLeavesThePageAlone() {
        assertFalse(WidgetPagesState().afterReply(widgetAdded = false).widgetsVisible)
        assertTrue(WidgetPagesState(1).afterReply(widgetAdded = false).widgetsVisible)
    }
}
