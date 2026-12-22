package com.github.terminallauncher.platform

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.github.terminallauncher.core.NotificationFact
import com.github.terminallauncher.core.NotificationRows
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Keeps [facts] equal to the active notifications while the user has granted the access (A19). It copies only
 * the fields of [NotificationFact]: the text of the messages is never read (I7), and nothing is logged or stored.
 */
class NotificationRowsListener : NotificationListenerService() {
    override fun onListenerConnected() {
        instance = this
        publish()
    }

    override fun onListenerDisconnected() {
        release()
        // A disconnect with the access still granted (system kill, update) must not leave the band frozen empty
        rebindIfNeeded(this)
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    /** Forgets this instance; a newer one that already connected keeps the state it published. */
    private fun release() {
        if (instance !== this) return
        instance = null
        state.value = emptyList()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = publish()

    override fun onNotificationRemoved(sbn: StatusBarNotification) = publish()

    override fun onNotificationRankingUpdate(rankingMap: RankingMap) = publish()

    private fun publish() {
        // Read at every update, so a change of the default SMS app counts at once
        val smsPackage = defaultSmsPackage(this)
        val facts = try {
            val ranking = currentRanking
            activeNotifications.orEmpty().map { toFact(it, ranking, smsPackage) }
        } catch (_: SecurityException) {
            // A callback queued before requestUnbind arrives after the system dropped this instance: the next one publishes
            return
        }
        state.value = facts
    }

    private fun toFact(sbn: StatusBarNotification, ranking: RankingMap, smsPackage: String?): NotificationFact {
        val rank = Ranking().takeIf { ranking.getRanking(sbn.key, it) }
        val extras = sbn.notification.extras
        // Both Ranking calls exist from API 31 (S): on 30 they throw NoSuchMethodError
        val hasConversations = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val shortcutLabel = if (hasConversations) rank?.conversationShortcutInfo?.shortLabel else null
        return NotificationFact(
            key = sbn.key,
            packageName = sbn.packageName,
            appLabel = appLabel(sbn.packageName),
            title = (extras.getCharSequence(Notification.EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: shortcutLabel)?.toString().orEmpty(),
            conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString(),
            messageCount = messageCount(extras),
            number = sbn.notification.number,
            isGroupSummary = sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            isOngoing = sbn.isOngoing,
            category = sbn.notification.category,
            isConversation = hasConversations && rank?.isConversation == true,
            postTime = sbn.postTime,
            profile = sbn.user.hashCode(), // UserHandle.hashCode() is the user id
            isAllowlisted = NotificationRows.isAllowlisted(sbn.packageName, smsPackage),
        )
    }

    /** Counts the entries of EXTRA_MESSAGES without opening any of them: their text stays unread. */
    @Suppress("DEPRECATION")
    private fun messageCount(extras: android.os.Bundle): Int = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.size ?: 0

    private val labels = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun appLabel(packageName: String): String = labels.getOrPut(packageName) {
        try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            packageName
        }
    }

    companion object {
        private val state = MutableStateFlow<List<NotificationFact>>(emptyList())

        /** What the band shows, empty while the access is off. */
        val facts: StateFlow<List<NotificationFact>> get() = state

        /** The bound service, or null while the access is off or the system has not (re)bound it yet. */
        @Volatile
        var instance: NotificationRowsListener? = null
            private set

        /** The default SMS app; tests replace it to give a package from the shell the allowlisted role. */
        internal var defaultSmsPackage: (Context) -> String? = { Telephony.Sms.getDefaultSmsPackage(it) }

        private fun component(context: Context) = ComponentName(context, NotificationRowsListener::class.java)

        /** Whether the user enabled this app in the notification access settings. */
        fun isAccessGranted(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val manager = context.getSystemService(NotificationManager::class.java)
                return manager.isNotificationListenerAccessGranted(component(context))
            }
            val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == component(context) }
        }

        /** The system can leave a granted service unbound after an update or a crash: ask it to bind again. */
        fun rebindIfNeeded(context: Context) {
            if (instance == null && isAccessGranted(context)) requestRebind(component(context))
        }
    }
}
