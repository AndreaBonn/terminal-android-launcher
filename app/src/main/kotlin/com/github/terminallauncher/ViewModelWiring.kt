package com.github.terminallauncher

import android.Manifest
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.github.terminallauncher.core.Dispatcher
import com.github.terminallauncher.core.Services
import com.github.terminallauncher.core.UsageBook
import com.github.terminallauncher.core.VoiceHints
import com.github.terminallauncher.core.WidgetController
import com.github.terminallauncher.platform.AliasRepository
import com.github.terminallauncher.platform.AndroidNotificationAccess
import com.github.terminallauncher.platform.AndroidSystemInfoSource
import com.github.terminallauncher.platform.AndroidVoiceRecognizer
import com.github.terminallauncher.platform.AndroidWidgetHost
import com.github.terminallauncher.platform.AppLauncher
import com.github.terminallauncher.platform.FileStore
import com.github.terminallauncher.platform.HistoryRepository
import com.github.terminallauncher.platform.LauncherShortcutSource
import com.github.terminallauncher.platform.LockWallpaper
import com.github.terminallauncher.platform.SettingsRepository
import com.github.terminallauncher.platform.deviceName
import com.github.terminallauncher.platform.SystemIntents
import com.github.terminallauncher.platform.SystemLauncherGateway
import com.github.terminallauncher.platform.UsageRepository
import com.github.terminallauncher.platform.WidgetRepository
import com.github.terminallauncher.ui.TerminalExtras
import com.github.terminallauncher.ui.TerminalViewModel
import com.github.terminallauncher.ui.VoiceDeps

/** Builds the ViewModel's collaborators from app-scoped objects only, so no Activity is captured. */
fun viewModelFactory(app: TerminalLauncherApp, systemIntents: SystemIntents): TerminalViewModel.Factory {
    val catalog = app.catalog
    val launcherApps = app.getSystemService(LauncherApps::class.java)
    val store = FileStore(app.filesDir)
    val settings = SettingsRepository(store)
    val aliases = AliasRepository(store)
    // One book for both: the dispatcher counts the lines and lists them in `fav`, the screen clears it
    val usage = UsageBook(UsageRepository(store))
    val widgets = WidgetController(AndroidWidgetHost(app, app.widgetHost), WidgetRepository(store))
    val services = Services(
        opener = AppLauncher(SystemLauncherGateway(launcherApps), catalog::resolve),
        profiles = app.profiles,
        system = systemIntents,
        settings = settings,
        aliases = aliases,
        shortcuts = LauncherShortcutSource(launcherApps, catalog::resolve),
        widgets = widgets,
        vpn = systemIntents,
        voice = app.voice,
        systemInfo = AndroidSystemInfoSource(app),
        contacts = app.contacts,
        contactActions = systemIntents,
        notifications = AndroidNotificationAccess(app, app.notificationOpener, app.notificationOpener, systemIntents),
        usage = usage,
        calendar = app.calendar,
        lockWallpaper = LockWallpaper(app, settings, store, deviceName = { deviceName(app) }),
    )
    val extras = TerminalExtras(
        aliasNames = { aliases.book.entries.keys.toList() },
        contacts = app.contacts::contacts,
        widgetSlots = { widgets.board.slots },
        widgetProviders = { widgets.catalog().entries.map { it.provider } },
        pruneWidgets = widgets::prune,
        history = HistoryRepository(store),
        usage = usage,
        settingsControl = settings,
        deviceName = { deviceName(app) },
        voice = VoiceDeps(
            recognizer = AndroidVoiceRecognizer(app) { VoiceHints.of(catalog.apps.value, aliases.book.entries.keys.toList()) },
            probe = app.voice,
            permitted = { ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED },
        ),
    )
    val dispatcher = Dispatcher(apps = { catalog.apps.value }, services = services)
    return TerminalViewModel.Factory(dispatcher, { catalog.apps.value }, settings.flow, extras)
}
