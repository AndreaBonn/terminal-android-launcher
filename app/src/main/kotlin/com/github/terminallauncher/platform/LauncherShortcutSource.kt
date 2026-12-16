package com.github.terminallauncher.platform

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.UserHandle
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.ShortcutEntry
import com.github.terminallauncher.core.ShortcutSource
import com.github.terminallauncher.core.TerminalLine

/**
 * App shortcuts through LauncherApps (docs/adr/002-scorciatoie.md): dynamic, manifest and pinned ones of the
 * app's profile. A shortcut opens only with startShortcut and null bounds and options (I1, I4).
 */
class LauncherShortcutSource(
    private val launcherApps: LauncherApps,
    private val resolve: (AppEntry) -> Pair<ComponentName, UserHandle>?,
) : ShortcutSource {

    override fun isHome(): Boolean = launcherApps.hasShortcutHostPermission()

    override fun shortcutsOf(app: AppEntry): List<ShortcutEntry> {
        val (_, user) = resolve(app) ?: return emptyList()
        val query = LauncherApps.ShortcutQuery().setPackage(app.packageName).setQueryFlags(MATCH_ALL)
        return try {
            launcherApps.getShortcuts(query, user).orEmpty().map { it.toEntry(app) }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        }
    }

    override fun start(shortcut: ShortcutEntry): TerminalLine {
        val (_, user) = resolve(shortcut.app) ?: return error(Messages.launchFailed(shortcut.label))
        return try {
            launcherApps.startShortcut(shortcut.app.packageName, shortcut.id, null, null, user)
            TerminalLine(Messages.launched(shortcut.label))
        } catch (_: ActivityNotFoundException) {
            error(Messages.launchFailed(shortcut.label))
        } catch (_: IllegalStateException) {
            error(Messages.launchDenied(shortcut.label))
        } catch (_: SecurityException) {
            error(Messages.launchDenied(shortcut.label))
        }
    }

    private fun ShortcutInfo.toEntry(app: AppEntry) = ShortcutEntry(
        app = app,
        id = id,
        label = (shortLabel ?: longLabel ?: id).toString(),
        enabled = isEnabled,
        disabledReason = disabledMessage?.toString(),
    )

    private fun error(text: String) = TerminalLine(text, LineKind.ERROR)

    private companion object {
        const val MATCH_ALL = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
    }
}
