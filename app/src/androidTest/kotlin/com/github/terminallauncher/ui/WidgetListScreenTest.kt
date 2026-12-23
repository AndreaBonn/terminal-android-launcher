package com.github.terminallauncher.ui

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.TerminalLauncherApp
import com.github.terminallauncher.core.WidgetCodec
import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.waitFor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/**
 * T118, on the real AVD: `widget aggiungi` lists the installed widgets, a tap on the screen-time row (a provider
 * with no configuration screen) adds it (the bind
 * permission is granted by `appwidget grantbind`, the stand-in for the user's tap on "consenti", see
 * docs/dod-fase6-emulatore.md), and no row shows a class name.
 */
class WidgetListScreenTest {
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = NameAsked.before(compose)

    private fun run(line: String) {
        compose.onNodeWithTag(INPUT_TAG).performTextInput(line)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
    }

    private fun texts(): List<String> = compose.onAllNodes(SemanticsMatcher("has text") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }

    /** Retries through the compose rule, so the polling is synchronised with the UI thread and survives a new Activity instance. */
    private fun settled(condition: () -> Boolean) = waitFor(TIMEOUT_MS) {
        runCatching { compose.waitUntil(POLL_TIMEOUT_MS, condition) }.isSuccess
    }

    private fun shown(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    @After
    fun removeWhatTheTestAdded() {
        // Through the host, not the prompt: the Activity may be away on the configuration screen or on the widget page
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val host = (context.applicationContext as TerminalLauncherApp).widgetHost
        host.hostedIds().forEach(host::deleteId)
        java.io.File(context.filesDir, WidgetCodec.FILE_NAME).delete()
    }

    @Test
    fun widgetAdd_tapOnAWidgetRow_addsTheWidget_andNoRowShowsAClassName() {
        shell("appwidget grantbind --package ${InstrumentationRegistry.getInstrumentation().targetContext.packageName} --user 0")
        run("widget aggiungi")
        // The list is longer than the screen: the row is scrolled to, like a finger would
        compose.onNodeWithTag(SCROLLBACK_TAG).performScrollToNode(hasText(PLAIN_ROW, substring = true))
        compose.waitForIdle()
        val classLike = Regex("/\\.|[A-Za-z]\\.[A-Z][A-Za-z]+Provider|Provider\\b")
        val offending = texts().filter { classLike.containsMatchIn(it) }
        assertTrue("rows with a class name: $offending", offending.isEmpty())
        compose.onAllNodes(hasText(PLAIN_ROW, substring = true))[0].performClick()
        pickDefaultSizeIfListed()
        // The Activity was away for the configuration screen and may be a new instance: poll until its hierarchy is back
        assertTrue("the widget was not added, top: ${shell("dumpsys activity activities").lineSequence().firstOrNull { "topResumedActivity" in it }}; ${runCatching { texts() }}", settled { shown("widget aggiunto") })
        val saved = java.io.File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, WidgetCodec.FILE_NAME)
        assertTrue("widgets.json lacks the widget: ${runCatching { saved.readText() }}", saved.exists() && saved.readText().contains(PLAIN_PROVIDER))
        // The widget is in the panel: the page switched to it and the hosted view is there
        assertTrue("no widget in the panel", settled { compose.onAllNodes(hasTestTagStartingWith("terminal-widget-")).fetchSemanticsNodes().isNotEmpty() })
        assertEquals(1, compose.onAllNodes(hasTestTagStartingWith("terminal-widget-")).fetchSemanticsNodes().size)
    }

    /** A widget with several sizes lists them before adding (R22): tap the default row, the first. */
    private val anySizeRow = SemanticsMatcher("size row like 4x2") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { SIZE_ROW.containsMatchIn(it.text) }
    }

    private fun pickDefaultSizeIfListed() {
        val defaultRow = hasText(DEFAULT_SIZE_MARK, substring = true)
        val listed = runCatching { compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(anySizeRow).fetchSemanticsNodes().isNotEmpty() } }.isSuccess
        if (!listed) return
        // The default is the first row, above the visible tail of the list: scroll to it like a finger would
        compose.onNodeWithTag(SCROLLBACK_TAG).performScrollToNode(defaultRow)
        compose.onAllNodes(defaultRow)[0].performClick()
    }

    private fun hasTestTagStartingWith(prefix: String) = SemanticsMatcher("tag $prefix*") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    private companion object {
        const val PLAIN_ROW = "Your screen time"
        const val DEFAULT_SIZE_MARK = "(predefinita)"
        val SIZE_ROW = Regex("^\\s*\\d+\\s+\\d+x\\d+")
        const val PLAIN_PROVIDER = "ScreenTimeWidgetProviderReceiver"
        const val TIMEOUT_MS = 15_000L
        const val POLL_TIMEOUT_MS = 500L
    }
}
