package com.github.terminallauncher.platform

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.AppOpener
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.TerminalLine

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
) : AppOpener {
    /** Opens [app] and returns the line to print. */
    override fun open(app: AppEntry): TerminalLine {
        val (component, user) = resolve(app) ?: return error(Messages.launchFailed(app.label))
        return try {
            if (app.isSynthetic) {
                gateway.startDetails(component, user, null, null)
            } else {
                gateway.startMain(component, user, null, null)
            }
            TerminalLine(Messages.launched(app.label))
        } catch (_: ActivityNotFoundException) {
            error(Messages.launchFailed(app.label))
        } catch (_: SecurityException) {
            error(Messages.launchDenied(app.label))
        }
    }

    private fun error(text: String) = TerminalLine(text, LineKind.ERROR)
}
