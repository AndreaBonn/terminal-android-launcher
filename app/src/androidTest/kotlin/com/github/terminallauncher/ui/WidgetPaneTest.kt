package com.github.terminallauncher.ui

import android.widget.TextView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.centerX
import androidx.compose.ui.test.centerY
import androidx.compose.ui.test.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.CellSpan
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
    // Page 0 holds two side by side 2x2 widgets (the long-press tests use them); then two pages of two 4x2 each
    private val slots = listOf(
        slot(1, CellSpan(2, 2), page = 0), slot(2, CellSpan(2, 2), page = 0),
        slot(3, CellSpan(4, 2), page = 1), slot(4, CellSpan(4, 2), page = 1),
        slot(5, CellSpan(4, 2), page = 2), slot(6, CellSpan(4, 2), page = 2),
    ).toMutableList()

    private fun slot(id: Int, span: CellSpan, page: Int) =
        WidgetSlot(appWidgetId = id, provider = "p/.W$id", heightDp = 70 * span.h - 30, span = span, page = page)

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

    private fun hostOf(id: Int) = created.getValue(id).parent as android.view.View

    private fun bounds(id: Int): android.graphics.Rect {
        val at = IntArray(2)
        hostOf(id).getLocationOnScreen(at)
        return android.graphics.Rect(at[0], at[1], at[0] + hostOf(id).width, at[1] + hostOf(id).height)
    }

    private fun widthDp(id: Int) = hostOf(id).width / hostOf(id).resources.displayMetrics.density

    @Test
    fun grid_twoSquareWidgetsShareARow_aWideOneSitsBelow() {
        slots.clear()
        slots += listOf(slot(1, CellSpan(2, 2), 0), slot(2, CellSpan(2, 2), 0), slot(3, CellSpan(4, 2), 0))
        show()
        run("widget")
        compose.runOnUiThread {
            assertEquals("same top", bounds(1).top, bounds(2).top)
            assertTrue("second not to the right", bounds(2).left >= bounds(1).right)
            assertEquals("half of the wide one", widthDp(3) / 2, widthDp(1), 1f)
            assertEquals("the two squares are as wide", widthDp(1), widthDp(2), 1f)
            assertTrue("wide widget not below", bounds(3).top >= bounds(1).bottom)
            assertEquals("a 2x2 and a 4x2 are as tall", hostOf(3).height, hostOf(1).height)
        }
    }

    @Test
    fun pages_areOneToAScreen_withoutHeaders_andOnlyTheShownPageIsComposed() {
        show()
        run("widget")
        assertTrue("a header is left for page 2", !shown(Messages.widgetPageHeader(2)))
        assertTrue("a header is left for page 1", !shown(Messages.widgetPageHeader(1)))
        assertTrue("page 2 composed on page 1", compose.onAllNodes(hasTestTag(widgetTag(3))).fetchSemanticsNodes().isEmpty())
        val viewport = compose.onNodeWithTag(WIDGET_PANE_TAG).fetchSemanticsNode().boundsInWindow
        compose.runOnUiThread { assertTrue("page 1 pokes out of the viewport", bounds(1).bottom <= viewport.bottom + 1) }
    }

    private fun swipeSideways(toward: Float) {
        compose.onRoot().performTouchInput { swipe(Offset(centerX, centerY), Offset(centerX + toward * width * 0.4f, centerY)) }
        compose.waitForIdle()
    }

    @Test
    fun swipeLeft_bringsInTheNextPagesWidgets_andNumbersStayGlobal() {
        show()
        run("widget")
        swipeSideways(-1f)
        assertEquals(2, viewModel.ui.value.widgetPage)
        compose.onNodeWithTag(widgetTag(3)).assertIsDisplayed()
        val remove = compose.onNodeWithTag(widgetTag(4)).fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "rimuovi widget" }
        compose.runOnIdle { remove.action() }
        compose.waitForIdle()
        assertEquals("widget rimuovi 4 ", viewModel.ui.value.input)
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
    fun swipeStartingOnAWidget_stillTurnsThePage_andOffersNoRemove() {
        show()
        run("widget")
        compose.onNodeWithTag(widgetTag(2)).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals("the swipe did not turn the page", 2, viewModel.ui.value.widgetPage)
        assertTrue("a swipe offered remove", !shown(Messages.REMOVE_ROW))
    }
}
