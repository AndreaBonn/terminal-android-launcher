package com.github.terminallauncher.ui

import com.github.terminallauncher.core.BootSequence
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.SystemScreen
import com.github.terminallauncher.core.UiEffect
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TerminalViewModelTest {
    private val settings = MutableStateFlow(LauncherSettings(prompt = "vecchio>", bootEffect = true))

    private fun viewModel(handler: CommandHandler) = TerminalViewModel(handler, apps = { emptyList() }, settings = settings)

    @Test
    fun echo_usesThePromptShownWhileTyping() {
        val vm = viewModel { _, _ -> settings.value = settings.value.copy(prompt = "nuovo>"); Reply.text("ok") }
        vm.onInputChange("prompt nuovo>")
        vm.submit()
        assertEquals("vecchio> prompt nuovo>", vm.ui.value.lines.first().text)
    }

    @Test
    fun enterDuringBoot_finishesBootBeforeTheReply() {
        val vm = viewModel { _, _ -> Reply.text("risposta") }
        vm.startBoot()
        vm.submit()
        val texts = vm.ui.value.lines.map { it.text }
        assertFalse(vm.ui.value.booting)
        assertEquals(BootSequence.LINES, texts.take(BootSequence.LINES.size))
        assertEquals("risposta", texts.last())
    }

    @Test
    fun newSystemRequest_cancelsThePendingOne() {
        val answers = mutableListOf<String>()
        var count = 0
        val vm = viewModel { _, _ ->
            count++
            val name = "r$count"
            Reply(effect = UiEffect.SystemRequest(SystemScreen.WidgetConfigure(count)) { ok -> answers += "$name=$ok"; Reply() })
        }
        vm.submit()
        vm.submit()
        assertEquals(listOf("r1=false"), answers)
        vm.onSystemResult(true)
        assertEquals(listOf("r1=false", "r2=true"), answers)
    }
}
