package com.github.terminallauncher.ui

import com.github.terminallauncher.core.Recognizer
import com.github.terminallauncher.core.VoiceEffect
import com.github.terminallauncher.core.VoiceEvent
import com.github.terminallauncher.core.VoicePhase
import com.github.terminallauncher.core.VoiceProbe
import com.github.terminallauncher.core.VoiceRecognizer
import com.github.terminallauncher.core.VoiceSession
import com.github.terminallauncher.core.VoiceState
import com.github.terminallauncher.core.VoiceStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A recognizer that hears nothing: tests and screens without a mic. */
object NoRecognizer : VoiceRecognizer {
    override fun start(recognizer: Recognizer, onEvent: (VoiceEvent) -> Unit) = Unit
    override fun stop() = Unit
    override fun cancel() = Unit
    override fun downloadModel() = Unit
}

/** What the mic needs from the platform: the recognizer, the probe, and whether RECORD_AUDIO is granted. */
data class VoiceDeps(
    val recognizer: VoiceRecognizer = NoRecognizer,
    val probe: VoiceProbe = VoiceProbe { null },
    val permitted: () -> Boolean = { false },
)

/**
 * Drives VoiceSession: the only place its state lives. Each step goes to [onStep] (lines and heard line) before
 * its effects run, so a recognizer that answers at once cannot print ahead of the step that started it.
 * The screen watches [phase]; the Activity opens the permission dialog when [permissionRequests] grows.
 */
class VoiceController(private val deps: VoiceDeps, private val onStep: (VoiceStep) -> Unit) {
    private var state = VoiceState()
    private val phaseFlow = MutableStateFlow(VoicePhase.IDLE)
    private val requests = MutableStateFlow(0)
    val phase: StateFlow<VoicePhase> = phaseFlow.asStateFlow()
    val permissionRequests: StateFlow<Int> = requests.asStateFlow()

    fun press() = send(VoiceEvent.Press(deps.probe.support(), deps.permitted()))

    fun release() = send(VoiceEvent.Release)

    fun onPermission(granted: Boolean) = send(VoiceEvent.Permission(granted))

    /** One action for TalkBack, which cannot hold: start when idle, stop while listening, cancel when stuck. */
    fun toggle() = when (state.phase) {
        VoicePhase.STARTING, VoicePhase.LISTENING -> release()
        else -> press()
    }

    /**
     * The user left the launcher or the ViewModel is going away: the recognizer and a model download are released,
     * so a line heard afterwards never opens an app behind the user's back. Nothing is printed: no one is reading.
     */
    fun close() {
        deps.recognizer.close()
        state = state.copy(phase = VoicePhase.IDLE)
        phaseFlow.value = VoicePhase.IDLE
    }

    private fun send(event: VoiceEvent) {
        val step = VoiceSession.next(state, event)
        state = step.state
        phaseFlow.value = step.state.phase
        onStep(step)
        step.effects.forEach(::run)
    }

    private fun run(effect: VoiceEffect) = when (effect) {
        VoiceEffect.RequestPermission -> requests.update { it + 1 }
        is VoiceEffect.Start -> deps.recognizer.start(effect.recognizer, ::send)
        VoiceEffect.Stop -> deps.recognizer.stop()
        VoiceEffect.Cancel -> deps.recognizer.cancel()
        VoiceEffect.DownloadModel -> deps.recognizer.downloadModel()
    }
}
