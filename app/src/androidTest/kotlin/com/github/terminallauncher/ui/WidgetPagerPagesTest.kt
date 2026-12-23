package com.github.terminallauncher.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.github.terminallauncher.core.CellSpan
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.WidgetSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** T2315 and T2316 (R26, R27, I15): one pager screen per widget page, following the board as widgets come and go. */
class WidgetPagerPagesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun slot(id: Int, page: Int) = WidgetSlot(appWidgetId = id, provider = "p/.W$id", heightDp = 100, span = CellSpan(4, 2), page = page)

    private val rig by lazy { PagerRig(compose, { compose.activity }, slots = mutableListOf(slot(1, 0), slot(2, 1), slot(3, 2))) }

    private fun paneTags() = compose.onAllNodes(hasTestTag(WIDGET_PANE_TAG)).fetchSemanticsNodes().size

    private fun widgetDisplayed(id: Int) = compose.onNodeWithTag(widgetTag(id)).assertIsDisplayed()

    @Test
    fun widget_opensTheFirstWidgetPage_andOnlyItsWidgetsAreComposed() {
        rig.show()
        rig.run("widget")
        assertEquals(1, rig.widgetPage)
        widgetDisplayed(1)
        assertTrue("page 3 composed from page 1", compose.onAllNodes(hasTestTag(widgetTag(3))).fetchSemanticsNodes().isEmpty())
        assertFalse("a heading is left", compose.onAllNodes(androidx.compose.ui.test.hasText("pagina 2")).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun anAddedWidget_onAThirdPage_opensThatPage() {
        rig.show()
        rig.slots += slot(4, 3)
        rig.refresh()
        assertEquals(4, rig.widgetPage)
        widgetDisplayed(4)
    }

    @Test
    fun home_fromThePageThree_returnsToTheTerminal() {
        rig.show()
        rig.slots += slot(4, 2)
        rig.refresh()
        assertEquals(3, rig.widgetPage)
        rig.onHome()
        assertNull(rig.widgetPage)
        compose.onNodeWithTag(INPUT_TAG).assertIsDisplayed()
    }

    @Test
    fun back_fromThePageThree_returnsToTheTerminal() {
        rig.show()
        rig.slots += slot(4, 2)
        rig.refresh()
        rig.back()
        assertNull(rig.widgetPage)
    }

    @Test
    fun theLastWidgetOfTheOpenPageRemoved_movesToThePreviousPage_withoutCrashing() {
        rig.show()
        rig.slots += slot(4, 2)
        rig.refresh()
        assertEquals(3, rig.widgetPage)
        rig.slots.removeAll { it.page == 2 }
        rig.refresh()
        assertEquals(2, rig.widgetPage)
        widgetDisplayed(2)
        assertEquals("the pager lost a screen", 1, paneTags())
    }

    @Test
    fun allWidgetsRemoved_leaveOneWidgetPageWithTheAddRow() {
        rig.show()
        rig.slots += slot(4, 2)
        rig.refresh()
        rig.slots.clear()
        rig.refresh()
        assertEquals(1, rig.widgetPage)
        compose.onNodeWithText(Messages.ADD_ROW).assertIsDisplayed()
        compose.onNodeWithText(Messages.WIDGETS_EMPTY).assertIsDisplayed()
    }
}
