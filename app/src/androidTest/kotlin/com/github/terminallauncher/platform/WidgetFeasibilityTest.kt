package com.github.terminallauncher.platform

import android.appwidget.AppWidgetHostView
import android.content.ComponentName
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import java.util.concurrent.TimeUnit

/** A system clock widget hosted inside Compose through AndroidView, on the AVD. */
class WidgetFeasibilityTest {
    // Outermost rule: also bounds the activity launch of the compose rule, which has no timeout of its own and
    // once waited for good because a late Home key hid the activity (B3). A hang now fails with its stack trace
    @get:Rule(order = 0)
    val timeout: Timeout = Timeout(TEST_TIMEOUT_S, TimeUnit.SECONDS)

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val host = SystemWidgetHost(context)
    private var appWidgetId = -1

    @After
    fun cleanUp() {
        host.stopListening()
        if (appWidgetId >= 0) host.deleteId(appWidgetId)
    }

    @Test
    fun clockWidget_isBoundAndShowsContent() {
        // The AVD has no user to tap "allow": grant binding to this package the way the dialog would
        shell("appwidget grantbind --package ${context.packageName} --user 0")
        host.startListening()
        appWidgetId = host.allocateId()
        assertTrue(host.bindIfAllowed(appWidgetId, CLOCK))
        var view: AppWidgetHostView? = null
        compose.runOnUiThread { view = host.createView(context, appWidgetId) }
        assertNotNull(view)
        compose.setContent {
            AndroidView(factory = { view!! }, modifier = Modifier.fillMaxWidth().height(WIDGET_HEIGHT.dp))
        }
        // A child alone is not enough: without its size the clock widget inflates an empty layout
        assertTrue("widget shows no text", waitFor(TIMEOUT_MS) { view?.let(::hasText) == true })
    }

    private fun hasText(view: android.view.View): Boolean = when (view) {
        is android.widget.TextView -> view.text.isNotBlank()
        is android.view.ViewGroup -> (0 until view.childCount).any { hasText(view.getChildAt(it)) }
        else -> false
    }

    @Test
    fun hostedWidget_tellsTheSystemItsSize() {
        shell("appwidget grantbind --package ${context.packageName} --user 0")
        host.startListening()
        appWidgetId = host.allocateId()
        assertTrue(host.bindIfAllowed(appWidgetId, CLOCK))
        compose.setContent {
            AndroidView(
                factory = { host.createView(it, appWidgetId)!! },
                modifier = Modifier.fillMaxWidth().height(WIDGET_HEIGHT.dp),
            )
        }
        val manager = android.appwidget.AppWidgetManager.getInstance(context)
        fun options() = manager.getAppWidgetOptions(appWidgetId)
        fun minHeight() = options().getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val reported = waitFor(TIMEOUT_MS) { minHeight() > 0 }
        assertTrue("size never reported: ${options()}", reported)
        // The system subtracts the widget's own padding, so the reported height is positive but below 120
        assertTrue("height ${minHeight()} not in 0..$WIDGET_HEIGHT", minHeight() in 1 until WIDGET_HEIGHT)
        val width = options().getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        assertTrue("implausible width $width", width in MIN_PLAUSIBLE_WIDTH..MAX_PLAUSIBLE_WIDTH)
    }

    private companion object {
        val CLOCK = ComponentName("com.google.android.deskclock", "com.android.alarmclock.DigitalAppWidgetProvider")
        const val WIDGET_HEIGHT = 120
        const val MIN_PLAUSIBLE_WIDTH = 100
        const val MAX_PLAUSIBLE_WIDTH = 2_000
        const val TIMEOUT_MS = 10_000L
        const val TEST_TIMEOUT_S = 90L
    }
}
