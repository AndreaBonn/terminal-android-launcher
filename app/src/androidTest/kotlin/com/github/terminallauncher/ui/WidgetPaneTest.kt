package com.github.terminallauncher.ui

import android.widget.TextView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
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

    private val created = mutableMapOf<Int, TextView>()
    private val slots = (1..6).map { WidgetSlot(appWidgetId = it, provider = "p/.W$it", heightDp = 200) }.toMutableList()

    private lateinit var viewModel: TerminalViewModel

    private fun show() {
        viewModel = TerminalViewModel(
            CommandHandler { line, _ -> if (line == "widget") Reply(effect = UiEffect.ShowWidgetPage) else Reply() },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings()),
            extras = TerminalExtras(widgetSlots = { slots.toList() }),
        )
        compose.setContent {
            CompositionLocalProvider(
                LocalWidgetViews provides { context, id -> TextView(context).apply { text = "w$id" }.also { created[id] = it } },
            ) {
                TerminalScreen(viewModel, animationsEnabled = false)
            }
        }
    }

    private fun run(line: String) {
        compose.onNodeWithTag(INPUT_TAG).performTextInput(line)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
    }

    private fun paneShown() = runCatching { compose.onNodeWithTag(WIDGET_PANE_TAG).assertIsDisplayed() }.isSuccess

    @Test
    fun widget_opensTheWidgetPage_andBackToTheTerminalHidesIt() {
        show()
        assertTrue(!paneShown())
        run("widget")
        assertTrue(paneShown())
        compose.runOnUiThread { viewModel.showTerminal() }
        compose.waitForIdle()
        assertTrue(!paneShown())
    }

    private fun top(id: Int): Int {
        val at = IntArray(2)
        created.getValue(id).getLocationOnScreen(at)
        return at[1]
    }

    @Test
    fun tallWidgets_scrollInThePage() {
        show()
        run("widget")
        val viewportBottom = compose.onNodeWithTag(WIDGET_PANE_TAG).fetchSemanticsNode().boundsInWindow.bottom
        // Six widgets of 200 dp do not fit: the last one starts below the viewport until the page is scrolled
        compose.runOnUiThread { assertTrue("last widget already in view", top(6) >= viewportBottom) }
        repeat(2) { compose.onNodeWithTag(WIDGET_PANE_TAG).performTouchInput { swipeUp() } }
        compose.waitForIdle()
        compose.runOnUiThread { assertTrue("last widget not scrolled into view: ${top(6)} vs $viewportBottom", top(6) < viewportBottom) }
    }

    @Test
    fun removingTheFirstWidget_detachesItsViewAndKeepsTheSecond() {
        show()
        run("widget")
        slots.removeAt(0)
        // Any reply refreshes the slots without leaving the widget page (the prompt is off screen there)
        compose.runOnUiThread { viewModel.report(Reply()) }
        compose.waitForIdle()
        compose.runOnUiThread {
            assertTrue("removed widget still shown", created.getValue(1).isAttachedToWindow.not())
            assertTrue("second widget not shown", created.getValue(2).isAttachedToWindow)
        }
    }
}
