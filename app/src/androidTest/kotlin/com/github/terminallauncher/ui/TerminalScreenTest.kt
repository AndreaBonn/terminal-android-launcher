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
import org.junit.Test

class TerminalScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun printed(text: String) =
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun help_thenEnter_printsTheAppCommand() {
        assertFalse(printed("  app "))
        compose.onNodeWithTag(INPUT_TAG).performTextInput("aiuto")
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
        assertTrue(printed("  app "))
    }

    @Test
    fun emptyEnter_addsAPromptLineWithoutError() {
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
        assertTrue(printed("bonn@telefono:~$"))
        assertFalse(printed("non trovat"))
    }

    @Test
    fun back_doesNotCloseTheLauncher() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertFalse(compose.activity.isFinishing)
    }
}
