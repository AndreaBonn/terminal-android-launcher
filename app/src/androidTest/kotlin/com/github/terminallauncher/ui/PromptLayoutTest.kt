package com.github.terminallauncher.ui

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The input line on a phone: a long prompt and a long command must not end up under [→] and the mic button. */
class PromptLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(prompt: String) {
        val viewModel = TerminalViewModel(
            CommandHandler { _, _ -> Reply() },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings(prompt = prompt)),
        )
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
    }

    private fun input() = compose.onNodeWithTag(INPUT_TAG).getBoundsInRoot()

    @Test
    fun longPrompt_movesTheInputUnderThePrompt() {
        show(LONG_PROMPT)
        val prompt = compose.onNode(hasText("$LONG_PROMPT ")).getBoundsInRoot()
        assertTrue("input beside a prompt that leaves it no room", input().top >= prompt.bottom)
    }

    @Test
    fun shortPrompt_keepsTheInputOnTheSameLine() {
        show("$")
        val prompt = compose.onNode(hasText("$ ")).getBoundsInRoot()
        assertTrue("short prompt pushed the input down", input().top < prompt.bottom)
    }

    @Test
    fun longCommand_wrapsInsteadOfScrollingUnderTheButtons() {
        show(LONG_PROMPT)
        val oneLine = input().let { it.bottom - it.top }
        compose.onNodeWithTag(INPUT_TAG).performTextInput(LONG_COMMAND)
        compose.waitForIdle()
        assertTrue("long command did not wrap", input().let { it.bottom - it.top } > oneLine)
    }

    @Test
    fun input_keepsAGapBeforeTheCompleteButton() {
        show(LONG_PROMPT)
        val complete = compose.onNodeWithTag(COMPLETE_TAG).getBoundsInRoot()
        assertTrue("input touches [→]", complete.left - input().right >= MIN_GAP)
    }

    @Test
    fun newlineInTheField_runsTheLine() {
        val ran = mutableListOf<String>()
        val viewModel = TerminalViewModel(
            CommandHandler { line, _ -> Reply().also { ran += line } },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings(prompt = "$")),
        )
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        compose.onNodeWithTag(INPUT_TAG).performTextInput("tema\nverde")
        compose.waitForIdle()
        assertEquals(listOf("tema"), ran)
        assertEquals("", viewModel.ui.value.input)
    }

    private companion object {
        const val LONG_PROMPT = "bonn@pixel-8-pro:~$"
        const val LONG_COMMAND = "widget aggiungi calendario mensile grande"
        val MIN_GAP = 8.dp
    }
}
