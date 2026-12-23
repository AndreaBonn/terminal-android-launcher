package com.github.terminallauncher.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.CellSpan
import com.github.terminallauncher.core.WidgetSlot
import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.SystemWidgetHost
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** R18: a real widget in a 2x2 cell of the pane is told a size close to 2x2 cells, not to the old full-width row. */
class WidgetPaneSizeTest {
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
    fun squareWidget_isToldAWidthOfTwoCells() {
        shell("appwidget grantbind --package ${context.packageName} --user 0")
        host.startListening()
        appWidgetId = host.allocateId()
        assertTrue(host.bindIfAllowed(appWidgetId, CLOCK))
        val slot = WidgetSlot(appWidgetId, CLOCK.flattenToString(), heightDp = 110, span = CellSpan(2, 2))
        compose.setContent {
            CompositionLocalProvider(LocalWidgetViews provides host::createView) {
                WidgetPane(listOf(slot), 0, WidgetPaneActions(onAdd = {}, onFill = { _, _ -> }))
            }
        }
        val manager = AppWidgetManager.getInstance(context)
        fun reported() = manager.getAppWidgetOptions(appWidgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (reported() == 0 && System.currentTimeMillis() < deadline) Thread.sleep(POLL_MS)
        val cellsDp = compose.onNodeWithTag(widgetTag(appWidgetId)).fetchSemanticsNode().size.width / context.resources.displayMetrics.density
        val screenDp = context.resources.displayMetrics.let { it.widthPixels / it.density }
        // Measured on the AVD (411 dp wide): 2 cells = 201.7 dp, reported 185. The system takes its default widget
        // padding (8 dp a side) off what the host view tells it, so the report is the cells minus that padding.
        assertTrue("2x2 is not half the screen: $cellsDp of $screenDp dp", cellsDp in screenDp / 2 - SLACK_DP..screenDp / 2)
        assertTrue("min width ${reported()} dp for $cellsDp dp of cells", reported() in (cellsDp - PADDING_DP).toInt()..cellsDp.toInt())
    }

    private companion object {
        val CLOCK = ComponentName("com.google.android.deskclock", "com.android.alarmclock.DigitalAppWidgetProvider")
        const val SLACK_DP = 8f
        const val PADDING_DP = 24f
        const val TIMEOUT_MS = 10_000L
        const val POLL_MS = 100L
    }
}
