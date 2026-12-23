package com.github.terminallauncher.ui

import android.app.UiAutomation
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.test.centerX
import androidx.compose.ui.test.centerY
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.width
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.CellSpan
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.WidgetSlot
import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.waitFor
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * T2318 (R29): turning the device keeps the pages and the order of the widgets, and nothing overlaps. The activity is
 * recreated by the system as in the real launcher while the ViewModel (the board) survives, as it does there.
 */
class WidgetRotationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    // Page 1: 2x2, 2x2, 4x2; page 2: one 4x4
    private val slots = listOf(
        slot(1, CellSpan(2, 2), 0), slot(2, CellSpan(2, 2), 0), slot(3, CellSpan(4, 2), 0), slot(4, CellSpan(4, 4), 1),
    )

    private fun slot(id: Int, span: CellSpan, page: Int) =
        WidgetSlot(appWidgetId = id, provider = "p/.W$id", heightDp = 70 * span.h - 30, span = span, page = page)

    private val viewModel = TerminalViewModel(
        CommandHandler { line, _ -> if (line == "widget") Reply(effect = UiEffect.ShowWidgetPage) else Reply() },
        apps = { emptyList() },
        settings = MutableStateFlow(LauncherSettings()),
        extras = TerminalExtras(widgetSlots = { slots }),
    )

    private val labels = slots.associate { it.appWidgetId to "w${it.appWidgetId} ${it.span.w}x${it.span.h}" }

    /** A visible stand-in for a widget: a coloured block that says which one it is. */
    private fun block(context: Context, id: Int): View = TextView(context).apply {
        text = labels.getValue(id)
        textSize = 24f
        gravity = Gravity.CENTER
        setTextColor(Color.BLACK)
        setBackgroundColor(listOf(Color.rgb(120, 200, 150), Color.rgb(240, 200, 100), Color.rgb(130, 170, 230), Color.rgb(220, 140, 160))[id - 1])
    }

    private fun setContentOn(activity: ComponentActivity) = activity.setContent {
        CompositionLocalProvider(LocalWidgetViews provides ::block) { TerminalScreen(viewModel, animationsEnabled = false) }
    }

    private fun boundsOf(id: Int): Rect = compose.onNodeWithTag(widgetTag(id)).fetchSemanticsNode().boundsInWindow

    /** The widgets of the page on screen, left to right within a row, top to bottom: the order a person reads them. */
    private fun readingOrder(ids: List<Int>) = ids.sortedWith(compareBy({ boundsOf(it).top.toInt() / 4 }, { boundsOf(it).left }))

    private fun assertNoOverlap(ids: List<Int>, where: String) {
        for (a in ids) for (b in ids.filter { it > a }) {
            assertTrue("$where: w$a ${boundsOf(a)} overlaps w$b ${boundsOf(b)}", !boundsOf(a).deflate(1f).overlaps(boundsOf(b).deflate(1f)))
        }
    }

    private fun swipeToNextPage() {
        compose.onRoot().performTouchInput { swipe(Offset(centerX, centerY), Offset(centerX - width * 0.4f, centerY)) }
        compose.waitForIdle()
    }

    /** Left in /data/local/tmp, where `adb pull` finds it after the run (the app's own files go with the uninstall). */
    private fun screenshot(name: String) {
        shell("screencap -p /data/local/tmp/$name")
    }

    /** Rotates the screen and, once the system has recreated the activity, puts the same board on it again. */
    private fun rotateTo(rotation: Int, landscape: Boolean, scenario: ActivityScenario<ComponentActivity>) {
        instrumentation.uiAutomation.setRotation(rotation)
        assertTrue("the activity never turned", waitFor(TURN_TIMEOUT_MS) {
            var turned = false
            scenario.onActivity { turned = (it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) == landscape }
            turned
        })
        scenario.onActivity { setContentOn(it) }
        compose.waitForIdle()
    }

    @After
    fun backToNatural() {
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }

    @Test
    fun rotation_keepsPagesAndOrder_withoutOverlap() {
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { setContentOn(it) }
            compose.onNodeWithTag(INPUT_TAG).performTextInput("widget")
            compose.onNodeWithTag(INPUT_TAG).performImeAction()
            compose.waitForIdle()
            val page1 = listOf(1, 2, 3)
            val orderBefore = readingOrder(page1)
            assertNoOverlap(page1, "portrait")
            screenshot("t2318-portrait.png")

            rotateTo(UiAutomation.ROTATION_FREEZE_90, landscape = true, scenario)
            assertEquals("page changed by the rotation", 1, viewModel.ui.value.widgetPage)
            assertEquals("order changed by the rotation", orderBefore, readingOrder(page1))
            assertNoOverlap(page1, "landscape")
            screenshot("t2318-landscape.png")
            swipeToNextPage()
            assertEquals(2, viewModel.ui.value.widgetPage)
            boundsOf(4)
            assertEquals("the board changed", slots, viewModel.ui.value.widgetSlots)

            rotateTo(UiAutomation.ROTATION_FREEZE_0, landscape = false, scenario)
            assertEquals("the second page was lost", 2, viewModel.ui.value.widgetPage)
            boundsOf(4)
        }
    }

    private companion object {
        const val TURN_TIMEOUT_MS = 10_000L
    }
}
