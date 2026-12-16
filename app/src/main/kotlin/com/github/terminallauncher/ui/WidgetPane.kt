package com.github.terminallauncher.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.terminallauncher.core.WidgetSlot

const val WIDGET_PANE_TAG = "terminal-widgets"

/** Creates the live view of a bound widget id; provided by MainActivity from its AppWidgetHost. */
val LocalWidgetViews = staticCompositionLocalOf<(Context, Int) -> View?> { { _, _ -> null } }

/**
 * The widget panel above the prompt, at most [maxHeight] (half of the space left by the keyboard), scrolling
 * when the widgets are taller. Hidden until `widget` shows it.
 */
@Composable
fun WidgetPane(visible: Boolean, slots: List<WidgetSlot>, maxHeight: Dp) {
    if (!visible || slots.isEmpty()) return
    val createView = LocalWidgetViews.current
    Column(
        Modifier.fillMaxWidth().heightIn(max = maxHeight).border(1.dp, TerminalPalette.current.accent)
            .verticalScroll(rememberScrollState()).padding(4.dp).testTag(WIDGET_PANE_TAG),
    ) {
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
