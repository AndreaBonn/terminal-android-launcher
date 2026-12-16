package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileCommandTest {
    private class FakeProfiles(
        var work: ProfileState = ProfileState.RUNNING,
        var private: ProfileState = ProfileState.LOCKED,
        var result: ProfileResult = ProfileResult.DONE,
        var settingsAvailable: Boolean = true,
    ) : ProfileControl {
        val calls = mutableListOf<String>()
        override fun workState() = work
        override fun privateState() = private
        override fun setWorkPaused(paused: Boolean) = result.also { calls += "work paused=$paused" }
        override fun setPrivateOpen(open: Boolean) = result.also { calls += "private open=$open" }
        override fun openPrivateSettings() = settingsAvailable.also { calls += "private settings" }
    }

    private fun text(command: Command, profiles: ProfileControl) =
        ProfileCommands.reply(command, profiles).lines.map { it.text }

    @Test
    fun workPause_running_pausesAndConfirms() {
        val profiles = FakeProfiles()
        assertEquals(listOf(Messages.WORK_PAUSED), text(Command.Profile(ProfileAction.PAUSE), profiles))
        assertEquals(listOf("work paused=true"), profiles.calls)
    }

    @Test
    fun workResume_needsCredential_saysTheSystemAsks() {
        val profiles = FakeProfiles(work = ProfileState.PAUSED, result = ProfileResult.NEEDS_CREDENTIAL)
        assertEquals(listOf(Messages.WORK_UNLOCK_PROMPT), text(Command.Profile(ProfileAction.RESUME), profiles))
    }

    @Test
    fun workCommand_noProfile_saysThereIsNone() {
        val profiles = FakeProfiles(work = ProfileState.ABSENT)
        assertEquals(listOf(Messages.NO_WORK_PROFILE), text(Command.Profile(ProfileAction.PAUSE), profiles))
        assertEquals(emptyList<String>(), profiles.calls)
    }

    @Test
    fun workStatus_printsState() {
        assertEquals(listOf(Messages.workStatus(ProfileState.PAUSED)), text(Command.Profile(null), FakeProfiles(work = ProfileState.PAUSED)))
    }

    @Test
    fun private_unsupportedAndroid_saysNotAvailable() {
        val profiles = FakeProfiles(private = ProfileState.UNSUPPORTED)
        assertEquals(listOf(Messages.PRIVATE_UNSUPPORTED), text(Command.Private(PrivateAction.OPEN), profiles))
        assertEquals(emptyList<String>(), profiles.calls)
    }

    @Test
    fun privateOpen_needsCredential_saysTheSystemAsks() {
        val profiles = FakeProfiles(result = ProfileResult.NEEDS_CREDENTIAL)
        assertEquals(listOf(Messages.PRIVATE_UNLOCK_PROMPT), text(Command.Private(PrivateAction.OPEN), profiles))
    }

    @Test
    fun privateOpen_denied_fallsBackToPrivateSpaceSettings() {
        val profiles = FakeProfiles(result = ProfileResult.DENIED)
        assertEquals(listOf(Messages.PRIVATE_SETTINGS_OPENED), text(Command.Private(PrivateAction.OPEN), profiles))
        assertEquals(listOf("private open=true", "private settings"), profiles.calls)
    }

    @Test
    fun privateClose_locks() {
        val profiles = FakeProfiles(private = ProfileState.RUNNING)
        assertEquals(listOf(Messages.PRIVATE_CLOSED), text(Command.Private(PrivateAction.CLOSE), profiles))
        assertEquals(listOf("private open=false"), profiles.calls)
    }

    @Test
    fun private_absent_saysThereIsNone() {
        assertEquals(listOf(Messages.NO_PRIVATE_SPACE), text(Command.Private(null), FakeProfiles(private = ProfileState.ABSENT)))
    }
    @Test
    fun workResume_done_reportsActive() {
        assertEquals(listOf("profilo di lavoro attivo"), text(Command.Profile(ProfileAction.RESUME), FakeProfiles(work = ProfileState.PAUSED)))
    }

    @Test
    fun workResume_denied_reportsRejection() {
        val reply = ProfileCommands.reply(Command.Profile(ProfileAction.RESUME), FakeProfiles(result = ProfileResult.DENIED))
        assertEquals(listOf(TerminalLine("il sistema non ha accettato la richiesta", LineKind.ERROR)), reply.lines)
    }

    @Test
    fun privateStatus_running_reportsOpen() {
        assertEquals(listOf("spazio privato: aperto"), text(Command.Private(null), FakeProfiles(private = ProfileState.RUNNING)))
    }

    @Test
    fun privateStatus_locked_reportsClosed() {
        assertEquals(listOf("spazio privato: chiuso"), text(Command.Private(null), FakeProfiles(private = ProfileState.LOCKED)))
    }

    @Test
    fun privateOpen_done_reportsOpen() {
        assertEquals(listOf("spazio privato aperto"), text(Command.Private(PrivateAction.OPEN), FakeProfiles()))
    }

    @Test
    fun privateOpen_deniedWithoutSettings_reportsRejection() {
        val profiles = FakeProfiles(result = ProfileResult.DENIED, settingsAvailable = false)
        assertEquals(listOf("il sistema non ha accettato la richiesta"), text(Command.Private(PrivateAction.OPEN), profiles))
    }

}
