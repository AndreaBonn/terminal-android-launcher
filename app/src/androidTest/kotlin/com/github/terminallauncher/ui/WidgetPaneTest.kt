package com.github.terminallauncher.ui

import android.widget.TextView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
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
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.platform.LongPressWidgetHostView
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsNotDisplayed
import org.junit.Assert.assertEquals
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

    private val typed = mutableListOf<String>()
    private val clicks = mutableMapOf<Int, Int>()

    /** A widget the way the system hosts it: a long-press host view around a child with its own click. */
    private fun hostedWidget(context: android.content.Context, id: Int): android.view.View =
        LongPressWidgetHostView(context).also { host ->
            host.addView(TextView(context).apply { text = "w$id"; setOnClickListener { clicks.merge(id, 1, Int::plus) } })
        }.also { created[id] = (it.getChildAt(0) as TextView) }

    private fun show(views: (android.content.Context, Int) -> android.view.View? = ::hostedWidget) {
        viewModel = TerminalViewModel(
            CommandHandler { line, _ ->
                typed += line
                if (line == "widget") Reply(effect = UiEffect.ShowWidgetPage) else Reply.text("elenco")
            },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings()),
            extras = TerminalExtras(widgetSlots = { slots.toList() }),
        )
        compose.setContent {
            CompositionLocalProvider(
                LocalWidgetViews provides views,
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

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun addRow_isOnThePageWithWidgets_andTapGoesBackToTheTerminalAndRunsWidgetAdd() {
        show()
        run("widget")
        assertTrue("no add row on a page with widgets", shown(Messages.ADD_ROW))
        compose.onNodeWithText(Messages.ADD_ROW).performClick()
        compose.waitForIdle()
        assertTrue("still on the widget page", !paneShown())
        assertEquals(listOf("widget", "widget aggiungi"), typed)
        assertTrue("the add list is not in the scrollback", shown("elenco"))
    }

    @Test
    fun addRow_isOnTheEmptyPageToo() {
        slots.clear()
        show()
        run("widget")
        assertTrue(shown(Messages.ADD_ROW))
    }

    /** A real finger on the first widget: down, the real long-press timeout, up (the test clock does not run the view's timer). */
    private fun holdOn(id: Int, holdMs: Long) {
        compose.onNodeWithTag(widgetTag(id)).performTouchInput { down(center) }
        Thread.sleep(holdMs)
        compose.onNodeWithTag(widgetTag(id)).performTouchInput { up() }
        compose.waitForIdle()
    }

    @Test
    fun longPress_offersRemove_tapFillsThePrompt() {
        show()
        run("widget")
        assertTrue("remove offered before any long press", !shown(Messages.REMOVE_ROW))
        holdOn(2, android.view.ViewConfiguration.getLongPressTimeout() + 600L)
        assertTrue("no remove control after a long press", shown(Messages.REMOVE_ROW))
        assertEquals("the long press opened the widget", null, clicks[2])
        compose.onNodeWithText(Messages.REMOVE_ROW).performClick()
        compose.waitForIdle()
        assertTrue("still on the widget page", !paneShown())
        assertEquals("widget rimuovi 2 ", viewModel.ui.value.input)
        assertEquals("removing must wait for Enter", listOf("widget"), typed)
    }

    @Test
    fun talkBackAction_removesWithoutALongPress() {
        show()
        run("widget")
        val node = compose.onNodeWithTag(widgetTag(2)).fetchSemanticsNode()
        val remove = node.config[SemanticsActions.CustomActions].single { it.label == "rimuovi widget" }
        compose.runOnIdle { remove.action() }
        compose.waitForIdle()
        assertEquals("widget rimuovi 2 ", viewModel.ui.value.input)
        assertEquals("removing must wait for Enter", listOf("widget"), typed)
    }

    @Test
    fun shortTap_reachesTheWidget() {
        show()
        run("widget")
        holdOn(1, 60L)
        assertEquals("the short tap did not reach the widget", 1, clicks[1])
        assertTrue("a short tap offered remove", !shown(Messages.REMOVE_ROW))
    }

    @Test
    fun swipeStartingOnAWidget_stillScrollsThePage_andOffersNoRemove() {
        show()
        run("widget")
        val viewportBottom = compose.onNodeWithTag(WIDGET_PANE_TAG).fetchSemanticsNode().boundsInWindow.bottom
        compose.runOnUiThread { assertTrue("last widget already in view", top(6) >= viewportBottom) }
        repeat(2) { compose.onNodeWithTag(widgetTag(2)).performTouchInput { swipeUp() } }
        compose.waitForIdle()
        compose.runOnUiThread { assertTrue("page did not scroll under a swipe on a widget: ${top(6)} vs $viewportBottom", top(6) < viewportBottom) }
        assertTrue("a swipe offered remove", !shown(Messages.REMOVE_ROW))
    }
}
