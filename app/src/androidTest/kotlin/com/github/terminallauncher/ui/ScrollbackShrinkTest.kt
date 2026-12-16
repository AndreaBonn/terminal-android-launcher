package com.github.terminallauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

/**
 * Seen on the AVD: back from another Activity the keyboard opens again and takes height from below, after the
 * list has scrolled to the newest line, which ends up out of view. The same happens when the widget panel grows.
 */
class ScrollbackShrinkTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun spaceTakenFromBelow_keepsTheNewestLineInView() {
        var height by mutableStateOf(800.dp)
        val viewModel = TerminalViewModel(
            CommandHandler { _, _ -> Reply.text(*Array(40) { "riga $it" }, LAST_LINE) },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings()),
        )
        compose.setContent {
            Box(Modifier.height(height)) { TerminalScreen(viewModel, animationsEnabled = false) }
        }
        compose.onNodeWithTag(INPUT_TAG).performTextInput("aiuto")
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
        compose.onNodeWithText(LAST_LINE).assertIsDisplayed()
        // The keyboard is open in this test too: 600 dp leaves the list about a third of its height
        height = 600.dp
        compose.waitForIdle()
        compose.onNodeWithText(LAST_LINE).assertIsDisplayed()
    }

    /** The paired negative: someone reading older lines is not pulled back to the end by the keyboard. */
    @Test
    fun spaceTakenFromBelow_leavesAUserReadingOlderLinesWhereTheyAre() {
        var height by mutableStateOf(800.dp)
        val viewModel = TerminalViewModel(
            CommandHandler { _, _ -> Reply.text(*Array(40) { "riga $it" }, LAST_LINE) },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings()),
        )
        compose.setContent {
            Box(Modifier.height(height)) { TerminalScreen(viewModel, animationsEnabled = false) }
        }
        compose.onNodeWithTag(INPUT_TAG).performTextInput("aiuto")
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
        compose.onNodeWithTag(SCROLLBACK_TAG).performScrollToNode(hasText("riga 3"))
        compose.waitForIdle()
        height = 600.dp
        compose.waitForIdle()
        compose.onNodeWithText("riga 3").assertIsDisplayed()
    }

    private companion object {
        const val LAST_LINE = "ultima riga della risposta"
    }
}
