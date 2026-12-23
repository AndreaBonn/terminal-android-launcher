package com.github.terminallauncher.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

/** The block cursor sits where the user is writing, and a recalled command is edited from its end. */
class CaretTest {
    @get:Rule
    val compose = createComposeRule()

    private val viewModel = TerminalViewModel(
        { _, _ -> Reply() }, apps = { emptyList() }, settings = MutableStateFlow(LauncherSettings()),
    )

    private fun input() = compose.onNodeWithTag(INPUT_TAG)

    private fun selection(range: TextRange) = SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, range)

    private fun blockAt(caret: Int) = SemanticsMatcher.expectValue(CursorCaret, caret)

    @Test
    fun movingTheCaret_movesTheBlockWithIt() {
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        input().performTextInput("abcdef")
        input().assert(blockAt(6))
        input().performTextInputSelection(TextRange(2))
        input().assert(selection(TextRange(2)))
        input().assert(blockAt(2))
    }

    @Test
    fun recalledCommand_putsTheCaretAtItsEnd() {
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        compose.runOnIdle { viewModel.onInputChange("apri telefono"); viewModel.submit() }
        compose.onNodeWithTag(HISTORY_TAG).performClick()
        compose.waitForIdle()
        input().assert(selection(TextRange(13)))
        input().assert(blockAt(13))
    }

    @Test
    fun typingInTheMiddle_keepsTheCaretAfterTheInsertedText() {
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        input().performTextInput("apritel")
        input().performTextInputSelection(TextRange(4))
        input().performTextInput(" ")
        compose.waitForIdle()
        input().assert(selection(TextRange(5)))
        input().assert(blockAt(5))
    }
}
