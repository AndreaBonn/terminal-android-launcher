package com.github.terminallauncher.platform

import android.content.Context
import com.github.terminallauncher.core.Dismissal
import com.github.terminallauncher.core.NotificationAccess
import com.github.terminallauncher.core.NotificationDismissing
import com.github.terminallauncher.core.NotificationOpening
import com.github.terminallauncher.core.NotificationRow
import com.github.terminallauncher.core.NotificationRows
import com.github.terminallauncher.core.OpenOutcome

/** What `notifiche` reads and does: the listener's facts as rows, the tap through [opener], the system page through [settings]. */
class AndroidNotificationAccess(
    private val context: Context,
    private val opener: NotificationOpening,
    private val dismisser: NotificationDismissing,
    private val settings: SystemIntents,
) : NotificationAccess {
    override fun isGranted(): Boolean = NotificationRowsListener.isAccessGranted(context)

    override fun rows(): List<NotificationRow> = NotificationRows.build(NotificationRowsListener.facts.value, COLUMNS)

    override fun allRows(): List<NotificationRow> =
        NotificationRows.build(NotificationRowsListener.facts.value, COLUMNS, maxRows = Int.MAX_VALUE)

    override fun open(key: String): OpenOutcome = opener.open(key)

    override fun dismiss(keys: List<String>): Dismissal = dismisser.dismiss(keys)

    override fun openAccessSettings(): Boolean = settings.openNotificationAccess()

    private companion object {
        /** Where a name is cut in the printed list: the terminal wraps longer lines, which would blur the numbers. */
        const val COLUMNS = 36
    }
}
