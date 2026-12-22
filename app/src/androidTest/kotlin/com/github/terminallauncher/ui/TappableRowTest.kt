package com.github.terminallauncher.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.LineAction
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.TerminalLine
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A row with an action is a button: one tap runs it or fills the prompt (decisions D4, D8, D10 of usable-commands). */
class TappableRowTest {
    @get:Rule
    val compose = createComposeRule()

    private val handled = mutableListOf<String>()

    private val handler = CommandHandler { line, _ ->
        handled += line
        if (line == LIST) {
            Reply(
                listOf(
                    TerminalLine("apri calendario", action = LineAction("apri calendario", true, OPEN_LABEL)),
                    TerminalLine("rimuovi 1", action = LineAction("rimuovi 1", false, REMOVE_LABEL)),
                    TerminalLine("riga semplice"),
                ),
            )
        } else {
            Reply()
        }
    }

    private fun showRows() {
        val viewModel = TerminalViewModel(handler, apps = { emptyList() }, settings = MutableStateFlow(LauncherSettings()))
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        compose.onNodeWithTag(INPUT_TAG).performTextInput(LIST)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
    }

    @Test
    fun tapOnRunsAtOnceRow_runsItsCommand() {
        showRows()
        compose.onNodeWithText("apri calendario").performClick()
        compose.waitForIdle()
        assertEquals(listOf(LIST, "apri calendario"), handled)
    }

    @Test
    fun tapOnChangingRow_fillsThePromptWithoutRunning() {
        showRows()
        compose.onNodeWithText("rimuovi 1").performClick()
        compose.waitForIdle()
        assertEquals(listOf(LIST), handled)
        compose.onNodeWithTag(INPUT_TAG).assertTextEquals("rimuovi 1")
    }

    @Test
    fun actionRow_isAButtonWithItsLabelAndAtLeast44dp() {
        showRows()
        val row = compose.onNodeWithText("rimuovi 1")
        row.assert(SemanticsMatcher("role is Button") { it.config.getOrNull(SemanticsProperties.Role) == Role.Button })
        row.assert(SemanticsMatcher("click label is $REMOVE_LABEL") { it.config.getOrNull(SemanticsActions.OnClick)?.label == REMOVE_LABEL })
        row.assertHeightIsAtLeast(44.dp)
    }

    @Test
    fun plainRow_isNotAButton() {
        showRows()
        val isButton = SemanticsMatcher("role is Button") { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
        assertFalse(isButton.matches(compose.onNodeWithText("riga semplice").fetchSemanticsNode()))
        assertTrue(handled.size == 1)
    }

    private companion object {
        const val LIST = "lista"
        const val OPEN_LABEL = "esegui apri calendario"
        const val REMOVE_LABEL = "scrivi rimuovi 1"
    }
}
