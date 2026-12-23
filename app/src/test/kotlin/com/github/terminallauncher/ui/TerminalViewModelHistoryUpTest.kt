package com.github.terminallauncher.ui

import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

/** What repeated taps on `[↑]` (historyUp) show in the prompt. */
class TerminalViewModelHistoryUpTest {
    private val settings = MutableStateFlow(LauncherSettings())

    private fun viewModel() = TerminalViewModel({ _, _ -> Reply() }, apps = { emptyList() }, settings = settings)

    @Test
    fun historyUp_threeCommandsThreeTaps_showsTheFirstAndStaysThere() {
        val vm = viewModel()
        listOf("uno", "due", "tre").forEach { vm.onInputChange(it); vm.submit() }
        val shown = List(4) { vm.historyUp(); vm.ui.value.input }
        assertEquals(listOf("tre", "due", "uno", "uno"), shown)
    }

    @Test
    fun historyUp_emptyHistory_leavesThePromptAlone() {
        val vm = viewModel()
        vm.onInputChange("abc")
        vm.historyUp()
        assertEquals("abc", vm.ui.value.input)
    }
}
