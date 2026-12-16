package com.github.terminallauncher.platform

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.ProfileKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Every launchable activity of the main profile, system and third-party alike, kept current by a
 * LauncherApps.Callback between [start] and [stop]. No filter by origin: what the system launcher shows, we show.
 */
class AppCatalog(context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val state = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = state.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(packages: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packages: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    /** Call on the main thread, from Activity.onStart. */
    fun start() {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun stop() {
        launcherApps.unregisterCallback(callback)
    }

    fun refresh() {
        val user = Process.myUserHandle()
        val serial = userManager.getSerialNumberForUser(user)
        state.value = launcherApps.getActivityList(null, user).map { it.toEntry(serial, ProfileKind.MAIN) }
    }

    /** The component and user to launch for [entry], or null if its profile no longer exists. */
    fun resolve(entry: AppEntry): Pair<ComponentName, UserHandle>? {
        val user = userManager.getUserForSerialNumber(entry.userSerial) ?: return null
        return ComponentName(entry.packageName, entry.activityName) to user
    }

    private fun LauncherActivityInfo.toEntry(serial: Long, profile: ProfileKind): AppEntry {
        val synthetic = componentName.className == SYNTHETIC_ACTIVITY
        val name = label.toString()
        return AppEntry(
            label = if (synthetic) "$name $SYNTHETIC_MARK" else name,
            packageName = componentName.packageName,
            activityName = componentName.className,
            userSerial = serial,
            profile = profile,
            isSynthetic = synthetic,
        )
    }

    private companion object {
        // PackageManager.APP_DETAILS_ACTIVITY_CLASS_NAME (hidden): the entry LauncherApps adds for an app
        // without a launcher activity, which opens its "App info" page
        const val SYNTHETIC_ACTIVITY = "android.app.AppDetailsActivity"
        const val SYNTHETIC_MARK = "(info)"
    }
}
