package com.github.terminallauncher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.terminallauncher.core.NotificationFact
import com.github.terminallauncher.core.NotificationRow
import com.github.terminallauncher.core.NotificationOpening
import com.github.terminallauncher.core.OpenOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NotificationBandTest {
    @get:Rule
    val compose = createComposeRule()

    private val kasia = NotificationRow("wa Kasia (2)", listOf("k1", "k2"), "WhatsApp Kasia (2)")
    private val mamma = NotificationRow("cp Mamma", listOf("c1"), "Telefono Mamma")
    private val more = NotificationRow("+3 altre", emptyList())

    private fun fact(key: String, title: String, time: Long = 1) = NotificationFact(
        key, "com.whatsapp", "WhatsApp", title, null, 1, 0, false, false, "msg", true, time, 0,
    )

    @Test
    fun twoRows_showTheirTexts_andTheTapOnTheSecondReportsThatRow() {
        val tapped = mutableListOf<NotificationRow>()
        compose.setContent { NotificationBand(listOf(kasia, mamma), tapped::add) }
        compose.onNodeWithText("wa Kasia (2)", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Telefono Mamma").performClick()
        assertEquals(listOf(mamma), tapped)
    }

    @Test
    fun rows_areAtLeast44dpTall() {
        compose.setContent { NotificationBand(listOf(kasia, mamma), {}) }
        compose.onNodeWithContentDescription("WhatsApp Kasia (2)").assertHeightIsAtLeast(44.dp)
        compose.onNodeWithContentDescription("Telefono Mamma").assertHeightIsAtLeast(44.dp)
    }

    @Test
    fun noRows_leavesNoBand_whileRowsLeaveOne() {
        var rows by mutableStateOf(listOf(kasia))
        compose.setContent { NotificationBand(rows, {}) }
        compose.onNodeWithTag(NOTIFICATION_BAND_TAG).assertExists()
        rows = emptyList()
        compose.onNodeWithTag(NOTIFICATION_BAND_TAG).assertDoesNotExist()
    }

    @Test
    fun overflowLine_isShown_butTapsNothing() {
        val tapped = mutableListOf<NotificationRow>()
        compose.setContent { NotificationBand(listOf(kasia, more), tapped::add) }
        compose.onNodeWithContentDescription("+3 altre").performClick()
        assertTrue(tapped.isEmpty())
        // Not a control: a screen reader must not announce a button that does nothing
        val config = compose.onNodeWithContentDescription("+3 altre").fetchSemanticsNode().config
        assertTrue(SemanticsActions.OnClick !in config)
    }

    @Test
    fun row_isAButtonWithAnActionLabel_andReadsTheAppNameNotTheCode() {
        compose.setContent { NotificationBand(listOf(kasia), {}) }
        val config = compose.onNodeWithContentDescription("WhatsApp Kasia (2)").fetchSemanticsNode().config
        assertEquals(Role.Button, config[SemanticsProperties.Role])
        assertEquals("apri notifica", config[SemanticsActions.OnClick].label)
        compose.onNodeWithContentDescription("wa Kasia (2)").assertDoesNotExist()
    }

    @Test
    fun host_showsTheRowsOfTheFacts_sendsTheKeyOfTheTappedRow_andFollowsTheFlow() {
        val facts = MutableStateFlow(listOf(fact("a", "Kasia", time = 2), fact("b", "Mamma", time = 1)))
        val sent = mutableListOf<String>()
        val controller = NotificationController(facts, NotificationOpening { sent += it; OpenOutcome.OPENED })
        compose.setContent { NotificationBandHost(controller, onFailed = {}) }
        compose.onNodeWithContentDescription("WhatsApp Kasia").assertExists()
        compose.onNodeWithContentDescription("WhatsApp Mamma").performClick()
        assertEquals(listOf("b"), sent)
        facts.value = listOf(fact("a", "Kasia"))
        compose.waitUntil(2_000) { compose.onAllNodesWithDescriptionCount("WhatsApp Mamma") == 0 }
        facts.value = emptyList()
        compose.waitUntil(2_000) { compose.onAllNodesWithTagCount(NOTIFICATION_BAND_TAG) == 0 }
    }

    @Test
    fun host_aTapThatOpensNothing_reportsWhy() {
        val facts = MutableStateFlow(listOf(fact("a", "Kasia")))
        var outcome = OpenOutcome.OPENED
        val failures = mutableListOf<OpenOutcome>()
        val controller = NotificationController(facts, NotificationOpening { outcome })
        compose.setContent { NotificationBandHost(controller, onFailed = failures::add) }
        compose.onNodeWithContentDescription("WhatsApp Kasia").performClick()
        assertTrue("an opened notification is not a failure", failures.isEmpty())
        outcome = OpenOutcome.GONE
        compose.onNodeWithContentDescription("WhatsApp Kasia").performClick()
        outcome = OpenOutcome.NO_ACCESS
        compose.onNodeWithContentDescription("WhatsApp Kasia").performClick()
        assertEquals(listOf(OpenOutcome.GONE, OpenOutcome.NO_ACCESS), failures)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithDescriptionCount(text: String) =
        onAllNodesWithContentDescription(text).fetchSemanticsNodes().size

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(tag: String) =
        onAllNodesWithTag(tag).fetchSemanticsNodes().size
}
