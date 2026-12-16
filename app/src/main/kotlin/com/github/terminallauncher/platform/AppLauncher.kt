package com.github.terminallauncher.platform

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.Messages

/** The LauncherApps calls AppLauncher makes, behind an interface so a test can record the arguments. */
interface LauncherGateway {
    fun startMain(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?)
    fun startDetails(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?)
}

class SystemLauncherGateway(private val launcherApps: LauncherApps) : LauncherGateway {
    override fun startMain(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?) =
        launcherApps.startMainActivity(component, user, sourceBounds, opts)

    override fun startDetails(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?) =
        launcherApps.startAppDetailsActivity(component, user, sourceBounds, opts)
}

/**
 * The only place an app is opened (invariant I1). Same call as the system launcher, with no bounds, options,
 * flags or extras (I4): the app's own lock (bank fingerprint, PIN) runs exactly as from its icon.
 */
class AppLauncher(
    private val gateway: LauncherGateway,
    private val resolve: (AppEntry) -> Pair<ComponentName, UserHandle>?,
) {
    /** Opens [app] and returns the line to print. */
    fun launch(app: AppEntry): String {
        val (component, user) = resolve(app) ?: return Messages.launchFailed(app.label)
        return try {
            if (app.isSynthetic) {
                gateway.startDetails(component, user, null, null)
            } else {
                gateway.startMain(component, user, null, null)
            }
            Messages.launched(app.label)
        } catch (_: ActivityNotFoundException) {
            Messages.launchFailed(app.label)
        } catch (_: SecurityException) {
            Messages.launchDenied(app.label)
        }
    }
}
