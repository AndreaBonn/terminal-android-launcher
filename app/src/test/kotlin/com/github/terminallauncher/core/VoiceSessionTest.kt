package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceSessionTest {
    private val onDevice = VoiceSupport(onDevice = true, italian = ItalianModel.INSTALLED, system = true)
    private val systemOnly = VoiceSupport(onDevice = false, italian = ItalianModel.UNKNOWN, system = true)

    private fun run(vararg events: VoiceEvent): List<VoiceStep> {
        var state = VoiceState()
        return events.map { event -> VoiceSession.next(state, event).also { state = it.state } }
    }

    @Test
    fun holdSpeakRelease_runsWhatWasHeard() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = true), VoiceEvent.Ready, VoiceEvent.Release, VoiceEvent.Heard("chrome"))
        assertEquals(listOf(VoiceEffect.Start(Recognizer.ON_DEVICE)), steps[0].effects)
        assertEquals(VoicePhase.LISTENING, steps[1].state.phase)
        assertEquals(listOf(VoiceEffect.Stop), steps[2].effects)
        assertEquals(VoiceAction.Run("chrome"), steps[3].action)
        assertEquals(VoicePhase.IDLE, steps[3].state.phase)
    }

    @Test
    fun aDestructiveLine_goesToThePrompt() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = true), VoiceEvent.Ready, VoiceEvent.Release, VoiceEvent.Heard("disinstalla chrome"))
        assertEquals(VoiceAction.Fill("disinstalla chrome"), steps.last().action)
    }

    @Test
    fun releaseBeforeTheRecognizerIsReady_cancelsAndSaysToHoldLonger() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = true), VoiceEvent.Release)
        assertEquals(listOf(VoiceEffect.Cancel), steps[1].effects)
        assertEquals(listOf(Messages.VOICE_TOO_SHORT), steps[1].lines)
        assertEquals(VoicePhase.IDLE, steps[1].state.phase)
    }

    @Test
    fun withoutPermission_asksForIt_andAGrantSaysToTryAgain() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = false), VoiceEvent.Release, VoiceEvent.Permission(granted = true))
        assertEquals(listOf(VoiceEffect.RequestPermission), steps[0].effects)
        assertEquals(emptyList<VoiceEffect>(), steps[1].effects)
        assertEquals(listOf(Messages.VOICE_PERMISSION_GRANTED), steps[2].lines)
        assertEquals(VoicePhase.IDLE, steps[2].state.phase)
    }

    @Test
    fun aRefusedPermission_saysSo() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = false), VoiceEvent.Permission(granted = false))
        assertEquals(listOf(Messages.VOICE_PERMISSION_DENIED), steps[1].lines)
    }

    @Test
    fun theSystemService_warnsOnlyTheFirstTime() {
        val steps = run(
            VoiceEvent.Press(systemOnly, permitted = true), VoiceEvent.Failed(VoiceError.NOTHING_HEARD),
            VoiceEvent.Press(systemOnly, permitted = true),
        )
        assertEquals(listOf(Messages.VOICE_SYSTEM_WARNING), steps[0].lines)
        assertEquals(listOf(VoiceEffect.Start(Recognizer.SYSTEM)), steps[0].effects)
        assertEquals(emptyList<String>(), steps[2].lines)
    }

    @Test
    fun noRecognizer_orTheFirstCheckStillRunning_explainsAndStaysIdle() {
        val none = VoiceSupport(onDevice = false, italian = ItalianModel.UNKNOWN, system = false)
        assertEquals(listOf(Messages.VOICE_NONE), run(VoiceEvent.Press(none, permitted = true))[0].lines)
        assertEquals(listOf(Messages.VOICE_CHECKING), run(VoiceEvent.Press(null, permitted = true))[0].lines)
        assertEquals(VoicePhase.IDLE, run(VoiceEvent.Press(null, permitted = true))[0].state.phase)
    }

    @Test
    fun aModelToDownload_startsTheDownload_insteadOfListening() {
        val toDownload = onDevice.copy(italian = ItalianModel.DOWNLOADABLE)
        val step = run(VoiceEvent.Press(toDownload, permitted = true))[0]
        assertEquals(listOf(VoiceEffect.DownloadModel), step.effects)
        assertEquals(listOf(Messages.VOICE_DOWNLOADING), step.lines)
        assertEquals(VoicePhase.IDLE, step.state.phase)
    }

    @Test
    fun everyError_hasItsMessage_andReturnsToIdle() {
        val expected = mapOf(
            VoiceError.NOTHING_HEARD to Messages.VOICE_NOTHING_HEARD,
            VoiceError.NO_MODEL to Messages.VOICE_NO_MODEL,
            VoiceError.NO_PERMISSION to Messages.VOICE_PERMISSION_DENIED,
            VoiceError.SERVICE to Messages.VOICE_SERVICE_ERROR,
            VoiceError.AUDIO to Messages.VOICE_AUDIO_BUSY,
            VoiceError.NETWORK to Messages.VOICE_NO_NETWORK,
        )
        for ((error, line) in expected) {
            val steps = run(VoiceEvent.Press(onDevice, permitted = true), VoiceEvent.Ready, VoiceEvent.Failed(error))
            assertEquals(listOf(line), steps.last().lines)
            assertEquals(VoicePhase.IDLE, steps.last().state.phase)
        }
    }

    @Test
    fun anEmptyResult_saysNothingWasHeard() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = true), VoiceEvent.Ready, VoiceEvent.Release, VoiceEvent.Heard(" . "))
        assertEquals(listOf(Messages.VOICE_NOTHING_HEARD), steps.last().lines)
        assertEquals(VoicePhase.IDLE, steps.last().state.phase)
    }

    /** A recognizer that never answers after stop must not lock the mic: pressing again cancels it. */
    @Test
    fun pressWhileBusy_cancelsAndSaysSo() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = true), VoiceEvent.Ready, VoiceEvent.Release, VoiceEvent.Press(onDevice, permitted = true))
        assertEquals(listOf(VoiceEffect.Cancel), steps.last().effects)
        assertEquals(listOf(Messages.VOICE_CANCELLED), steps.last().lines)
        assertEquals(VoicePhase.IDLE, steps.last().state.phase)
    }

    /** A second dialog over the first would answer the first as refused: the press only says to answer it. */
    @Test
    fun pressWhileAskingPermission_doesNotOpenASecondDialog() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = false), VoiceEvent.Press(onDevice, permitted = false))
        assertEquals(emptyList<VoiceEffect>(), steps.last().effects)
        assertEquals(listOf(Messages.VOICE_PERMISSION_PENDING), steps.last().lines)
        assertEquals(VoicePhase.IDLE, steps.last().state.phase)
    }

    /** The answer of a dialog the session no longer waits for (pressed again, process recreated) is still told. */
    @Test
    fun aPermissionAnswerWhenIdle_isStillTold() {
        assertEquals(listOf(Messages.VOICE_PERMISSION_GRANTED), VoiceSession.next(VoiceState(), VoiceEvent.Permission(true)).lines)
        assertEquals(listOf(Messages.VOICE_PERMISSION_DENIED), VoiceSession.next(VoiceState(), VoiceEvent.Permission(false)).lines)
    }

    @Test
    fun recognizerEvents_whenNoSessionRuns_changeNothing() {
        val idle = VoiceState()
        for (event in listOf(VoiceEvent.Ready, VoiceEvent.Heard("chrome"), VoiceEvent.Failed(VoiceError.SERVICE))) {
            assertEquals(VoiceStep(idle), VoiceSession.next(idle, event))
        }
    }

    @Test
    fun aResultBeforeRelease_endsTheSession_andTheLateReleaseDoesNothing() {
        val steps = run(VoiceEvent.Press(onDevice, permitted = true), VoiceEvent.Ready, VoiceEvent.Heard("chrome"), VoiceEvent.Release)
        assertEquals(VoiceAction.Run("chrome"), steps[2].action)
        assertEquals(VoiceStep(steps[2].state), steps[3])
    }
}
