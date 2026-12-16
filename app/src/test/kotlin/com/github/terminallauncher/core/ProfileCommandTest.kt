package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileCommandTest {
    private class FakeProfiles(
        var work: ProfileState = ProfileState.RUNNING,
        var private: ProfileState = ProfileState.LOCKED,
        var result: ProfileResult = ProfileResult.DONE,
    ) : ProfileControl {
        val calls = mutableListOf<String>()
        override fun workState() = work
        override fun privateState() = private
        override fun setWorkPaused(paused: Boolean) = result.also { calls += "work paused=$paused" }
        override fun setPrivateOpen(open: Boolean) = result.also { calls += "private open=$open" }
        override fun openPrivateSettings() = true.also { calls += "private settings" }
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
}
