package com.github.terminallauncher.platform

import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import com.github.terminallauncher.core.WidgetCells
import com.github.terminallauncher.core.WidgetHost
import com.github.terminallauncher.core.WidgetProvider
import com.github.terminallauncher.core.WidgetSlot

/** The core WidgetHost over SystemWidgetHost: providers as labels and flattened components. */
class AndroidWidgetHost(private val context: Context, val system: SystemWidgetHost) : WidgetHost {

    override fun providers(): List<WidgetProvider> {
        val density = context.resources.displayMetrics.density
        return system.providers().map { info ->
            WidgetProvider(
                label = info.loadLabel(context.packageManager),
                component = info.provider.flattenToString(),
                heightDp = (info.minHeight / density).toInt().coerceAtLeast(MIN_HEIGHT_DP),
                appLabel = appLabel(info),
                cells = cells(info, density),
            )
        }
    }

    /** Label of the app that provides the widget; installedProviders lists only the main profile's widgets. */
    private fun appLabel(info: AppWidgetProviderInfo): String {
        val pkg = info.provider.packageName
        val label = runCatching {
            context.packageManager.getApplicationInfo(pkg, 0).loadLabel(context.packageManager).toString()
        }.getOrDefault("")
        return label.ifBlank { pkg }
    }

    /** API 31+: targetCellWidth/Height when the provider declares them (0 otherwise); else [WidgetCells.fromDp]. */
    private fun cells(info: AppWidgetProviderInfo, density: Float): String {
        val declared = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            info.targetCellWidth > 0 && info.targetCellHeight > 0
        if (declared) return WidgetCells.label(info.targetCellWidth, info.targetCellHeight)
        return WidgetCells.label(WidgetCells.fromDp(info.minWidth / density), WidgetCells.fromDp(info.minHeight / density))
    }

    override fun allocate(): Int = system.allocateId()

    override fun bindIfAllowed(id: Int, provider: String): Boolean {
        val component = ComponentName.unflattenFromString(provider) ?: return false
        return system.bindIfAllowed(id, component)
    }

    override fun needsConfigure(id: Int): Boolean = system.info(id)?.configure != null

    override fun delete(id: Int) = system.deleteId(id)

    /**
     * The id has no provider and the provider is no longer among the installed ones. The installed list is
     * always visible to a widget host, unlike getPackageInfo, which package visibility can hide.
     */
    override fun isGone(slot: WidgetSlot): Boolean =
        system.info(slot.appWidgetId) == null && system.providers().none { it.provider.flattenToString() == slot.provider }

    override fun hostedIds(): Set<Int> = system.hostedIds()

    private companion object {
        const val MIN_HEIGHT_DP = 48
    }
}
