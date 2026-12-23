package com.github.terminallauncher.ui

import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.terminallauncher.core.CellSpan
import com.github.terminallauncher.core.CommandNames
import com.github.terminallauncher.core.GridSpec
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.Placement
import com.github.terminallauncher.core.WidgetSlot
import com.github.terminallauncher.platform.LongPressWidgetHostView

const val WIDGET_PANE_TAG = "terminal-widgets"

fun widgetTag(appWidgetId: Int) = "terminal-widget-$appWidgetId"

/** Touch target of a row on this page (decision D10). */
private val ROW_MIN_HEIGHT = 44.dp

private val PANE_PADDING = 4.dp

/** Creates the live view of a bound widget id; provided by MainActivity from its AppWidgetHost. */
val LocalWidgetViews = staticCompositionLocalOf<(Context, Int) -> View?> { { _, _ -> null } }

/** What a widget offers on a long press and to TalkBack: each fills the prompt with `widget <subcommand> <n> `, never runs it. */
enum class WidgetFill(val subcommand: String, val row: String, val talkBackLabel: String) {
    RESIZE(CommandNames.WIDGET_RESIZE, Messages.RESIZE_ROW, "dimensione widget"),
    MOVE(CommandNames.WIDGET_MOVE, Messages.MOVE_ROW, "sposta widget"),
    REMOVE(CommandNames.WIDGET_REMOVE, Messages.REMOVE_ROW, "rimuovi widget"),
}

/** What the page asks of the terminal: `[+ aggiungi]` runs `widget aggiungi`, a [WidgetFill] fills the prompt with the global number. */
data class WidgetPaneActions(val onAdd: () -> Unit, val onFill: (fill: WidgetFill, number: Int) -> Unit)

/** What every widget of the pane shares: the size of one grid cell, the view factory and the remove offer. */
private data class PaneEnv(
    val cell: DpSize,
    val createView: (Context, Int) -> View?,
    val offered: MutableState<Int?>,
    val onFill: (fill: WidgetFill, number: Int) -> Unit,
)

/** A widget with its 1-based number in the whole panel, the one `widget rimuovi` takes. */
private data class Numbered(val number: Int, val slot: WidgetSlot)

/**
 * One widget page of the pager, [pageIndex] counting from 0 over the pages the slots occupy: a 4x5 grid (decision D13)
 * whose cell fills the screen width and the height under the `[+ aggiungi]` row. Widget numbers stay the global ones
 * `widget` prints, whichever page this is. A long press on a widget overlays `[rimuovi]` on its
 * bottom edge. Empty, the pane says how to add one instead of showing a blank (ui-ux.md, Empty state).
 */
@Composable
fun WidgetPane(slots: List<WidgetSlot>, pageIndex: Int, actions: WidgetPaneActions) {
    // The widget whose [rimuovi] is offered; an id no longer in the panel offers nothing
    val offered = remember { mutableStateOf<Int?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val grid = GridSpec()
        val cell = DpSize((maxWidth - PANE_PADDING * 2) / grid.columns, (maxHeight - PANE_PADDING * 2 - ROW_MIN_HEIGHT) / grid.rows)
        val env = PaneEnv(cell, LocalWidgetViews.current, offered, actions.onFill)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PANE_PADDING).testTag(WIDGET_PANE_TAG)) {
            ActionRow(Messages.ADD_ROW, actions.onAdd)
            if (slots.isEmpty()) Text(Messages.WIDGETS_EMPTY, style = lineStyle(LineKind.OUTPUT))
            pagesOf(slots).getOrNull(pageIndex)?.let { WidgetPage(it, env) }
        }
    }
}

/** Slots grouped by page in page order, each with its global number (its place in [slots], as `widget` prints it). */
private fun pagesOf(slots: List<WidgetSlot>): List<List<Numbered>> =
    slots.mapIndexed { index, slot -> Numbered(index + 1, slot) }.groupBy { it.slot.page }.toSortedMap().values.toList()

/**
 * Where each span goes. A page that does not pack (a damaged file) stacks its widgets in one column rather than
 * dropping any, and grows to hold them.
 */
private fun placementsOf(spans: List<CellSpan>): List<Placement> =
    GridSpec().layout(spans) ?: spans.runningFold(0) { row, span -> row + span.h }.zip(spans) { row, span -> Placement(0, row, span) }

@Composable
private fun WidgetPage(entries: List<Numbered>, env: PaneEnv) {
    val placements = placementsOf(entries.map { it.slot.span })
    val rows = maxOf(GridSpec().rows, placements.maxOf { it.row + it.span.h })
    Box(Modifier.fillMaxWidth().height(env.cell.height * rows)) {
        entries.zip(placements).forEach { (entry, at) ->
            // Keyed by id: removing a widget must not hand its view to the one that moves into its place
            key(entry.slot.appWidgetId) { HostedWidget(entry, at, env) }
        }
    }
}

@Composable
private fun HostedWidget(entry: Numbered, at: Placement, env: PaneEnv) {
    val id = entry.slot.appWidgetId
    val cell = env.cell
    Box(Modifier.offset(cell.width * at.col, cell.height * at.row).size(cell.width * at.span.w, cell.height * at.span.h)) {
        AndroidView(
            factory = { context -> env.createView(context, id) ?: View(context) },
            modifier = Modifier.fillMaxSize().testTag(widgetTag(id))
                // TalkBack cannot long-press a hosted widget: the same actions as accessibility actions
                .semantics {
                    customActions = WidgetFill.entries.map { fill ->
                        CustomAccessibilityAction(fill.talkBackLabel) { env.onFill(fill, entry.number); true }
                    }
                },
            update = { view -> (view as? LongPressWidgetHostView)?.onLongPress = { env.offered.value = id } },
        )
        // Over the widget, not under it: a row below would push the grid apart. Scrolls when a one-cell widget is shorter than the rows
        if (env.offered.value == id) {
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().background(TerminalPalette.current.background)
                    .verticalScroll(rememberScrollState()),
            ) {
                WidgetFill.entries.forEach { fill -> ActionRow(fill.row) { env.offered.value = null; env.onFill(fill, entry.number) } }
            }
        }
    }
}

@Composable
private fun ActionRow(label: String, onTap: () -> Unit) {
    Text(
        label,
        Modifier.fillMaxWidth().heightIn(min = ROW_MIN_HEIGHT).clickable(role = Role.Button, onClick = onTap)
            .padding(vertical = 4.dp),
        style = lineStyle(LineKind.OUTPUT),
    )
}
