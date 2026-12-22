package com.github.terminallauncher.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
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

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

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
        compose.waitUntil(TIMEOUT_MS) { shown("Maps") }
        assertTrue(shown("Chrome"))
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
