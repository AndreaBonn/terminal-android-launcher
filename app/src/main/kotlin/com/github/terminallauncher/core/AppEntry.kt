package com.github.terminallauncher.core

/** Profile an app belongs to, as reported by LauncherApps.getProfiles(); CLONE is Android's app cloning. */
enum class ProfileKind { MAIN, WORK, PRIVATE, CLONE }

/** Profile kind from LauncherUserInfo.userType (Android 15+); values are UserManager.USER_TYPE_PROFILE_*. */
object ProfileKinds {
    private const val PRIVATE_TYPE = "android.os.usertype.profile.PRIVATE"
    private const val CLONE_TYPE = "android.os.usertype.profile.CLONE"

    /** Private and clone are recognized by name; managed, unknown or missing types stay work, as below 15. */
    fun fromUserType(type: String?): ProfileKind = when (type) {
        PRIVATE_TYPE -> ProfileKind.PRIVATE
        CLONE_TYPE -> ProfileKind.CLONE
        else -> ProfileKind.WORK
    }
}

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
) {
    val ref: AppRef get() = AppRef(packageName, activityName, userSerial)
}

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
