package com.github.terminallauncher.platform

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.UserHandle
import android.provider.ContactsContract
import android.provider.Telephony
import android.provider.Settings
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.ClockRequest
import com.github.terminallauncher.core.ContactActions
import com.github.terminallauncher.core.DataRow
import com.github.terminallauncher.core.MailApp
import com.github.terminallauncher.core.MessagingApp
import java.util.logging.Level
import java.util.logging.Logger
import com.github.terminallauncher.core.LinkIntent
import com.github.terminallauncher.core.NavigationRequest
import com.github.terminallauncher.core.SettingsPage
import com.github.terminallauncher.core.SystemActions
import com.github.terminallauncher.core.UninstallResult
import com.github.terminallauncher.core.VpnControl
import com.github.terminallauncher.core.VpnIntent

/**
 * The only class that calls startActivity (invariant I4): system pages only, never an app's own activity,
 * which opens through AppLauncher. Every intent is a public system or app action carrying only the extras
 * that action requires (the widget bind dialog needs the id and the provider).
 */
class SystemIntents(
    private val context: Context,
    private val resolve: (AppEntry) -> Pair<ComponentName, UserHandle>?,
) : SystemActions, VpnControl, ContactActions {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    override fun appInfo(app: AppEntry): Boolean {
        val (component, user) = resolve(app) ?: return false
        return attempt { launcherApps.startAppDetailsActivity(component, user, null, null) }
    }

    override fun uninstall(app: AppEntry): UninstallResult {
        val (_, user) = resolve(app) ?: return UninstallResult.FAILED
        if (isSystemApp(app.packageName, user)) return UninstallResult.SYSTEM_APP
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts(PACKAGE_SCHEME, app.packageName, null))
            .putExtra(Intent.EXTRA_USER, user)
        return if (start(intent)) UninstallResult.CONFIRMING else UninstallResult.FAILED
    }

    override fun openSettings(page: SettingsPage): Boolean = start(Intent(settingsAction(page)))

    /** The page of this launcher's listener where the access is turned on; the list of all listeners where that page is missing. */
    fun openNotificationAccess(): Boolean {
        val component = ComponentName(context, NotificationRowsListener::class.java).flattenToString()
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
        return start(detail) || start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    override fun view(link: LinkIntent): Boolean {
        val intent = Intent(link.action, Uri.parse(link.uri))
        return start(intent)
    }

    override fun navigate(request: NavigationRequest): String? {
        val geo = Intent(Intent.ACTION_VIEW, Uri.parse(request.geoUri))
        val handler = geo.resolveActivity(context.packageManager) ?: return null
        val uri = request.uriFor(handler.packageName)
        return uri.takeIf { start(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
    }

    override fun clock(request: ClockRequest): Boolean = start(clockIntent(request))

    /** ACTION_DIAL: the dialler with the number typed in, never a call; an empty number opens it empty. */
    override fun dial(number: String): Boolean =
        start(if (number.isEmpty()) Intent(Intent.ACTION_DIAL) else Intent(Intent.ACTION_DIAL, Uri.fromParts(TEL_SCHEME, number, null)))

    /** ACTION_SENDTO smsto: the composer with the number as recipient and no text: nothing is sent from here. */
    override fun composeSms(number: String): Boolean =
        start(Intent(Intent.ACTION_SENDTO, Uri.fromParts(SMS_SCHEME, number, null)))

    override fun defaultSmsPackage(): String? = Telephony.Sms.getDefaultSmsPackage(context)

    /** Only the row's own app answers: it declares an ACTION_VIEW filter on its mimetype (docs/adr/006-contatti.md). */
    override fun openChat(app: MessagingApp, row: DataRow): Boolean {
        val data = ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, row.id)
        return start(Intent(Intent.ACTION_VIEW).setDataAndType(data, row.mimetype).setPackage(app.packageName))
    }

    /** ACTION_SENDTO mailto restricted to the mail app's package: its composer opens with the address, nothing is sent. */
    override fun composeEmail(app: MailApp, address: String): Boolean =
        start(Intent(Intent.ACTION_SENDTO, Uri.parse("$MAILTO_SCHEME:${Uri.encode(address, "@")}")).setPackage(app.packageName))

    /**
     * The VPN app's automation action, restricted to its package with setPackage (docs/adr/004-vpn.md): only an
     * activity of that package can answer. No broadcast, no extras.
     */
    override fun send(intent: VpnIntent): Boolean = start(Intent(intent.action).setPackage(intent.packageName))

    /** The system dialog that lets the user allow this launcher to show a widget (ACTION_APPWIDGET_BIND). */
    fun widgetBindIntent(appWidgetId: Int, provider: String): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, ComponentName.unflattenFromString(provider))

    private fun settingsAction(page: SettingsPage): String = when (page) {
        SettingsPage.MAIN -> Settings.ACTION_SETTINGS
        SettingsPage.WIFI -> Settings.ACTION_WIFI_SETTINGS
        SettingsPage.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
        SettingsPage.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
        SettingsPage.SOUND -> Settings.ACTION_SOUND_SETTINGS
        SettingsPage.BATTERY -> Intent.ACTION_POWER_USAGE_SUMMARY
        SettingsPage.APPS -> Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS
        SettingsPage.HOME -> Settings.ACTION_HOME_SETTINGS
    }

    private fun isSystemApp(packageName: String, user: UserHandle): Boolean = try {
        val info = launcherApps.getApplicationInfo(packageName, 0, user)
        info.flags and ApplicationInfo.FLAG_SYSTEM != 0 && info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun start(intent: Intent): Boolean =
        attempt { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    private fun attempt(action: () -> Unit): Boolean = try {
        action()
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (error: RuntimeException) {
        // SecurityException, an oversized URI (TransactionTooLargeException wrapped by the system) or any other
        // refusal of startActivity: a failed system page must never close the Home screen. Only the class is
        // logged, the message can carry the intent and so a mailto address
        LOG.log(Level.WARNING, "system page refused: ${error.javaClass.name}")
        false
    }

    private companion object {
        const val PACKAGE_SCHEME = "package"
        const val TEL_SCHEME = "tel"
        const val SMS_SCHEME = "smsto"
        const val MAILTO_SCHEME = "mailto"
        val LOG: Logger = Logger.getLogger("SystemIntents")
    }
}
