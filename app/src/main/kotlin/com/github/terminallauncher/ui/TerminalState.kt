package com.github.terminallauncher.ui

import com.github.terminallauncher.core.Chip
import com.github.terminallauncher.core.Contact
import com.github.terminallauncher.core.HistoryStore
import com.github.terminallauncher.core.SettingsControl
import com.github.terminallauncher.core.SystemScreen
import com.github.terminallauncher.core.TerminalLine
import com.github.terminallauncher.core.UsageBook
import com.github.terminallauncher.core.WidgetProvider
import com.github.terminallauncher.core.WidgetSlot
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Read-only sources the screen shows besides apps and settings: alias names for completion, panel widgets. */
data class TerminalExtras(
    val aliasNames: () -> List<String> = { emptyList() },
    /** Empty without the permission: names are only offered when the contacts may be read. */
    val contacts: () -> List<Contact> = { emptyList() },
    val widgetSlots: () -> List<WidgetSlot> = { emptyList() },
    /** Installed widget providers, for the chips after `widget aggiungi ` and the names of the panel's widgets. */
    val widgetProviders: () -> List<WidgetProvider> = { emptyList() },
    /** Drops widgets whose app was uninstalled; returns a line for each one dropped. */
    val pruneWidgets: () -> List<String> = { emptyList() },
    val voice: VoiceDeps = VoiceDeps(),
    val history: HistoryStore = HistoryStore.None,
    val usage: UsageBook = UsageBook(),
    val settingsControl: SettingsControl? = null,
    val deviceName: () -> String? = { null },
    /** Where the work of a [com.github.terminallauncher.core.UiEffect.Background] reply runs. */
    val background: CoroutineDispatcher = Dispatchers.Default,
)

/**
 * `scrollRequest` grows each time the view must jump to the newest line; `focusRequest` each time the prompt
 * must take focus and open the keyboard again (Home pressed while the launcher is in front).
 */
data class TerminalUiState(
    val lines: List<TerminalLine> = emptyList(),
    val input: String = "",
    val suggestions: List<String> = emptyList(),
    /** Chips a reply asked for (`rm alert`): drawn instead of the suggestions until the next key press. */
    val chips: List<Chip> = emptyList(),
    val scrollRequest: Int = 0,
    val focusRequest: Int = 0,
    val booting: Boolean = false,
    /** The widget page shown (1-based), null on the terminal. */
    val widgetPage: Int? = null,
    val widgetSlots: List<WidgetSlot> = emptyList(),
    val systemScreen: SystemScreen? = null,
    /** The rest of the name the completion would write, drawn dimmed after the cursor (empty when none). */
    val ghost: String = "",
) {
    val widgetsVisible: Boolean get() = widgetPage != null
}
