package com.github.terminallauncher.core

/** Profile an app belongs to, as reported by LauncherApps.getProfiles(). */
enum class ProfileKind { MAIN, WORK, PRIVATE }

/**
 * A launchable activity, described without Android types so matching and dispatch stay testable on the JVM.
 *
 * `userSerial` is the profile's serial number (UserManager.getSerialNumberForUser); `platform/` maps it back
 * to a UserHandle. A synthetic entry opens the system "App info" page instead of the app.
 */
data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val userSerial: Long,
    val profile: ProfileKind = ProfileKind.MAIN,
    val isSynthetic: Boolean = false,
)
