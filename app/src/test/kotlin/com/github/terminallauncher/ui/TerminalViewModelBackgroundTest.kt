package com.github.terminallauncher.ui

import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.UiEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A reply with a Background effect: the work runs off the caller's thread and its lines are printed when it ends. */
@OptIn(ExperimentalCoroutinesApi::class)
class TerminalViewModelBackgroundTest {
    private var workThread: Thread? = null

    @Before fun mainOnThisThread() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMainDispatcher() = Dispatchers.resetMain()

    private fun viewModel() = TerminalViewModel(
        CommandHandler { _, _ -> Reply(effect = UiEffect.Background { workThread = Thread.currentThread(); Reply.text("fatto") }) },
        apps = { emptyList() },
        settings = MutableStateFlow(LauncherSettings()),
    )

    private fun texts(vm: TerminalViewModel) = vm.ui.value.lines.map { it.text }

    @Test fun backgroundWork_runsOffTheCallingThread_andPrintsItsReply() {
        val vm = viewModel()
        vm.onInputChange("x"); vm.submit()
        val deadline = System.nanoTime() + 5_000_000_000L
        while (!texts(vm).contains("fatto") && System.nanoTime() < deadline) Thread.sleep(10)
        assertTrue(texts(vm).contains("fatto"))
        assertNotEquals(Thread.currentThread(), workThread)
    }

    @Test fun backgroundWork_withAnImmediateDispatcher_printsAfterTheEcho() {
        val vm = TerminalViewModel(
            CommandHandler { _, _ -> Reply(effect = UiEffect.Background { Reply.text("fatto") }) },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings()),
            extras = TerminalExtras(background = UnconfinedTestDispatcher()),
        )
        vm.onInputChange("x"); vm.submit()
        assertEquals("fatto", texts(vm).last())
        assertTrue(texts(vm).dropLast(1).last().endsWith(" x"))
    }
}
