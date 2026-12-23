package com.github.terminallauncher.ui

import com.github.terminallauncher.core.CellSpan
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.WidgetSlot
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** T2315 and T2316: the page the pager shows follows the widgets (an added one, a page that vanished). */
class TerminalViewModelWidgetPagesTest {
    private val slots = mutableListOf<WidgetSlot>()

    private fun slot(id: Int, page: Int) = WidgetSlot(appWidgetId = id, provider = "p/.W$id", heightDp = 100, span = CellSpan(4, 2), page = page)

    private fun viewModel() = TerminalViewModel(
        CommandHandler { line, _ -> if (line == "widget") Reply(effect = UiEffect.ShowWidgetPage) else Reply() },
        apps = { emptyList() },
        settings = MutableStateFlow(LauncherSettings()),
        extras = TerminalExtras(widgetSlots = { slots.toList() }),
    )

    private fun threePages() = slots.addAll(listOf(slot(1, 0), slot(2, 1), slot(3, 2)))

    @Test
    fun widget_fromAnotherWidgetPage_goesToTheFirstOne() {
        threePages()
        val vm = viewModel()
        vm.onPage(3)
        vm.onInputChange("widget"); vm.submit()
        assertEquals(1, vm.ui.value.widgetPage)
    }

    @Test
    fun anAddedWidget_showsThePageItLandedOn_evenFromTheTerminal() {
        threePages()
        val vm = viewModel()
        slots += slot(4, 2)
        vm.report(Reply())
        assertEquals(3, vm.ui.value.widgetPage)
        slots += slot(5, 3)
        vm.report(Reply())
        assertEquals(4, vm.ui.value.widgetPage)
    }

    @Test
    fun theLastWidgetOfTheOpenPageRemoved_staysOnThePreviousPage() {
        threePages()
        val vm = viewModel()
        vm.onPage(3)
        slots.removeAt(2)
        vm.report(Reply())
        assertEquals(2, vm.ui.value.widgetPage)
        assertEquals(2, WidgetPagesState.pageCount(vm.ui.value.widgetSlots))
    }

    @Test
    fun allWidgetsRemoved_leaveOneEmptyWidgetPage() {
        threePages()
        val vm = viewModel()
        vm.onPage(3)
        slots.clear()
        vm.report(Reply())
        assertEquals(1, vm.ui.value.widgetPage)
        assertEquals(1, WidgetPagesState.pageCount(vm.ui.value.widgetSlots))
    }

    @Test
    fun aWidgetRemovedWhileOnTheTerminal_leavesTheTerminal() {
        threePages()
        val vm = viewModel()
        slots.removeAt(2)
        vm.report(Reply())
        assertNull(vm.ui.value.widgetPage)
    }

    @Test
    fun aSettledPagePastTheLastOne_fallsBackToTheLast() {
        threePages()
        val vm = viewModel()
        vm.onPage(7)
        assertEquals(3, vm.ui.value.widgetPage)
    }
}
