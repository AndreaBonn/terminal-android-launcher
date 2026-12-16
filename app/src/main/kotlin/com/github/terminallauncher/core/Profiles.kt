package com.github.terminallauncher.core

/** RUNNING = available (private space unlocked); PAUSED and LOCKED = quiet mode on. */
enum class ProfileState { ABSENT, RUNNING, PAUSED, LOCKED, UNSUPPORTED }

/** NEEDS_CREDENTIAL: the system shows its own unlock screen; DENIED: the system refused the request. */
enum class ProfileResult { DONE, NEEDS_CREDENTIAL, DENIED }

/** Work profile and Private space, implemented by platform/ProfileManager. Unlocking is always the system's. */
interface ProfileControl {
    fun workState(): ProfileState
    fun privateState(): ProfileState
    fun setWorkPaused(paused: Boolean): ProfileResult
    fun setPrivateOpen(open: Boolean): ProfileResult

    /** Opens the system Private space settings; false if the system gives no way to. */
    fun openPrivateSettings(): Boolean
}

/** `profilo` and `privato` commands. */
object ProfileCommands {
    fun reply(command: Command, profiles: ProfileControl): Reply = when (command) {
        is Command.Profile -> work(command.action, profiles)
        is Command.Private -> private(command.action, profiles)
        else -> Reply()
    }

    private fun work(action: ProfileAction?, profiles: ProfileControl): Reply {
        val state = profiles.workState()
        if (state == ProfileState.ABSENT) return Reply.text(Messages.NO_WORK_PROFILE)
        if (action == null) return Reply.text(Messages.workStatus(state))
        val pause = action == ProfileAction.PAUSE
        return when (profiles.setWorkPaused(pause)) {
            ProfileResult.DONE -> Reply.text(if (pause) Messages.WORK_PAUSED else Messages.WORK_RESUMED)
            ProfileResult.NEEDS_CREDENTIAL -> Reply.text(Messages.WORK_UNLOCK_PROMPT)
            ProfileResult.DENIED -> Reply.error(Messages.PROFILE_DENIED)
        }
    }

    private fun private(action: PrivateAction?, profiles: ProfileControl): Reply {
        when (val state = profiles.privateState()) {
            ProfileState.UNSUPPORTED -> return Reply.text(Messages.PRIVATE_UNSUPPORTED)
            ProfileState.ABSENT -> return Reply.text(Messages.NO_PRIVATE_SPACE)
            else -> if (action == null) return Reply.text(Messages.privateStatus(state))
        }
        val open = action == PrivateAction.OPEN
        return when (profiles.setPrivateOpen(open)) {
            ProfileResult.DONE -> Reply.text(if (open) Messages.PRIVATE_OPENED else Messages.PRIVATE_CLOSED)
            ProfileResult.NEEDS_CREDENTIAL -> Reply.text(Messages.PRIVATE_UNLOCK_PROMPT)
            ProfileResult.DENIED -> privateFallback(profiles)
        }
    }

    private fun privateFallback(profiles: ProfileControl): Reply =
        if (profiles.openPrivateSettings()) Reply.text(Messages.PRIVATE_SETTINGS_OPENED) else Reply.error(Messages.PROFILE_DENIED)
}
