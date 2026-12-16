package com.github.terminallauncher.walk

import com.github.terminallauncher.core.ItalianModel
import com.github.terminallauncher.core.VoiceEffect
import com.github.terminallauncher.core.VoiceAction
import com.github.terminallauncher.core.VoiceError
import com.github.terminallauncher.core.VoiceEvent
import com.github.terminallauncher.core.VoicePhase
import com.github.terminallauncher.core.VoiceSession
import com.github.terminallauncher.core.VoiceState
import com.github.terminallauncher.core.VoiceSupport
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * T4, the hold-to-talk session: the real VoiceSession reducer against a fake recognizer and permission dialog
 * that only call back when they are in use, as Android's do. Residue, not explored: a callback that arrives
 * after Cancel. AndroidVoiceRecognizer.Listener forwards only the current recognizer's callbacks, so it never
 * reaches the reducer; that guard is platform code, checked on the emulator, not here.
 */
class VoiceSessionWalkTest {
    class System(private val support: VoiceSupport?) {
        var state = VoiceState()
        var permitted = false
        var dialog = false
        var open = false
        var readied = false

        /** A session that went back to IDLE with no line and no action: the user would not know why it stopped. */
        var silentStop = false

        fun send(event: VoiceEvent) {
            val before = state.phase
            val step = VoiceSession.next(state, event)
            state = step.state
            step.effects.forEach(::apply)
            if (before != VoicePhase.IDLE && state.phase == VoicePhase.IDLE && step.lines.isEmpty() && (step.action == null || step.action == VoiceAction.Ignore)) silentStop = true
        }

        fun press() = send(VoiceEvent.Press(support, permitted))

        private fun apply(effect: VoiceEffect) {
            when (effect) {
                VoiceEffect.RequestPermission -> dialog = true
                is VoiceEffect.Start -> { open = true; readied = false }
                VoiceEffect.Cancel -> open = false
                VoiceEffect.Stop, VoiceEffect.DownloadModel -> Unit
            }
        }

        /** The recognizer's last callback: it is done and the mic is closed. */
        fun finish(event: VoiceEvent) {
            open = false
            send(event)
        }
    }

    data class Obs(val phase: VoicePhase, val open: Boolean, val dialog: Boolean, val permitted: Boolean, val warned: Boolean, val silentStop: Boolean)

    private val busy = setOf(VoicePhase.STARTING, VoicePhase.LISTENING, VoicePhase.RECOGNIZING)

    private fun model(support: VoiceSupport?) = StateModel(
        system = { System(support) },
        events = mapOf<String, (System) -> Unit>(
            "press" to { it.press() },
            "release" to { it.send(VoiceEvent.Release) },
            "ready" to { if (it.open && !it.readied) { it.readied = true; it.send(VoiceEvent.Ready) } },
            "heard" to { if (it.open) it.finish(VoiceEvent.Heard("chrome")) },
            "failed" to { if (it.open) it.finish(VoiceEvent.Failed(VoiceError.NOTHING_HEARD)) },
            "heardEmpty" to { if (it.open) it.finish(VoiceEvent.Heard("")) },
            "grant" to { if (it.dialog) { it.dialog = false; it.permitted = true; it.send(VoiceEvent.Permission(true)) } },
            "deny" to { if (it.dialog) { it.dialog = false; it.send(VoiceEvent.Permission(false)) } },
        ),
        observe = { Obs(it.state.phase, it.open, it.dialog, it.permitted, it.state.warnedSystem, it.silentStop) },
        rules = mapOf(
            // Plan T4 (approved 2026-12-16): releasing before the listening starts does not leave the mic open
            "the recognizer runs only in a busy phase" to Rule({ it.open == (it.phase in busy) }, Obs(VoicePhase.IDLE, true, false, true, false, false)),
            // A press while asking leaves the dialog up and the session idle; its answer is still told (D3, D4)
            "asking has a dialog to answer" to Rule(
                { it.phase != VoicePhase.ASKING_PERMISSION || it.dialog },
                Obs(VoicePhase.ASKING_PERMISSION, false, false, false, false, false),
            ),
            // Plan T4: every way the mic stops has its message; ui-ux.md, no state without a message
            "every stop says why" to Rule({ !it.silentStop }, Obs(VoicePhase.IDLE, false, false, true, false, true)),
        ),
        final = { true },
        label = { o -> o.phase.name },
        declared = if (support?.recognizer == com.github.terminallauncher.core.Recognizer.ON_DEVICE && support.italian == ItalianModel.INSTALLED) {
            VoicePhase.entries.map { it.name }
        } else {
            emptyList()
        },
    )

    @Test
    fun walk_everyPhone_hasNoFindings() {
        val phones = listOf(
            VoiceSupport(onDevice = true, italian = ItalianModel.INSTALLED, system = true),
            VoiceSupport(onDevice = false, italian = ItalianModel.UNKNOWN, system = true),
            VoiceSupport(onDevice = true, italian = ItalianModel.DOWNLOADABLE, system = false),
            VoiceSupport(onDevice = false, italian = ItalianModel.UNKNOWN, system = false),
            null,
        )
        // A phone whose press never opens the recognizer or a dialog: every event but press has nothing to act on
        val recognizerEvents = listOf("ready", "heard", "failed", "heardEmpty", "release", "grant", "deny", "press")
        val mute = mapOf(phones[2] to recognizerEvents, phones[3] to recognizerEvents, phones[4] to recognizerEvents)
        val findings = phones.flatMap { phone ->
            val allowed = mute[phone].orEmpty().map { "SILENT EVENT $it: never changes the state" }
            StateWalk.run(model(phone)).findings.filterNot { it in allowed }.map { "$phone: $it" }
        }
        assertEquals(emptyList<String>(), findings)
    }

    /** Plan T4: press asks for the permission or starts; release stops or cancels; every callback ends in IDLE. */
    @Test
    fun walk_transitionsMatchThePlan() {
        val expected = setOf(
            "IDLE --press--> ASKING_PERMISSION", "IDLE --press--> STARTING",
            "ASKING_PERMISSION --grant--> IDLE", "ASKING_PERMISSION --deny--> IDLE", "ASKING_PERMISSION --press--> IDLE",
            "IDLE --grant--> IDLE", "IDLE --deny--> IDLE",
        ) + listOf("STARTING", "LISTENING", "RECOGNIZING").flatMap { busy ->
            listOf("heard", "failed", "heardEmpty", "press").map { "$busy --$it--> IDLE" }
        } + setOf(
            "STARTING --ready--> LISTENING", "STARTING --release--> IDLE", "LISTENING --release--> RECOGNIZING",
        )
        val observed = StateWalk.run(model(VoiceSupport(onDevice = true, italian = ItalianModel.INSTALLED, system = true))).transitions
        assertEquals(expected.sorted(), observed.sorted())
    }
}
