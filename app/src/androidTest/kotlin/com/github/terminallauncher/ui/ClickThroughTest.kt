package com.github.terminallauncher.ui

import android.util.Log
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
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
 * T156, on the real AVD: one tap on a row of each list (R5, R13, R15) and what it does, plus the focus the prompt
 * keeps (a hardware keyboard must keep typing into it) and what TalkBack reads. `notifiche` and `rm alert` rows are
 * not covered: they need a posted notification and a granted listener, which an instrumented run cannot arrange
 * without the user's tap on the system settings screen (the row builders are covered on the JVM).
 */
class ClickThroughTest {
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = NameAsked.before(compose)

    private val isActionRow = SemanticsMatcher("scrollback row with a click action") {
        it.config.getOrNull(SemanticsProperties.Role) == Role.Button && it.config.getOrNull(SemanticsActions.OnClick) != null
    } and hasAnyAncestor(hasTestTag(SCROLLBACK_TAG))

    private fun run(line: String) {
        compose.onNodeWithTag(INPUT_TAG).performTextInput(line)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
    }

    private fun rows(matcher: SemanticsMatcher = isActionRow): SemanticsNodeInteractionCollection = compose.onAllNodes(matcher)

    private fun tapFirstRow(matcher: SemanticsMatcher = isActionRow) {
        // Scrolling a lazy list that is still filling can throw inside Compose: only scroll when the row is not composed
        if (rows(matcher).fetchSemanticsNodes().isEmpty()) compose.onNodeWithTag(SCROLLBACK_TAG).performScrollToNode(matcher)
        rows(matcher)[0].performClick()
        compose.waitForIdle()
    }

    /** A widget with several sizes lists them before adding (R22): tap the default row, the first. */
    private val anySizeRow = SemanticsMatcher("size row like 4x2") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { SIZE_ROW.containsMatchIn(it.text) }
    }

    private fun pickDefaultSizeIfListed() {
        val defaultRow = isActionRow and hasText(DEFAULT_SIZE_MARK, substring = true)
        val listed = runCatching { compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(anySizeRow).fetchSemanticsNodes().isNotEmpty() } }.isSuccess
        if (listed) tapFirstRow(defaultRow)
    }

    private fun topActivity() = shell("dumpsys activity activities").lineSequence().firstOrNull { "topResumedActivity" in it }.orEmpty()

    private fun promptKeepsFocus() = compose.onNodeWithTag(INPUT_TAG).assertIsFocused()

    @After
    fun removeWhatTheTestAdded() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val host = (context.applicationContext as TerminalLauncherApp).widgetHost
        host.hostedIds().forEach(host::deleteId)
        java.io.File(context.filesDir, WidgetCodec.FILE_NAME).delete()
    }

    @Test
    fun lsRow_opensTheApp_andOnReturnThePromptHasFocus() {
        run("ls")
        tapFirstRow()
        val packageName = InstrumentationRegistry.getInstrumentation().targetContext.packageName
        assertTrue("the app did not open, top: ${topActivity()}", waitFor(TIMEOUT_MS) { packageName !in topActivity() })
        shell("am start -n $packageName/.MainActivity")
        waitFor(TIMEOUT_MS) { packageName in topActivity() }
        compose.waitForIdle()
        promptKeepsFocus()
    }

    @Test
    fun cronologiaRow_thatChanges_waitsInThePrompt() {
        run(CHANGING)
        run("cronologia")
        tapFirstRow(isActionRow and hasText(CHANGING, substring = true))
        compose.onNodeWithTag(INPUT_TAG).assertTextEquals(CHANGING)
        promptKeepsFocus()
    }

    @Test
    fun temaMenuRow_fillsThePrompt() {
        run("tema")
        tapFirstRow()
        val typed = compose.onNodeWithTag(INPUT_TAG).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
        assertTrue("prompt after the tap: '$typed'", typed.startsWith("tema"))
        promptKeepsFocus()
    }

    @Test
    fun widgetAddRow_runsAtOnce_thenRemoveRowFillsThePrompt() {
        shell("appwidget grantbind --package ${InstrumentationRegistry.getInstrumentation().targetContext.packageName} --user 0")
        run("widget aggiungi")
        tapFirstRow(isActionRow and hasText(PLAIN_ROW, substring = true))
        pickDefaultSizeIfListed()
        assertTrue("the widget was not added", waitFor(TIMEOUT_MS) {
            runCatching { compose.waitUntil(POLL_TIMEOUT_MS) { compose.onAllNodes(hasText("widget aggiunto", substring = true)).fetchSemanticsNodes().isNotEmpty() } }.isSuccess
        })
        // The page switched to the panel; back goes to the terminal, where the prompt is
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        run("widget rimuovi")
        // The older add-list rows are still above: the remove menu is the last thing printed
        val menuRows = rows().fetchSemanticsNodes().size
        rows()[menuRows - 1].performClick()
        compose.waitForIdle()
        val typed = compose.onNodeWithTag(INPUT_TAG).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
        assertEquals("widget rimuovi 1 ", typed)
        promptKeepsFocus()
    }

    @Test
    fun tappableRow_isAButtonWithAClickLabel_andTheMergedNodeReadsTheRowText() {
        run(CHANGING)
        run("cronologia")
        val row = isActionRow and hasText(CHANGING, substring = true)
        compose.onNodeWithTag(SCROLLBACK_TAG).performScrollToNode(row)
        val unmerged = compose.onAllNodes(isActionRow and hasAnyDescendant(hasText(CHANGING, substring = true)), useUnmergedTree = true)[0].fetchSemanticsNode().config
        assertEquals(Role.Button, unmerged.getOrNull(SemanticsProperties.Role))
        val label = unmerged.getOrNull(SemanticsActions.OnClick)?.label
        assertTrue("click label: $label", !label.isNullOrBlank())
        val merged = compose.onAllNodes(row)[0].fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        Log.i(TAG, "merged Text=$merged clickLabel=$label")
        assertTrue("merged text: $merged", merged.any { CHANGING in it })
    }

    private companion object {
        const val TAG = "ClickThrough"
        const val CHANGING = "widget rimuovi 9"
        const val PLAIN_ROW = "Your screen time"
        const val DEFAULT_SIZE_MARK = "(predefinita)"
        val SIZE_ROW = Regex("^\\s*\\d+\\s+\\d+x\\d+")
        const val TIMEOUT_MS = 15_000L
        const val POLL_TIMEOUT_MS = 500L
    }
}
