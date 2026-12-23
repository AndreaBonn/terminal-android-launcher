package com.github.terminallauncher.platform

import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import com.github.terminallauncher.core.CellSpan
import com.github.terminallauncher.core.GridSpec
import com.github.terminallauncher.core.ResizeMode
import com.github.terminallauncher.core.SizeLimits
import com.github.terminallauncher.core.WidgetCells
import com.github.terminallauncher.core.WidgetHost
import com.github.terminallauncher.core.WidgetProvider
import com.github.terminallauncher.core.WidgetSlot

/** The core WidgetHost over SystemWidgetHost: providers as labels and flattened components. */
class AndroidWidgetHost(private val context: Context, val system: SystemWidgetHost) : WidgetHost {

    override fun providers(): List<WidgetProvider> {
        val density = context.resources.displayMetrics.density
        return system.providers().map { info ->
            val span = defaultSpan(info, density)
            WidgetProvider(
                label = info.loadLabel(context.packageManager),
                component = info.provider.flattenToString(),
                heightDp = (info.minHeight / density).toInt().coerceAtLeast(MIN_HEIGHT_DP),
                appLabel = appLabel(info),
                cells = WidgetCells.label(span.w, span.h),
                limits = limits(info, density),
                defaultSpan = span,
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

    /**
     * API 31+: targetCellWidth/Height when the provider declares them (0 otherwise); else [WidgetCells.fromDp].
     * Never larger than the grid, so a provider asking for 6 columns still fits a page.
     */
    private fun defaultSpan(info: AppWidgetProviderInfo, density: Float): CellSpan {
        val grid = GridSpec()
        val declared = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            info.targetCellWidth > 0 && info.targetCellHeight > 0
        val span = if (declared) {
            CellSpan(info.targetCellWidth, info.targetCellHeight)
        } else {
            CellSpan(WidgetCells.fromDp(info.minWidth / density), WidgetCells.fromDp(info.minHeight / density))
        }
        return CellSpan(span.w.coerceIn(1, grid.columns), span.h.coerceIn(1, grid.rows))
    }

    /** minResize* (API 14) and maxResize* (API 31, 0 before it and when undeclared) with the resize axes. */
    private fun limits(info: AppWidgetProviderInfo, density: Float): SizeLimits {
        val hasMax = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        return SizeLimits(
            default = defaultSpan(info, density),
            minWidthPx = info.minResizeWidth,
            minHeightPx = info.minResizeHeight,
            maxWidthPx = if (hasMax) info.maxResizeWidth else 0,
            maxHeightPx = if (hasMax) info.maxResizeHeight else 0,
            resizeMode = resizeMode(info.resizeMode),
            density = density,
        )
    }

    private fun resizeMode(bits: Int): ResizeMode = ResizeMode.entries.first {
        it.horizontal == (bits and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0) &&
            it.vertical == (bits and AppWidgetProviderInfo.RESIZE_VERTICAL != 0)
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
