package com.github.terminallauncher.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.waitFor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test

class TerminalScreenTest {
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = NameAsked.before(compose)

    private fun printed(text: String) =
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun help_thenEnter_printsTheAppCommand() {
        assertFalse(printed("  app "))
        compose.onNodeWithTag(INPUT_TAG).performTextInput("aiuto")
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
        // The help is taller than the screen and the list composes only visible lines: scroll to the one sought
        compose.onNodeWithTag(SCROLLBACK_TAG).performScrollToNode(hasText("  app ", substring = true))
        assertTrue(printed("  app "))
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val PACKAGE = "com.github.terminallauncher"
    }

    @Test
    fun back_doesNotCloseTheLauncher() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertFalse(compose.activity.isFinishing)
        // A root Activity without a BackHandler would moveTaskToBack: the launcher must still be on top
        val stillTop = waitFor(TIMEOUT_MS) {
            shell("dumpsys activity activities").lineSequence()
                .any { it.contains("topResumedActivity") && it.contains(PACKAGE) }
        }
        assertTrue("launcher no longer resumed after Back", stillTop)
    }
}
