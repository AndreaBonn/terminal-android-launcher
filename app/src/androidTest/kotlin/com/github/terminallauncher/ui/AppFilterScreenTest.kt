package com.github.terminallauncher.ui

import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.github.terminallauncher.MainActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test

/** `ls <text>` against the real catalog of the AVD, which has Chrome and Maps installed. */
class AppFilterScreenTest {
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = NameAsked.before(compose)

    private fun run(line: String) {
        compose.onNodeWithTag(INPUT_TAG).performTextInput(line)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
    }

    /** A numbered row of the app list for [name] ("3  Chrome", R13), and nothing else: not the echo, not "Chrome [lavoro]". */
    private fun appRow(name: String) = SemanticsMatcher("app row $name") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { Regex("""\s*\d+  ${Regex.escape(name)}""").matches(it.text) }
    }

    /**
     * Walks the scrollback until the row of [name] is composed. The rows are buttons that merge their text, so the
     * merged-tree search behind performScrollToNode does not see it: scroll by index and look in the unmerged tree.
     */
    private fun scrolledTo(name: String): Boolean {
        val count = compose.onNodeWithTag(SCROLLBACK_TAG).fetchSemanticsNode().children.size + MAX_ROWS
        return (0 until count).any { index ->
            runCatching { compose.onNodeWithTag(SCROLLBACK_TAG).performScrollToIndex(index) }.isSuccess && shown(name)
        }
    }

    private fun shown(name: String) = compose.onAllNodes(appRow(name), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun ls_withFilter_listsOnlyTheMatchingApp_andPlainLsListsThemAll() {
        // The catalog fills after the first frame: retry the filtered list until the app shows up
        compose.waitUntil(TIMEOUT_MS) {
            run("ls chr")
            compose.waitForIdle()
            shown("Chrome")
        }
        assertFalse("Maps listed by `ls chr`", shown("Maps"))
        run("ls")
        // Rows with an action are 44dp tall (D10): the full list is longer than the screen, scroll to the row first
        compose.waitUntil(TIMEOUT_MS) { scrolledTo("Maps") }
        assertTrue(shown("Chrome"))
    }

    /** I9: an app row starts with an icon slot, so its name sits right of where a plain line's text starts. */
    @Test
    fun ls_appRow_hasAnIconSlotBeforeTheName() {
        compose.waitUntil(TIMEOUT_MS) {
            run("ls chr")
            compose.waitForIdle()
            shown("Chrome")
        }
        val density = compose.activity.resources.displayMetrics.density
        val nameLeft = leftOf(appRow("Chrome"))
        val plainLeft = leftOf(hasText("ls chr", substring = true))
        assertTrue(
            "no icon slot: name at $nameLeft px, plain text at $plainLeft px",
            nameLeft - plainLeft >= MIN_ICON_SLOT_DP * density,
        )
    }

    private fun leftOf(matcher: SemanticsMatcher): Float =
        compose.onAllNodes(matcher, useUnmergedTree = true)[0].fetchSemanticsNode().positionInRoot.x

    private companion object {
        const val MAX_ROWS = 200
        const val TIMEOUT_MS = 10_000L
        const val MIN_ICON_SLOT_DP = 24
    }
}
