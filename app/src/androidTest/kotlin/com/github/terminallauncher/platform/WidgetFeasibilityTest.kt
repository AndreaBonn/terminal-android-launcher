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

/** A system clock widget hosted inside Compose through AndroidView, on the AVD. */
class WidgetFeasibilityTest {
    @get:Rule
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
        assertTrue("widget never drew", waitFor(TIMEOUT_MS) { (view?.childCount ?: 0) > 0 })
    }

    private companion object {
        val CLOCK = ComponentName("com.google.android.deskclock", "com.android.alarmclock.DigitalAppWidgetProvider")
        const val WIDGET_HEIGHT = 120
        const val TIMEOUT_MS = 10_000L
    }
}
