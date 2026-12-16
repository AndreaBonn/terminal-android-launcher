package com.github.terminallauncher.platform

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context

/**
 * Thin wrapper over AppWidgetHost and AppWidgetManager (docs/adr/003-widget.md). The host listens for
 * widget updates only between [startListening] and [stopListening], called from onStart and onStop.
 */
class SystemWidgetHost(context: Context) {
    private val host = AppWidgetHost(context.applicationContext, HOST_ID)
    private val manager = AppWidgetManager.getInstance(context.applicationContext)

    fun startListening() = host.startListening()

    fun stopListening() = host.stopListening()

    fun providers(): List<AppWidgetProviderInfo> = manager.installedProviders

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(appWidgetId: Int) = host.deleteAppWidgetId(appWidgetId)

    /** True when bound at once; false when the user must allow it through ACTION_APPWIDGET_BIND. */
    fun bindIfAllowed(appWidgetId: Int, provider: ComponentName): Boolean =
        manager.bindAppWidgetIdIfAllowed(appWidgetId, provider)

    fun info(appWidgetId: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(appWidgetId)

    /** Opens the provider's configuration screen; false if it cannot be opened. */
    fun startConfigure(activity: Activity, appWidgetId: Int, requestCode: Int): Boolean = try {
        host.startAppWidgetConfigureActivityForResult(activity, appWidgetId, 0, requestCode, null)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    /** The live view of a bound widget, or null if the id is no longer bound to a provider. */
    fun createView(context: Context, appWidgetId: Int): AppWidgetHostView? {
        val info = info(appWidgetId) ?: return null
        return host.createView(context, appWidgetId, info)
    }

    private companion object {
        // Any constant unique within this app: it names our host to AppWidgetService
        const val HOST_ID = 0x7E57
    }
}
