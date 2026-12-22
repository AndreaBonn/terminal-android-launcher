package com.github.terminallauncher.ui

import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.SettingsControl
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import com.github.terminallauncher.core.ItalianModel
import com.github.terminallauncher.core.Recognizer
import com.github.terminallauncher.core.VoiceEvent
import com.github.terminallauncher.core.VoiceRecognizer
import com.github.terminallauncher.core.VoiceSupport
import org.junit.Test

class TerminalViewModelNameTest {
    private class FlowSettings(initial: LauncherSettings) : SettingsControl {
        val flow = MutableStateFlow(initial)
        override val current get() = flow.value
        override fun update(settings: LauncherSettings): Boolean {
            flow.value = settings
            return true
        }
    }

    private val dispatched = mutableListOf<String>()
    private val handler = CommandHandler { line, _ -> dispatched += line; Reply.text("eseguito") }

    private fun viewModel(settings: FlowSettings) = TerminalViewModel(
        handler, apps = { emptyList() }, settings = settings.flow,
        extras = TerminalExtras(settingsControl = settings, deviceName = { "Pixel 8" }, aliasNames = { listOf("nas") }),
    )

    private fun TerminalViewModel.texts() = ui.value.lines.map { it.text }

    @Test
    fun firstStart_asksTheName() {
        assertEquals(listOf(Messages.ASK_NAME), viewModel(FlowSettings(LauncherSettings())).texts())
    }

    @Test
    fun answer_setsTheUserWithoutTheDispatcherAndTheNewPromptShows() {
        val settings = FlowSettings(LauncherSettings())
        val vm = viewModel(settings)
        assertEquals("user@pixel-8:~$", vm.promptText())
        vm.onInputChange("kasia")
        vm.submit()
        assertEquals(emptyList<String>(), dispatched)
        assertEquals("kasia@pixel-8:~$", vm.promptText())
        assertEquals(listOf(Messages.ASK_NAME, "user@pixel-8:~$ kasia", Messages.userSet("kasia")), vm.texts())
        assertEquals(LauncherSettings(user = "kasia", userAsked = true), settings.current)
    }

    @Test
    fun emptyEnter_skipsAndTheQuestionDoesNotReturn() {
        val settings = FlowSettings(LauncherSettings())
        val vm = viewModel(settings)
        vm.submit()
        assertEquals(LauncherSettings(user = null, userAsked = true), settings.current)
        assertEquals("user@pixel-8:~$", vm.promptText())
        vm.onInputChange("ls")
        vm.submit()
        assertEquals(listOf("ls"), dispatched)
        assertEquals(1, vm.texts().count { it == Messages.ASK_NAME })
    }

    @Test
    fun afterTheAnswer_aNewViewModelDoesNotAsk() {
        val settings = FlowSettings(LauncherSettings())
        viewModel(settings).apply { onInputChange("kasia"); submit() }
        assertFalse(viewModel(settings).texts().contains(Messages.ASK_NAME))
    }

    @Test
    fun withoutAWayToSaveTheName_noQuestionIsAsked() {
        val vm = TerminalViewModel(handler, apps = { emptyList() }, settings = MutableStateFlow(LauncherSettings()))
        assertEquals(emptyList<String>(), vm.texts())
    }

    private fun assertQuestionClosedWithoutName(settings: FlowSettings, vm: TerminalViewModel) {
        assertEquals(LauncherSettings(user = null, userAsked = true), settings.current)
        assertEquals("user@pixel-8:~$", vm.promptText())
    }

    @Test
    fun firstLineThatIsACommand_closesTheQuestionAndRunsNormally() {
        listOf("apri chrome", "ls", "LS", "nas").forEach { line ->
            dispatched.clear()
            val settings = FlowSettings(LauncherSettings())
            val vm = viewModel(settings)
            vm.onInputChange(line)
            vm.submit()
            assertEquals(line, listOf(line), dispatched)
            assertQuestionClosedWithoutName(settings, vm)
            assertEquals(line, "eseguito", vm.texts().last())
        }
    }

    @Test
    fun firstLineThatIsNotAValidName_runsNormallyToo() {
        val settings = FlowSettings(LauncherSettings())
        val vm = viewModel(settings)
        vm.onInputChange("a b")
        vm.submit()
        assertEquals(listOf("a b"), dispatched)
        assertQuestionClosedWithoutName(settings, vm)
    }

    @Test
    fun aValidNameThatIsNotACommand_isStillTheName() {
        val settings = FlowSettings(LauncherSettings())
        val vm = viewModel(settings)
        vm.onInputChange("luca")
        vm.submit()
        assertEquals(emptyList<String>(), dispatched)
        assertEquals("luca@pixel-8:~$", vm.promptText())
    }

    private class FakeRecognizer : VoiceRecognizer {
        var listener: ((VoiceEvent) -> Unit)? = null
        override fun start(recognizer: Recognizer, onEvent: (VoiceEvent) -> Unit) { listener = onEvent }
        override fun stop() = Unit
        override fun cancel() = Unit
        override fun downloadModel() = Unit
        override fun close() = Unit
    }

    @Test
    fun aSpokenCommandWhileTheQuestionIsOpen_closesItWithoutAName() {
        val settings = FlowSettings(LauncherSettings())
        val recognizer = FakeRecognizer()
        val support = VoiceSupport(onDevice = true, italian = ItalianModel.INSTALLED, system = true)
        val extras = TerminalExtras(
            settingsControl = settings, deviceName = { "Pixel 8" }, voice = VoiceDeps(recognizer, { support }, { true }),
        )
        val vm = TerminalViewModel(handler, apps = { emptyList() }, settings = settings.flow, extras = extras)
        vm.voice.press()
        recognizer.listener!!(VoiceEvent.Ready)
        vm.voice.release()
        recognizer.listener!!(VoiceEvent.Heard("luca"))
        assertEquals(listOf("luca"), dispatched)
        assertQuestionClosedWithoutName(settings, vm)
    }
}
