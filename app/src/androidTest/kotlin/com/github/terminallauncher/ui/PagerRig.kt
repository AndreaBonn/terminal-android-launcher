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
class PagerRig(private val compose: ComposeContentTestRule, private val activityOf: () -> ComponentActivity, lines: Int = 0) {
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
        extras = TerminalExtras(widgetSlots = { listOf(WidgetSlot(appWidgetId = 1, provider = "p/.W", heightDp = 100)) }),
    )

    fun show() = compose.setContent {
        CompositionLocalProvider(LocalWidgetViews provides { context, _ -> TextView(context).apply { text = "w1" } }) {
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

    fun onHome() {
        compose.runOnUiThread { viewModel.onHome() }
        compose.waitForIdle()
    }

    val onWidgetPage get() = viewModel.ui.value.widgetsVisible

    fun indicator(): SemanticsNodeInteraction = compose.onNodeWithTag(PAGE_INDICATOR_TAG)

    fun indicatorShown() = compose.onAllNodes(hasTestTag(PAGE_INDICATOR_TAG)).fetchSemanticsNodes().isNotEmpty()

    fun widgetPageDisplayed() = compose.onNodeWithTag(WIDGET_PANE_TAG).assertIsDisplayed()
}

