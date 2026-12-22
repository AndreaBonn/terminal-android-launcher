package com.github.terminallauncher.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.WidgetSlot
import com.github.terminallauncher.platform.LongPressWidgetHostView

const val WIDGET_PANE_TAG = "terminal-widgets"

fun widgetTag(appWidgetId: Int) = "terminal-widget-$appWidgetId"

/** Touch target of a row on this page (decision D10). */
private val ROW_MIN_HEIGHT = 44.dp

/** Creates the live view of a bound widget id; provided by MainActivity from its AppWidgetHost. */
val LocalWidgetViews = staticCompositionLocalOf<(Context, Int) -> View?> { { _, _ -> null } }

/** What the page asks of the terminal: `[+ aggiungi]` runs `widget aggiungi`, `[rimuovi]` fills `widget rimuovi <n> `. */
data class WidgetPaneActions(val onAdd: () -> Unit, val onRemove: (number: Int) -> Unit)

/**
 * The widget page: the whole page height, scrolling when the widgets are taller. A `[+ aggiungi]` row heads it, also
 * with widgets in place; a long press on a widget offers `[rimuovi]` under it. Empty, it says how to add one instead
 * of showing a blank (ui-ux.md, Empty state).
 */
@Composable
fun WidgetPane(slots: List<WidgetSlot>, actions: WidgetPaneActions) {
    val createView = LocalWidgetViews.current
    // The widget whose [rimuovi] is offered; an id no longer in the panel offers nothing
    var offered by remember { mutableStateOf<Int?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp).testTag(WIDGET_PANE_TAG),
    ) {
        ActionRow(Messages.ADD_ROW, actions.onAdd)
        if (slots.isEmpty()) Text(Messages.WIDGETS_EMPTY, style = lineStyle(LineKind.OUTPUT))
        slots.forEachIndexed { index, slot ->
            // Keyed by id: removing a widget must not hand its view to the one that moves into its place
            key(slot.appWidgetId) {
                AndroidView(
                    factory = { context -> createView(context, slot.appWidgetId) ?: View(context) },
                    modifier = Modifier.fillMaxWidth().height(slot.heightDp.dp).testTag(widgetTag(slot.appWidgetId))
                        // TalkBack cannot long-press a hosted widget: the same removal as an accessibility action
                        .semantics { customActions = listOf(CustomAccessibilityAction(REMOVE_ACTION) { actions.onRemove(index + 1); true }) },
                    update = { view -> (view as? LongPressWidgetHostView)?.onLongPress = { offered = slot.appWidgetId } },
                )
                if (offered == slot.appWidgetId) ActionRow(Messages.REMOVE_ROW) { offered = null; actions.onRemove(index + 1) }
            }
        }
    }
}

private const val REMOVE_ACTION = "rimuovi widget"

@Composable
private fun ActionRow(label: String, onTap: () -> Unit) {
    Text(
        label,
        Modifier.fillMaxWidth().heightIn(min = ROW_MIN_HEIGHT).clickable(role = Role.Button, onClick = onTap)
            .padding(vertical = 4.dp),
        style = lineStyle(LineKind.OUTPUT),
    )
}
