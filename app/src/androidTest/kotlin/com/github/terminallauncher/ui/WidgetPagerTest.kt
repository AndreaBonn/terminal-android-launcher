package com.github.terminallauncher.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasTestTag
import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.waitFor
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** T1602 and T1603 (Q13): `widget` opens the widget page; Back and Home return to the terminal, prompt in focus. */
class WidgetPagerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val rig by lazy { PagerRig(compose, { compose.activity }) }

    @Test
    fun widget_showsTheWidgetPageFullScreen_andNotAPanelAbovethePrompt() {
        rig.show()
        compose.onNodeWithTag(WIDGET_PANE_TAG).assertIsNotDisplayed()
        rig.run("widget")
        assertTrue(rig.onWidgetPage)
        rig.widgetPageDisplayed()
        // Full height: the pane is as tall as the screen, not capped at half of it
        val pane = compose.onNodeWithTag(WIDGET_PANE_TAG).fetchSemanticsNode().boundsInRoot.height
        val root = compose.onNodeWithTag(WIDGET_PANE_TAG).fetchSemanticsNode().layoutInfo.coordinates.parentLayoutCoordinates!!.size.height
        assertTrue("pane $pane of $root", pane >= root * 0.8f)
    }

    @Test
    fun back_fromTheWidgetPage_returnsToTheTerminal_andOnTheTerminalDoesNothing() {
        rig.show()
        rig.back()
        assertFalse(rig.onWidgetPage)
        rig.run("widget")
        rig.back()
        assertFalse(rig.onWidgetPage)
        compose.onNodeWithTag(INPUT_TAG).assertIsDisplayed()
    }

    private fun keyboardShown() = shell("dumpsys input_method").contains("mInputShown=true")

    /** The prompt asks for focus once the terminal page has arrived: asked at once, it is off screen and gets none. */
    @Test
    fun home_fromTheWidgetPage_returnsToTheTerminal_withThePromptFocusedAndTheKeyboardUp() {
        assumeTrue("no soft keyboard installed", shell("ime list -s").isNotBlank())
        assumeTrue("soft keyboard hidden while a hardware one is attached", shell("settings get secure show_ime_with_hard_keyboard").trim() == "1")
        rig.show()
        rig.run("widget")
        assertTrue(rig.onWidgetPage)
        assertTrue("keyboard still up on the widget page", waitFor(KEYBOARD_MS) { !keyboardShown() })
        rig.onHome()
        assertFalse(rig.onWidgetPage)
        compose.onNodeWithTag(INPUT_TAG).assertIsDisplayed().assertIsFocused()
        assertTrue("keyboard not up after Home", waitFor(KEYBOARD_MS) { keyboardShown() })
    }

    @Test
    fun widgetViews_areComposedOnlyWhileTheWidgetPageIsShownOrComing() {
        rig.show()
        assertFalse("widgets composed on the terminal page", widgetPaneComposed())
        rig.run("widget")
        assertTrue(widgetPaneComposed())
        rig.back()
        assertFalse("widgets still composed after Back", widgetPaneComposed())
    }

    private fun widgetPaneComposed() =
        compose.onAllNodes(hasTestTag(WIDGET_PANE_TAG)).fetchSemanticsNodes().isNotEmpty()

    private companion object {
        const val KEYBOARD_MS = 5_000L
    }

    @Test
    fun promptFocus_leavesOnTheWidgetPage_andReturnsWithTheTerminal() {
        rig.show()
        compose.onNodeWithTag(INPUT_TAG).assertIsFocused()
        rig.run("widget")
        compose.onNodeWithTag(INPUT_TAG).assertIsNotFocused()
        rig.back()
        compose.onNodeWithTag(INPUT_TAG).assertIsFocused()
    }
}

