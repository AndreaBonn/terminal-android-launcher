package com.github.terminallauncher.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.terminallauncher.core.AppGlyphs
import com.github.terminallauncher.core.VoicePhase

const val MIC_TAG = "terminal-mic"
private val MIC_MIN_SIZE = 48.dp

/**
 * What the button reads in each phase (the microphone icon when idle), all five characters wide so the prompt never moves while listening
 * (decision N2). [REC] is what Messages.VOICE_TOO_SHORT tells the user to wait for.
 */
fun micLabel(phase: VoicePhase): String = when (phase) {
    VoicePhase.LISTENING -> "[REC]"
    VoicePhase.STARTING, VoicePhase.RECOGNIZING -> "[...]"
    VoicePhase.IDLE, VoicePhase.ASKING_PERMISSION -> "[ ${AppGlyphs.MICROPHONE} ]"
}

/**
 * Hold to talk: finger down starts listening, finger up (or a cancelled gesture) stops and sends. TalkBack, which
 * cannot hold, gets one action that starts and then stops the listening.
 */
@Composable
fun MicButton(voice: VoiceController) {
    val phase by voice.phase.collectAsStateWithLifecycle()
    val colors = TerminalPalette.current
    val label = micLabel(phase)
    Box(
        Modifier.padding(start = 4.dp).sizeIn(minWidth = MIC_MIN_SIZE, minHeight = MIC_MIN_SIZE)
            .border(1.dp, if (phase == VoicePhase.LISTENING) colors.accent else colors.text)
            .testTag(MIC_TAG)
            .pointerInput(voice) { awaitEachGesture { holdToTalk(voice) } }
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = "microfono"
                stateDescription = micState(phase)
                // TalkBack cannot hold: after its single action it hears the phase change instead of feeling it
                liveRegion = LiveRegionMode.Polite
                onClick(label = "avvia o ferma l'ascolto") { voice.toggle(); true }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(withIcons(label), style = inputStyle()) }
}

/**
 * Listens until every finger is up, wherever it moved: sliding a few dp off the button must not cut the sentence.
 * The release runs also when the gesture is cancelled or the composition leaves (finally), so the mic never
 * stays open; VoiceSession ignores a release when nothing is listening.
 */
private suspend fun AwaitPointerEventScope.holdToTalk(voice: VoiceController) {
    awaitFirstDown()
    voice.press()
    try {
        do {
            val event = awaitPointerEvent()
        } while (event.changes.any { it.pressed })
    } finally {
        voice.release()
    }
}

/** What TalkBack says the button is doing, in words. */
fun micState(phase: VoicePhase): String = when (phase) {
    VoicePhase.IDLE, VoicePhase.ASKING_PERMISSION -> "pronto"
    VoicePhase.STARTING -> "in avvio"
    VoicePhase.LISTENING -> "in ascolto"
    VoicePhase.RECOGNIZING -> "riconoscimento in corso"
}
