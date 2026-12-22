package com.github.terminallauncher.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.WidgetSlot

const val WIDGET_PANE_TAG = "terminal-widgets"

/** Creates the live view of a bound widget id; provided by MainActivity from its AppWidgetHost. */
val LocalWidgetViews = staticCompositionLocalOf<(Context, Int) -> View?> { { _, _ -> null } }

/**
 * The widget page: the whole page height, scrolling when the widgets are taller. Empty, it says how to add one
 * instead of showing a blank (ui-ux.md, Empty state).
 */
@Composable
fun WidgetPane(slots: List<WidgetSlot>) {
    val createView = LocalWidgetViews.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp).testTag(WIDGET_PANE_TAG),
    ) {
        if (slots.isEmpty()) Text(Messages.WIDGETS_EMPTY, style = lineStyle(LineKind.OUTPUT))
        slots.forEach { slot ->
            // Keyed by id: removing a widget must not hand its view to the one that moves into its place
            key(slot.appWidgetId) {
                AndroidView(
                    factory = { context -> createView(context, slot.appWidgetId) ?: View(context) },
                    modifier = Modifier.fillMaxWidth().height(slot.heightDp.dp),
                )
            }
        }
    }
}
