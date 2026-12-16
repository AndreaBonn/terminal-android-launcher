package com.github.terminallauncher.platform

import android.content.ComponentName
import android.content.Context
import com.github.terminallauncher.core.WidgetHost
import com.github.terminallauncher.core.WidgetProvider

/** The core WidgetHost over SystemWidgetHost: providers as labels and flattened components. */
class AndroidWidgetHost(private val context: Context, val system: SystemWidgetHost) : WidgetHost {

    override fun providers(): List<WidgetProvider> {
        val density = context.resources.displayMetrics.density
        return system.providers().map { info ->
            WidgetProvider(
                label = info.loadLabel(context.packageManager),
                component = info.provider.flattenToString(),
                heightDp = (info.minHeight / density).toInt().coerceAtLeast(MIN_HEIGHT_DP),
            )
        }
    }

    override fun allocate(): Int = system.allocateId()

    override fun bindIfAllowed(id: Int, provider: String): Boolean {
        val component = ComponentName.unflattenFromString(provider) ?: return false
        return system.bindIfAllowed(id, component)
    }

    override fun needsConfigure(id: Int): Boolean = system.info(id)?.configure != null

    override fun delete(id: Int) = system.deleteId(id)

    override fun isBound(id: Int): Boolean = system.info(id) != null

    private companion object {
        const val MIN_HEIGHT_DP = 48
    }
}
