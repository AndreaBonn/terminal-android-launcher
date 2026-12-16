package com.github.terminallauncher.ui

import com.github.terminallauncher.core.ItalianModel
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.Recognizer
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.VoiceError
import com.github.terminallauncher.core.VoiceEvent
import com.github.terminallauncher.core.VoicePhase
import com.github.terminallauncher.core.VoiceRecognizer
import com.github.terminallauncher.core.VoiceSupport
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceControllerTest {
    private class FakeRecognizer : VoiceRecognizer {
        val calls = mutableListOf<String>()
        var listener: ((VoiceEvent) -> Unit)? = null
        override fun start(recognizer: Recognizer, onEvent: (VoiceEvent) -> Unit) {
            calls += "start $recognizer"
            listener = onEvent
        }
        override fun stop() { calls += "stop" }
        override fun cancel() { calls += "cancel" }
        override fun downloadModel() { calls += "download" }
        override fun close() { calls += "close" }
    }

    private val recognizer = FakeRecognizer()
    private var permitted = true
    private val support = VoiceSupport(onDevice = true, italian = ItalianModel.INSTALLED, system = true)
    private val handled = mutableListOf<String>()
    private val vm = TerminalViewModel(
        { line, _ -> handled += line; Reply.text("ok $line") },
        apps = { emptyList() },
        extras = TerminalExtras(voice = VoiceDeps(recognizer, { support }, { permitted })),
    )

    private fun speak(text: String) {
        vm.voice.press()
        recognizer.listener!!(VoiceEvent.Ready)
        vm.voice.release()
        recognizer.listener!!(VoiceEvent.Heard(text))
    }

    @Test
    fun anAppName_isRunAsIfTypedAndSent() {
        speak("chrome")
        assertEquals(listOf("start ON_DEVICE", "stop"), recognizer.calls)
        assertEquals(listOf("chrome"), handled)
        assertEquals(listOf("${vm.promptText()} chrome", "ok chrome"), vm.ui.value.lines.map { it.text })
        assertEquals(LineKind.ECHO, vm.ui.value.lines.first().kind)
        assertEquals(VoicePhase.IDLE, vm.voice.phase.value)
    }

    @Test
    fun aDestructiveLine_waitsInThePrompt_withTheKeyboardUp() {
        val focus = vm.ui.value.focusRequest
        speak("disinstalla chrome")
        assertEquals(emptyList<String>(), handled)
        assertEquals("disinstalla chrome", vm.ui.value.input)
        assertEquals(focus + 1, vm.ui.value.focusRequest)
    }

    @Test
    fun theListeningPhase_isVisibleToTheScreen() {
        vm.voice.press()
        assertEquals(VoicePhase.STARTING, vm.voice.phase.value)
        recognizer.listener!!(VoiceEvent.Ready)
        assertEquals(VoicePhase.LISTENING, vm.voice.phase.value)
    }

    @Test
    fun withoutPermission_theScreenIsAskedForTheDialog_andTheAnswerIsPrinted() {
        permitted = false
        val before = vm.voice.permissionRequests.value
        vm.voice.press()
        assertEquals(before + 1, vm.voice.permissionRequests.value)
        vm.voice.onPermission(granted = false)
        assertEquals(listOf(Messages.VOICE_PERMISSION_DENIED), vm.ui.value.lines.map { it.text })
        assertEquals(emptyList<String>(), recognizer.calls)
    }

    @Test
    fun clearingTheViewModel_cancelsASessionInFlight() {
        vm.voice.press()
        vm.voice.close()
        assertEquals(listOf("start ON_DEVICE", "close"), recognizer.calls)
        assertEquals(VoicePhase.IDLE, vm.voice.phase.value)
    }

    /** A recognizer that fails inside start (no service) is answered from STARTING, not lost in IDLE. */
    @Test
    fun aRecognizerFailingAtOnce_endsTheSessionWithItsMessage() {
        val failing = object : VoiceRecognizer by NoRecognizer {
            override fun start(recognizer: Recognizer, onEvent: (VoiceEvent) -> Unit) = onEvent(VoiceEvent.Failed(VoiceError.SERVICE))
        }
        val vm = TerminalViewModel({ _, _ -> Reply() }, { emptyList() }, extras = TerminalExtras(voice = VoiceDeps(failing, { support }, { true })))
        vm.voice.press()
        assertEquals(VoicePhase.IDLE, vm.voice.phase.value)
        assertEquals(listOf(Messages.VOICE_SERVICE_ERROR), vm.ui.value.lines.map { it.text })
    }

    /** TalkBack cannot hold a press: its single action starts listening, then stops and sends. */
    @Test
    fun toggle_startsThenStops_likePressAndRelease() {
        vm.voice.toggle()
        recognizer.listener!!(VoiceEvent.Ready)
        vm.voice.toggle()
        assertEquals(listOf("start ON_DEVICE", "stop"), recognizer.calls)
        assertEquals(VoicePhase.RECOGNIZING, vm.voice.phase.value)
        vm.voice.toggle()
        assertEquals(listOf("start ON_DEVICE", "stop", "cancel"), recognizer.calls)
        assertEquals(VoicePhase.IDLE, vm.voice.phase.value)
    }

    @Test
    fun closing_releasesTheRecognizer_evenWhenIdle() {
        vm.voice.close()
        assertEquals(listOf("close"), recognizer.calls)
    }

    @Test
    fun aLineRunByVoice_keepsWhatTheUserHadTyped() {
        vm.onInputChange("wha")
        speak("chrome")
        assertEquals(listOf("chrome"), handled)
        assertEquals("wha", vm.ui.value.input)
    }

    @Test
    fun aLineFilledByVoice_putsTheTypedTextInTheHistory() {
        vm.onInputChange("wha")
        speak("disinstalla chrome")
        assertEquals("disinstalla chrome", vm.ui.value.input)
        vm.historyUp()
        assertEquals("wha", vm.ui.value.input)
    }
}
