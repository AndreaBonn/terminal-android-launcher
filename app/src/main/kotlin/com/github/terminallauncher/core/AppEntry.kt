package com.github.terminallauncher.core

/** Profile an app belongs to, as reported by LauncherApps.getProfiles(); CLONE is Android's app cloning. */
enum class ProfileKind { MAIN, WORK, PRIVATE, CLONE }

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

/**
 * Two apps of the same profile with the same label (two "Contatti" on some phones) could never be opened by
 * name: both match exactly. Such labels get the package name appended so each has a unique exact name.
 */
fun disambiguateLabels(apps: List<AppEntry>): List<AppEntry> {
    val duplicated = apps.groupingBy { it.profile to it.label.lowercase() }.eachCount().filterValues { it > 1 }.keys
    return apps.map { app ->
        if (app.profile to app.label.lowercase() in duplicated) app.copy(label = "${app.label} (${app.packageName})") else app
    }
}
