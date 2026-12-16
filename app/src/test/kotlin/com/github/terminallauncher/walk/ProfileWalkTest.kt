package com.github.terminallauncher.walk

import com.github.terminallauncher.core.Command
import com.github.terminallauncher.core.CommandParser
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.ProfileCommands
import com.github.terminallauncher.core.ProfileControl
import com.github.terminallauncher.core.ProfileResult
import com.github.terminallauncher.core.ProfileState
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M6, `profilo lavoro` and `privato` against profile states the system owns (quiet mode, docs/adr/001-profili.md).
 * The commands are the real ProfileCommands; the system is a fake that moves as UserManager does: quiet mode
 * turns on at once, turning it off may need the user's credential on the system's own screen.
 */
class ProfileWalkTest {
    class FakeSystem(var work: ProfileState, var private: ProfileState, val credential: Boolean) : ProfileControl {
        var unlockScreen = false
        override fun workState() = work
        override fun privateState() = private

        override fun setWorkPaused(paused: Boolean) = request(work, paused, ProfileState.PAUSED) { work = it }

        override fun setPrivateOpen(open: Boolean) = request(private, !open, ProfileState.LOCKED) { private = it }

        // Android 15 has no Private space settings intent (ProfileManager.openPrivateSettings)
        override fun openPrivateSettings() = false

        // ProfileManager.requestQuiet: no profile is DENIED; quiet on is DONE; quiet off may need the credential
        private fun request(state: ProfileState, quiet: Boolean, quietState: ProfileState, set: (ProfileState) -> Unit): ProfileResult {
            if (state == ProfileState.ABSENT || state == ProfileState.UNSUPPORTED) return ProfileResult.DENIED
            if (!quiet && credential && state != ProfileState.RUNNING) {
                unlockScreen = true
                return ProfileResult.NEEDS_CREDENTIAL
            }
            set(if (quiet) quietState else ProfileState.RUNNING)
            return ProfileResult.DONE
        }
    }

    class System(work: ProfileState, private: ProfileState, credential: Boolean) {
        val profiles = FakeSystem(work, private, credential)
        var last: String? = null

        fun type(line: String) {
            last = ProfileCommands.reply(CommandParser.parse(line) as Command, profiles).lines.joinToString { it.text }
        }
    }

    data class Obs(val work: ProfileState, val private: ProfileState, val last: String?, val unlockScreen: Boolean)

    private fun events(credential: Boolean): Map<String, (System) -> Unit> = listOf(
        "profilo lavoro", "profilo lavoro pausa", "profilo lavoro riprendi", "privato", "privato apri", "privato chiudi",
    ).associateWith { line -> { sys: System -> sys.type(line) } } + if (!credential) emptyMap() else mapOf(
        // The user enters the credential on the system screen: quiet mode goes off; no command answered this
        "unlock" to { sys: System ->
            if (sys.profiles.unlockScreen) {
                sys.last = null
                sys.profiles.unlockScreen = false
                if (sys.profiles.work == ProfileState.PAUSED) sys.profiles.work = ProfileState.RUNNING
                if (sys.profiles.private == ProfileState.LOCKED) sys.profiles.private = ProfileState.RUNNING
            }
        },
    )

    /** Each message that states a profile state, with the state it claims (Messages, ADR 001). */
    private fun claims(o: Obs): Boolean = when (o.last) {
        Messages.WORK_PAUSED, Messages.workStatus(ProfileState.PAUSED) -> o.work == ProfileState.PAUSED
        Messages.WORK_RESUMED, Messages.workStatus(ProfileState.RUNNING) -> o.work == ProfileState.RUNNING
        Messages.PRIVATE_CLOSED, Messages.privateStatus(ProfileState.LOCKED) -> o.private == ProfileState.LOCKED
        Messages.PRIVATE_OPENED, Messages.privateStatus(ProfileState.RUNNING) -> o.private == ProfileState.RUNNING
        Messages.NO_WORK_PROFILE -> o.work == ProfileState.ABSENT
        Messages.NO_PRIVATE_SPACE -> o.private == ProfileState.ABSENT
        Messages.WORK_UNLOCK_PROMPT, Messages.PRIVATE_UNLOCK_PROMPT -> o.unlockScreen
        else -> true
    }

    private fun model(work: ProfileState, private: ProfileState, credential: Boolean) = StateModel(
        system = { System(work, private, credential) },
        events = events(credential),
        observe = { Obs(it.profiles.work, it.profiles.private, it.last, it.profiles.unlockScreen) },
        rules = mapOf(
            // docs/adr/001-profili.md: the terminal reports what the system did, the unlock stays the system's
            "the reply matches the profile state" to Rule(::claims, Obs(ProfileState.RUNNING, ProfileState.ABSENT, Messages.WORK_PAUSED, false)),
        ),
        final = { true },
        label = { o -> "work ${o.work}, private ${o.private}" },
    )

    @Test
    fun walk_everyPhone_hasNoFindings() {
        val phones = listOf(
            Triple(ProfileState.RUNNING, ProfileState.RUNNING, true),
            Triple(ProfileState.RUNNING, ProfileState.RUNNING, false),
            Triple(ProfileState.ABSENT, ProfileState.ABSENT, false),
            Triple(ProfileState.PAUSED, ProfileState.UNSUPPORTED, true),
        )
        val findings = phones.flatMap { (w, p, c) -> StateWalk.run(model(w, p, c)).findings.map { "$w/$p/$c: $it" } }
        assertEquals(emptyList<String>(), findings)
    }

    /** ADR 001: pause and resume, close and open, each through quiet mode; with a credential, after the unlock. */
    @Test
    fun walk_transitionsMatchTheSpec() {
        val r = ProfileState.RUNNING
        val expected = setOf(
            "work RUNNING, private RUNNING --profilo lavoro pausa--> work PAUSED, private RUNNING",
            "work PAUSED, private RUNNING --unlock--> work RUNNING, private RUNNING",
            "work RUNNING, private RUNNING --privato chiudi--> work RUNNING, private LOCKED",
            "work RUNNING, private LOCKED --unlock--> work RUNNING, private RUNNING",
        )
        val observed = StateWalk.run(model(r, r, credential = true)).transitions
        assertEquals(emptySet<String>(), expected - observed)
        // With a credential, `riprendi` and `apri` only bring up the system's screen: no direct way back to RUNNING
        val bypass = observed.filter {
            it.startsWith("work PAUSED") && it.contains("riprendi--> work RUNNING") ||
                it.contains("private LOCKED --privato apri--> ") && it.endsWith("private RUNNING")
        }
        assertEquals(emptyList<String>(), bypass)
    }
}
