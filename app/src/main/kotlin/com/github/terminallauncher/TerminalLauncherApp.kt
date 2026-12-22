package com.github.terminallauncher

import android.app.Application
import com.github.terminallauncher.platform.AndroidVoiceProbe
import com.github.terminallauncher.platform.AppCatalog
import com.github.terminallauncher.platform.AppIconLoader
import com.github.terminallauncher.platform.CalendarSource
import com.github.terminallauncher.platform.ContactSource
import com.github.terminallauncher.platform.NotificationOpener
import com.github.terminallauncher.platform.NotificationRowsListener
import com.github.terminallauncher.platform.ProfileManager
import com.github.terminallauncher.platform.SystemWidgetHost

/**
 * Owns the objects the ViewModel keeps across configuration changes. Held by a single MainActivity they went
 * stale: after a rotation the ViewModel still read the first Activity's catalog, stopped in its onStop.
 */
class TerminalLauncherApp : Application() {
    val profiles: ProfileManager by lazy { ProfileManager(this) }
    val catalog: AppCatalog by lazy { AppCatalog(this, profiles) }
    val icons: AppIconLoader by lazy { AppIconLoader(this) }
    val widgetHost: SystemWidgetHost by lazy { SystemWidgetHost(this) }
    val voice: AndroidVoiceProbe by lazy { AndroidVoiceProbe(this) }
    val contacts: ContactSource by lazy { ContactSource(this) }
    val calendar: CalendarSource by lazy { CalendarSource(this) }
    val notificationOpener: NotificationOpener by lazy { NotificationOpener(this) }

    override fun onCreate() {
        super.onCreate()
        // Warm the cache off the main thread, so the first `chiama <nome>` finds the names already loaded
        contacts.refresh()
        NotificationRowsListener.rebindIfNeeded(this)
    }
}
