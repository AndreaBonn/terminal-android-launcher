package com.github.terminallauncher.platform

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import androidx.core.content.ContextCompat
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.ProfileKind
import com.github.terminallauncher.core.disambiguateLabels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Every launchable activity of every profile the launcher can see (main, work, Private space), system and
 * third-party alike; apps of a paused or locked profile are left out, and so is the launcher itself: opening it
 * from itself does nothing, while its name made short queries ambiguous ("chr" matched "Terminal Launcher").
 * Kept current between [start] and [stop]
 * by a LauncherApps.Callback and by the profile availability broadcasts.
 */
class AppCatalog(private val context: Context, private val profiles: ProfileManager = ProfileManager(context)) {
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

    private val profileReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    // One catalog serves every Activity instance (TerminalLauncherApp): listen while at least one is started
    private var users = 0

    /** Call on the main thread, from Activity.onStart; pairs with [stop]. */
    fun start() {
        users++
        if (users == 1) {
            launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
            // System broadcasts reach a not-exported receiver; nothing else can send them to us
            ContextCompat.registerReceiver(context, profileReceiver, profileFilter(), ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        refresh()
    }

    fun stop() {
        if (users == 0) return
        users--
        if (users == 0) {
            launcherApps.unregisterCallback(callback)
            context.unregisterReceiver(profileReceiver)
        }
    }

    fun refresh() {
        state.value = disambiguateLabels(
            launcherApps.profiles.filterNot(profiles::isPaused).flatMap { user ->
                val serial = userManager.getSerialNumberForUser(user)
                val kind = profiles.kindOf(user)
                launcherApps.getActivityList(null, user).map { it.toEntry(serial, kind) }
            }.filterNot { it.packageName == context.packageName },
        )
    }

    /** The component and user to launch for [entry], or null if its profile no longer exists. */
    fun resolve(entry: AppEntry): Pair<ComponentName, UserHandle>? {
        val user = userManager.getUserForSerialNumber(entry.userSerial) ?: return null
        return ComponentName(entry.packageName, entry.activityName) to user
    }

    private fun LauncherActivityInfo.toEntry(serial: Long, profile: ProfileKind): AppEntry {
        val synthetic = componentName.className == SYNTHETIC_ACTIVITY
        val marks = listOfNotNull(
            Messages.WORK_MARK.takeIf { profile == ProfileKind.WORK },
            Messages.PRIVATE_MARK.takeIf { profile == ProfileKind.PRIVATE },
            Messages.CLONE_MARK.takeIf { profile == ProfileKind.CLONE },
            SYNTHETIC_MARK.takeIf { synthetic },
        )
        return AppEntry(
            label = (listOf(label.toString()) + marks).joinToString(" "),
            packageName = componentName.packageName,
            activityName = componentName.className,
            userSerial = serial,
            profile = profile,
            isSynthetic = synthetic,
        )
    }

    private fun profileFilter() = IntentFilter().apply {
        addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
        addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
        addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            addAction(Intent.ACTION_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_PROFILE_ADDED)
            addAction(Intent.ACTION_PROFILE_REMOVED)
        }
    }

    private companion object {
        // PackageManager.APP_DETAILS_ACTIVITY_CLASS_NAME (hidden): the entry LauncherApps adds for an app
        // without a launcher activity, which opens its "App info" page
        const val SYNTHETIC_ACTIVITY = "android.app.AppDetailsActivity"
        const val SYNTHETIC_MARK = "(info)"
    }
}
