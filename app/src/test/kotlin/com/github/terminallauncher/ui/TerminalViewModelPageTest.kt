package com.github.terminallauncher.ui

import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.UiEffect
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Q13 (assets/plan.md): the widgets live on a second page; `widget` goes there, Home and Back come back. */
class TerminalViewModelPageTest {
    private fun viewModel() = TerminalViewModel(
        CommandHandler { line, _ -> if (line == "widget") Reply(effect = UiEffect.ShowWidgetPage) else Reply() },
        apps = { emptyList() },
        settings = MutableStateFlow(LauncherSettings()),
    )

    @Test
    fun widget_goesToTheWidgetPage_andAgainStaysThere() {
        val vm = viewModel()
        vm.onInputChange("widget"); vm.submit()
        assertTrue(vm.ui.value.widgetsVisible)
        vm.onInputChange("widget"); vm.submit()
        assertTrue(vm.ui.value.widgetsVisible)
    }

    /** The prompt is off screen while the pager travels back: the page asks for focus on arrival (Pages), not the ViewModel. */
    @Test
    fun onHome_fromTheWidgetPage_returnsToTheTerminalWithoutAnImmediateFocusRequest() {
        val vm = viewModel()
        vm.onInputChange("widget"); vm.submit()
        val focus = vm.ui.value.focusRequest
        vm.onHome()
        assertFalse(vm.ui.value.widgetsVisible)
        assertEquals(focus, vm.ui.value.focusRequest)
    }

    /** Paired: Home on the terminal page has no pager to wait for and asks at once (I10). */
    @Test
    fun onHome_onTheTerminalPage_asksForFocusAtOnce() {
        val vm = viewModel()
        val focus = vm.ui.value.focusRequest
        vm.onHome()
        assertEquals(focus + 1, vm.ui.value.focusRequest)
    }

    @Test
    fun onPage_backToTheTerminal_leavesTheFocusToThePage() {
        val vm = viewModel()
        vm.onPage(widgets = true)
        assertTrue(vm.ui.value.widgetsVisible)
        val focus = vm.ui.value.focusRequest
        vm.onPage(widgets = false)
        assertFalse(vm.ui.value.widgetsVisible)
        assertEquals(focus, vm.ui.value.focusRequest)
    }

    @Test
    fun requestFocus_asksTheNextFocus() {
        val vm = viewModel()
        val focus = vm.ui.value.focusRequest
        vm.requestFocus()
        assertEquals(focus + 1, vm.ui.value.focusRequest)
    }

    /** Paired with the test above: reporting the page already shown asks for nothing, or the keyboard would flicker. */
    @Test
    fun onPage_samePage_changesNothing() {
        val vm = viewModel()
        val before = vm.ui.value
        vm.onPage(widgets = false)
        assertEquals(before, vm.ui.value)
    }

    @Test
    fun showTerminal_onTheWidgetPage_returns_onTheTerminalDoesNothing() {
        val vm = viewModel()
        val untouched = vm.ui.value
        vm.showTerminal()
        assertEquals(untouched, vm.ui.value)
        vm.onPage(widgets = true)
        val focus = vm.ui.value.focusRequest
        vm.showTerminal()
        assertFalse(vm.ui.value.widgetsVisible)
        assertEquals(focus, vm.ui.value.focusRequest)
    }
}
