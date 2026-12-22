package com.github.terminallauncher.platform

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.SizeF

/**
 * Thin wrapper over AppWidgetHost and AppWidgetManager (docs/adr/003-widget.md). The host listens for
 * widget updates only between [startListening] and [stopListening], called from onStart and onStop.
 */
class SystemWidgetHost(context: Context) {
    private val host = object : AppWidgetHost(context.applicationContext, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
            LongPressWidgetHostView(context)
    }
    private val manager = AppWidgetManager.getInstance(context.applicationContext)

    // Shared by every Activity instance: keep listening while at least one is started
    private var listeners = 0

    fun startListening() {
        if (listeners++ == 0) host.startListening()
    }

    fun stopListening() {
        if (listeners == 0) return
        if (--listeners == 0) host.stopListening()
    }

    fun providers(): List<AppWidgetProviderInfo> = manager.installedProviders

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(appWidgetId: Int) = host.deleteAppWidgetId(appWidgetId)

    fun hostedIds(): Set<Int> = host.appWidgetIds.toSet()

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
    } catch (_: SecurityException) {
        false
    }

    /**
     * The live view of a bound widget, or null if the id is no longer bound to a provider. The view tells the
     * system its size at every layout: responsive widgets (the Android 12+ clock) pick their layout from it and
     * show nothing until they know it.
     */
    fun createView(context: Context, appWidgetId: Int): AppWidgetHostView? {
        val info = info(appWidgetId) ?: return null
        return host.createView(context, appWidgetId, info).apply {
            addOnLayoutChangeListener { view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                val changed = right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop
                // A collapsed or not yet measured view has no size to report; 0 would pick the wrong layout
                if (changed && right > left && bottom > top) {
                    reportSize(view as AppWidgetHostView, right - left, bottom - top)
                }
            }
        }
    }

    private fun reportSize(view: AppWidgetHostView, widthPx: Int, heightPx: Int) {
        val density = view.resources.displayMetrics.density
        val width = widthPx / density
        val height = heightPx / density
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            view.updateAppWidgetSize(Bundle(), listOf(SizeF(width, height)))
        } else {
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(Bundle(), width.toInt(), height.toInt(), width.toInt(), height.toInt())
        }
    }

    private companion object {
        // Any constant unique within this app: it names our host to AppWidgetService
        const val HOST_ID = 0x7E57
    }
}
