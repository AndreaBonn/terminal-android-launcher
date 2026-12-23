package com.github.terminallauncher.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import android.widget.TextView
import androidx.compose.ui.test.assertIsDisplayed
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.WidgetSlot
import kotlinx.coroutines.flow.MutableStateFlow

/** The terminal screen with the `widget` command and one fake widget, for the tests of the two pages. */
class PagerRig(
    private val compose: ComposeContentTestRule,
    private val activityOf: () -> ComponentActivity,
    lines: Int = 0,
    /** What the board holds; change it, then [refresh] to let the screen read it as after a command. */
    val slots: MutableList<WidgetSlot> = mutableListOf(WidgetSlot(appWidgetId = 1, provider = "p/.W", heightDp = 100)),
) {
    val viewModel = TerminalViewModel(
        CommandHandler { line, _ ->
            when (line) {
                "widget" -> Reply(effect = UiEffect.ShowWidgetPage)
                "fill" -> Reply.text(*Array(lines) { "riga $it" })
                else -> Reply()
            }
        },
        apps = { emptyList() },
        settings = MutableStateFlow(LauncherSettings()),
        extras = TerminalExtras(widgetSlots = { slots.toList() }),
    )

    fun show() = compose.setContent {
        CompositionLocalProvider(LocalWidgetViews provides { context, id -> TextView(context).apply { text = "w$id" } }) {
            TerminalScreen(viewModel, animationsEnabled = false)
        }
    }

    fun run(line: String) {
        compose.onNodeWithTag(INPUT_TAG).performTextInput(line)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
    }

    fun back() {
        compose.runOnUiThread { activityOf().onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** Any reply refreshes the slots without the prompt, which is off screen on a widget page. */
    fun refresh() {
        compose.runOnUiThread { viewModel.report(Reply()) }
        compose.waitForIdle()
    }

    /** The widget page the pager is on, 1-based; null on the terminal. */
    val widgetPage get() = viewModel.ui.value.widgetPage

    fun onHome() {
        compose.runOnUiThread { viewModel.onHome() }
        compose.waitForIdle()
    }

    val onWidgetPage get() = viewModel.ui.value.widgetsVisible

    fun indicator(): SemanticsNodeInteraction = compose.onNodeWithTag(PAGE_INDICATOR_TAG)

    fun indicatorShown() = compose.onAllNodes(hasTestTag(PAGE_INDICATOR_TAG)).fetchSemanticsNodes().isNotEmpty()

    fun widgetPageDisplayed() = compose.onNodeWithTag(WIDGET_PANE_TAG).assertIsDisplayed()
}

