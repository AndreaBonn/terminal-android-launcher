package com.github.terminallauncher.platform

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.github.terminallauncher.core.ProfileControl
import com.github.terminallauncher.core.ProfileKind
import com.github.terminallauncher.core.ProfileResult
import com.github.terminallauncher.core.ProfileState

/**
 * Work profile and Private space through the launcher APIs (docs/adr/001-profili.md). Pausing and locking are
 * quiet mode; when unlocking needs a credential the system shows its own screen and this returns NEEDS_CREDENTIAL.
 */
class ProfileManager(private val context: Context) : ProfileControl {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    /**
     * Main, work, private or clone, from LauncherUserInfo.userType on Android 15+. Below 15 the type is not
     * public, so every profile other than the main one is treated as work.
     */
    fun kindOf(user: UserHandle): ProfileKind = when {
        user == Process.myUserHandle() -> ProfileKind.MAIN
        Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM -> ProfileKind.WORK
        else -> when (launcherApps.getLauncherUserInfo(user)?.userType) {
            UserManager.USER_TYPE_PROFILE_MANAGED -> ProfileKind.WORK
            UserManager.USER_TYPE_PROFILE_PRIVATE -> ProfileKind.PRIVATE
            else -> ProfileKind.CLONE
        }
    }

    fun isPaused(user: UserHandle): Boolean = user != Process.myUserHandle() && userManager.isQuietModeEnabled(user)

    override fun workState(): ProfileState = stateOf(profile(ProfileKind.WORK), ProfileState.PAUSED)

    override fun privateState(): ProfileState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return ProfileState.UNSUPPORTED
        return stateOf(profile(ProfileKind.PRIVATE), ProfileState.LOCKED)
    }

    override fun setWorkPaused(paused: Boolean): ProfileResult = requestQuiet(paused, profile(ProfileKind.WORK))

    override fun setPrivateOpen(open: Boolean): ProfileResult = requestQuiet(!open, profile(ProfileKind.PRIVATE))

    /** getPrivateSpaceSettingsIntent exists from Android 16 (API 36); on 15 there is no fallback. */
    override fun openPrivateSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val sender = launcherApps.privateSpaceSettingsIntent ?: return false
        return try {
            context.startIntentSender(sender, null, Intent.FLAG_ACTIVITY_NEW_TASK, Intent.FLAG_ACTIVITY_NEW_TASK, 0)
            true
        } catch (_: IntentSender.SendIntentException) {
            false
        }
    }

    private fun profile(kind: ProfileKind): UserHandle? = launcherApps.profiles.firstOrNull { kindOf(it) == kind }

    private fun stateOf(user: UserHandle?, quietState: ProfileState): ProfileState = when {
        user == null -> ProfileState.ABSENT
        userManager.isQuietModeEnabled(user) -> quietState
        else -> ProfileState.RUNNING
    }

    /** requestQuietModeEnabled exists from Android 9 (API 28); below it pausing is left to Settings. */
    private fun requestQuiet(quiet: Boolean, user: UserHandle?): ProfileResult {
        if (user == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return ProfileResult.DENIED
        return try {
            if (userManager.requestQuietModeEnabled(quiet, user)) ProfileResult.DONE else ProfileResult.NEEDS_CREDENTIAL
        } catch (_: SecurityException) {
            ProfileResult.DENIED
        } catch (_: IllegalArgumentException) {
            ProfileResult.DENIED
        }
    }
}
