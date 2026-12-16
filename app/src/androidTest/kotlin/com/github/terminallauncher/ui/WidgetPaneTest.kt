package com.github.terminallauncher.ui

import android.widget.TextView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.height
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.WidgetSlot
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WidgetPaneTest {
    @get:Rule
    val compose = createComposeRule()

    private val slots = (1..6).map { WidgetSlot(appWidgetId = it, provider = "p/.W$it", heightDp = 200) }

    private fun show() {
        val viewModel = TerminalViewModel(
            CommandHandler { _, _ -> Reply(effect = UiEffect.ToggleWidgets) },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings()),
            extras = TerminalExtras(widgetSlots = { slots }),
        )
        compose.setContent {
            CompositionLocalProvider(LocalWidgetViews provides { context, id -> TextView(context).apply { text = "w$id" } }) {
                TerminalScreen(viewModel, animationsEnabled = false)
            }
        }
    }

    private fun run(line: String) {
        compose.onNodeWithTag(INPUT_TAG).performTextInput(line)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
    }

    private fun paneShown() = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(WIDGET_PANE_TAG))
        .fetchSemanticsNodes().isNotEmpty()

    @Test
    fun widget_togglesThePanel() {
        show()
        assertTrue(!paneShown())
        run("widget")
        assertTrue(paneShown())
        run("widget")
        assertTrue(!paneShown())
    }

    @Test
    fun tallWidgets_stayWithinHalfTheScreen_andThePromptStaysVisible() {
        show()
        run("widget")
        val pane = compose.onNodeWithTag(WIDGET_PANE_TAG).getBoundsInRoot()
        val root = compose.onRoot().getBoundsInRoot()
        assertTrue("pane ${pane.height} root ${root.height}", pane.height <= root.height / 2)
        compose.onNodeWithTag(INPUT_TAG).assertIsDisplayed()
    }
}
