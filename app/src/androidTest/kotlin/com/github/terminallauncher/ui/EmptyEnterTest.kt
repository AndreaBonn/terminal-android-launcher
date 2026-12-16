package com.github.terminallauncher.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import com.github.terminallauncher.core.CommandParser
import com.github.terminallauncher.core.Command
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Reply
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** In-memory settings, so the result does not depend on what the device has persisted. */
class EmptyEnterTest {
    @get:Rule
    val compose = createComposeRule()

    private fun promptNodes() = compose.onAllNodes(hasText(PROMPT, substring = true)).fetchSemanticsNodes().size

    @Test
    fun emptyEnter_addsOnePromptLineAndNoError() {
        val viewModel = TerminalViewModel(
            CommandHandler { line, _ ->
                if (CommandParser.parse(line) == Command.Empty) Reply() else Reply.error("errore")
            },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings(prompt = PROMPT)),
        )
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        assertEquals(1, promptNodes())
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
        assertEquals(2, promptNodes())
        assertEquals(listOf(LineKind.ECHO), viewModel.ui.value.lines.map { it.kind })
    }

    private companion object {
        const val PROMPT = "prova>"
    }
}
