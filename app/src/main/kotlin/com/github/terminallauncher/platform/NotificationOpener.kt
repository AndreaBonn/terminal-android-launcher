package com.github.terminallauncher.platform

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.os.Bundle
import com.github.terminallauncher.core.Dismissal
import com.github.terminallauncher.core.NotificationDismissing
import com.github.terminallauncher.core.NotificationOpening
import com.github.terminallauncher.core.OpenOutcome

/** One active notification as the opener needs it: the tap target and whether the system removes it on tap. */
class ActiveNotification(val contentIntent: PendingIntent?, val autoCancel: Boolean)

/**
 * The only file that sends a notification's `contentIntent` or removes a notification (invariant I6): the tap of a
 * band row does what the tap in the shade does, and nothing else. Never an action, a reply or the delete intent.
 * [find], [remove] and [bound] default to the listener; tests pass their own.
 */
class NotificationOpener(
    private val context: Context,
    private val find: (String) -> ActiveNotification? = ::fromListener,
    private val remove: (String) -> Unit = ::removeViaListener,
    private val bound: () -> Boolean = { NotificationRowsListener.instance != null },
) : NotificationOpening, NotificationDismissing {
    override fun open(key: String): OpenOutcome {
        // Without a bound listener nothing can be found: that is a missing access, not a vanished notification
        if (!bound()) return OpenOutcome.NO_ACCESS
        val notification = find(key) ?: return OpenOutcome.GONE
        val target = notification.contentIntent ?: return OpenOutcome.GONE
        try {
            target.send(context, 0, null, null, null, null, startOptions())
        } catch (_: PendingIntent.CanceledException) {
            return OpenOutcome.GONE
        }
        if (notification.autoCancel) remove(key)
        return OpenOutcome.OPENED
    }

    /** Cancels what is still there, as the swipe in the shade does (Q16), and counts it: a gone key is not counted. */
    override fun dismiss(keys: List<String>): Dismissal {
        if (!bound()) return Dismissal.NoAccess
        val present = keys.filter { find(it) != null }
        present.forEach(remove)
        return Dismissal.Removed(present.size)
    }

    /**
     * Sent from the launcher in front, the intent starts only with the background-start mode allowed (measured in
     * docs/adr/008-notifiche.md): ALLOW_IF_VISIBLE where it exists, ALLOWED on API 34-35, nothing before 34.
     */
    private fun startOptions(): Bundle? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA -> ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE).toBundle()
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        else -> null
    }

    private companion object {
        fun fromListener(key: String): ActiveNotification? =
            NotificationRowsListener.instance?.getActiveNotifications(arrayOf(key))?.firstOrNull()?.notification?.let {
                ActiveNotification(it.contentIntent, it.flags and Notification.FLAG_AUTO_CANCEL != 0)
            }

        fun removeViaListener(key: String) {
            NotificationRowsListener.instance?.cancelNotification(key)
        }
    }
}
