package com.github.terminallauncher.ui

import android.content.Context
import android.view.View
import android.view.ViewConfiguration
import android.widget.TextView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.centerX
import androidx.compose.ui.test.centerY
import androidx.compose.ui.test.down
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.up
import androidx.compose.ui.test.width
import com.github.terminallauncher.core.CellSpan
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.WidgetSlot
import com.github.terminallauncher.platform.LongPressWidgetHostView
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The actions a widget offers on a long press and to TalkBack (R28, R31, Q22): each fills the prompt with the global number. */
class WidgetPaneActionsTest {
    @get:Rule
    val compose = createComposeRule()

    // Page 1 holds widgets 1 and 2, page 2 holds widget 3: a number local to the page would be 1 there
    private val slots = listOf(
        slot(11, CellSpan(2, 2), page = 0), slot(12, CellSpan(2, 2), page = 0),
        slot(13, CellSpan(4, 2), page = 1),
    )
    private val typed = mutableListOf<String>()
    private lateinit var viewModel: TerminalViewModel

    private fun slot(id: Int, span: CellSpan, page: Int) =
        WidgetSlot(appWidgetId = id, provider = "p/.W$id", heightDp = 70 * span.h - 30, span = span, page = page)

    private fun hosted(context: Context, id: Int): View =
        LongPressWidgetHostView(context).also { it.addView(TextView(context).apply { text = "w$id" }) }

    private fun show() {
        viewModel = TerminalViewModel(
            CommandHandler { line, _ ->
                typed += line
                if (line == "widget") Reply(effect = UiEffect.ShowWidgetPage) else Reply.text("elenco")
            },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings()),
            extras = TerminalExtras(widgetSlots = { slots }),
        )
        compose.setContent {
            CompositionLocalProvider(LocalWidgetViews provides ::hosted) { TerminalScreen(viewModel, animationsEnabled = false) }
        }
        compose.onNodeWithTag(INPUT_TAG).performTextInput("widget")
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
    }

    private fun toPage2() {
        compose.onRoot().performTouchInput { swipe(Offset(centerX, centerY), Offset(centerX - width * 0.4f, centerY)) }
        compose.waitForIdle()
        assertEquals(2, viewModel.ui.value.widgetPage)
    }

    private fun longPress(id: Int) {
        compose.onNodeWithTag(widgetTag(id)).performTouchInput { down(center) }
        Thread.sleep(ViewConfiguration.getLongPressTimeout() + 600L)
        compose.onNodeWithTag(widgetTag(id)).performTouchInput { up() }
        compose.waitForIdle()
    }

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun tapRow(label: String) {
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    private fun talkBack(id: Int, label: String) {
        val actions = compose.onNodeWithTag(widgetTag(id)).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { actions.single { it.label == label }.action() }
        compose.waitForIdle()
    }

    @Test
    fun longPress_offersResizeMoveAndRemove() {
        show()
        assertTrue(!shown(Messages.RESIZE_ROW) && !shown(Messages.MOVE_ROW) && !shown(Messages.REMOVE_ROW))
        longPress(11)
        assertTrue("no [dimensione]", shown(Messages.RESIZE_ROW))
        assertTrue("no [sposta]", shown(Messages.MOVE_ROW))
        assertTrue("no [rimuovi]", shown(Messages.REMOVE_ROW))
    }

    private fun page2LongPressRow_fills(row: String, command: String) {
        show()
        toPage2()
        longPress(13)
        tapRow(row)
        assertEquals("widget $command 3 ", viewModel.ui.value.input)
        assertEquals("a row must wait for Enter", listOf("widget"), typed)
    }

    @Test
    fun onPage2_resizeRowFillsThePromptWithTheGlobalNumber() = page2LongPressRow_fills(Messages.RESIZE_ROW, "dimensione")

    @Test
    fun onPage2_moveRowFillsThePromptWithTheGlobalNumber() = page2LongPressRow_fills(Messages.MOVE_ROW, "sposta")

    @Test
    fun onPage2_removeRowFillsThePromptWithTheGlobalNumber() = page2LongPressRow_fills(Messages.REMOVE_ROW, "rimuovi")

    @Test
    fun onPage1_theNumberIsTheSameAsTheLocalOne() {
        show()
        longPress(12)
        tapRow(Messages.MOVE_ROW)
        assertEquals("widget sposta 2 ", viewModel.ui.value.input)
    }

    private fun page2TalkBack_fills(label: String, command: String) {
        show()
        toPage2()
        talkBack(13, label)
        assertEquals("widget $command 3 ", viewModel.ui.value.input)
        assertEquals("an action must wait for Enter", listOf("widget"), typed)
    }

    @Test
    fun talkBack_resizeActionUsesTheGlobalNumber() = page2TalkBack_fills("dimensione widget", "dimensione")

    @Test
    fun talkBack_moveActionUsesTheGlobalNumber() = page2TalkBack_fills("sposta widget", "sposta")

    @Test
    fun talkBack_removeActionUsesTheGlobalNumber() = page2TalkBack_fills("rimuovi widget", "rimuovi")
}
