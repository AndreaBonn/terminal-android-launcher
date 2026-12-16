package com.github.terminallauncher.core

/** Where the hold-to-talk mic is. Every phase but IDLE has the recognizer or the permission dialog in use. */
enum class VoicePhase { IDLE, ASKING_PERMISSION, STARTING, LISTENING, RECOGNIZING }

/** [warnedSystem]: the user has read, in this process, that the system service can send the audio off the phone. */
data class VoiceState(val phase: VoicePhase = VoicePhase.IDLE, val warnedSystem: Boolean = false)

/** Why the recognizer stopped without a line; platform maps SpeechRecognizer.ERROR_* codes to these. */
enum class VoiceError { NOTHING_HEARD, NO_MODEL, NO_PERMISSION, AUDIO, NETWORK, SERVICE }

sealed interface VoiceEvent {
    /** Finger down on the mic; [permitted] is whether RECORD_AUDIO is granted. */
    data class Press(val support: VoiceSupport?, val permitted: Boolean) : VoiceEvent
    data class Permission(val granted: Boolean) : VoiceEvent

    /** The recognizer is listening (RecognitionListener.onReadyForSpeech). */
    data object Ready : VoiceEvent

    /** Finger up. */
    data object Release : VoiceEvent
    data class Heard(val text: String) : VoiceEvent
    data class Failed(val error: VoiceError) : VoiceEvent
}

/** What the platform must do with the recognizer or the permission dialog. */
sealed interface VoiceEffect {
    data object RequestPermission : VoiceEffect
    data class Start(val recognizer: Recognizer) : VoiceEffect
    data object Stop : VoiceEffect
    data object Cancel : VoiceEffect
    data object DownloadModel : VoiceEffect
}

/** The next state, what to do, what to print, and what to do with a heard line. */
data class VoiceStep(
    val state: VoiceState,
    val effects: List<VoiceEffect> = emptyList(),
    val lines: List<String> = emptyList(),
    val action: VoiceAction? = null,
)

/**
 * The hold-to-talk session as a pure reducer, so the walk in walk/ can explore it. Every way out of a busy phase
 * ends in IDLE with a line or an action: the mic is never left open and the user always reads why it stopped.
 */
object VoiceSession {
    fun next(state: VoiceState, event: VoiceEvent): VoiceStep = when (event) {
        is VoiceEvent.Press -> pressIn(state, event)
        is VoiceEvent.Permission -> permission(state, event.granted)
        VoiceEvent.Ready -> if (state.phase == VoicePhase.STARTING) VoiceStep(state.copy(phase = VoicePhase.LISTENING)) else VoiceStep(state)
        VoiceEvent.Release -> release(state)
        is VoiceEvent.Heard -> if (listening(state)) heard(state, event.text) else VoiceStep(state)
        is VoiceEvent.Failed -> if (listening(state)) VoiceStep(idle(state), lines = listOf(message(event.error))) else VoiceStep(state)
    }

    /** A press while busy is the way out of a recognizer or a dialog that never answers. */
    private fun pressIn(state: VoiceState, press: VoiceEvent.Press): VoiceStep = when (state.phase) {
        VoicePhase.IDLE -> press(state, press)
        // A second dialog over the first answers the first as refused; its answer still arrives and is told
        VoicePhase.ASKING_PERMISSION -> VoiceStep(idle(state), lines = listOf(Messages.VOICE_PERMISSION_PENDING))
        else -> VoiceStep(idle(state), listOf(VoiceEffect.Cancel), listOf(Messages.VOICE_CANCELLED))
    }

    private fun heard(state: VoiceState, text: String): VoiceStep = when (val action = VoiceGate.decide(text)) {
        VoiceAction.Ignore -> VoiceStep(idle(state), lines = listOf(Messages.VOICE_NOTHING_HEARD))
        else -> VoiceStep(idle(state), action = action)
    }

    private fun press(state: VoiceState, press: VoiceEvent.Press): VoiceStep {
        val support = press.support ?: return VoiceStep(state, lines = listOf(Messages.VOICE_CHECKING))
        val recognizer = support.recognizer
        return when {
            recognizer == Recognizer.NONE -> VoiceStep(state, lines = VoiceCommands.reply { support }.lines.map { it.text })
            !press.permitted -> VoiceStep(state.copy(phase = VoicePhase.ASKING_PERMISSION), listOf(VoiceEffect.RequestPermission))
            recognizer == Recognizer.ON_DEVICE && support.italian == ItalianModel.DOWNLOADABLE ->
                VoiceStep(state, listOf(VoiceEffect.DownloadModel), listOf(Messages.VOICE_DOWNLOADING))
            else -> start(state, recognizer)
        }
    }

    private fun start(state: VoiceState, recognizer: Recognizer): VoiceStep {
        val warn = recognizer == Recognizer.SYSTEM && !state.warnedSystem
        return VoiceStep(
            state.copy(phase = VoicePhase.STARTING, warnedSystem = state.warnedSystem || warn),
            listOf(VoiceEffect.Start(recognizer)),
            if (warn) listOf(Messages.VOICE_SYSTEM_WARNING) else emptyList(),
        )
    }

    private fun permission(state: VoiceState, granted: Boolean): VoiceStep {
        // Busy with a new session: the answer of an older dialog changes nothing the user is doing now
        if (state.phase != VoicePhase.ASKING_PERMISSION && state.phase != VoicePhase.IDLE) return VoiceStep(state)
        // The finger left the mic while the dialog was up: the user holds it again to speak. Also when the
        // session stopped waiting (pressed again, process recreated): the user still reads the answer
        return VoiceStep(idle(state), lines = listOf(if (granted) Messages.VOICE_PERMISSION_GRANTED else Messages.VOICE_PERMISSION_DENIED))
    }

    private fun release(state: VoiceState): VoiceStep = when (state.phase) {
        VoicePhase.STARTING -> VoiceStep(idle(state), listOf(VoiceEffect.Cancel), listOf(Messages.VOICE_TOO_SHORT))
        VoicePhase.LISTENING -> VoiceStep(state.copy(phase = VoicePhase.RECOGNIZING), listOf(VoiceEffect.Stop))
        else -> VoiceStep(state)
    }

    private fun listening(state: VoiceState) =
        state.phase == VoicePhase.STARTING || state.phase == VoicePhase.LISTENING || state.phase == VoicePhase.RECOGNIZING

    private fun idle(state: VoiceState) = state.copy(phase = VoicePhase.IDLE)

    private fun message(error: VoiceError): String = when (error) {
        VoiceError.NOTHING_HEARD -> Messages.VOICE_NOTHING_HEARD
        VoiceError.NO_MODEL -> Messages.VOICE_NO_MODEL
        VoiceError.NO_PERMISSION -> Messages.VOICE_PERMISSION_DENIED
        VoiceError.AUDIO -> Messages.VOICE_AUDIO_BUSY
        VoiceError.NETWORK -> Messages.VOICE_NO_NETWORK
        VoiceError.SERVICE -> Messages.VOICE_SERVICE_ERROR
    }
}
