package com.github.terminallauncher.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The `[↑]` button on the real prompt row: each tap brings back the previous command. */
class HistoryButtonTest {
    @get:Rule
    val compose = createComposeRule()

    private val viewModel = TerminalViewModel(
        { _, _ -> Reply() }, apps = { emptyList() }, settings = MutableStateFlow(LauncherSettings()),
    )

    private fun button() = compose.onNodeWithTag(HISTORY_TAG)

    @Test
    fun taps_walkBackThroughTheCommands_andStopAtTheOldest() {
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        listOf("uno", "due").forEach { line ->
            compose.runOnIdle { viewModel.onInputChange(line); viewModel.submit() }
        }
        val shown = List(3) { button().performClick(); compose.waitForIdle(); viewModel.ui.value.input }
        assertEquals(listOf("due", "uno", "uno"), shown)
    }

    @Test
    fun emptyHistory_tapLeavesThePrompt() {
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        compose.runOnIdle { viewModel.onInputChange("abc") }
        button().performClick()
        compose.waitForIdle()
        assertEquals("abc", viewModel.ui.value.input)
    }

    @Test
    fun talkBack_seesAButtonDescribedAsThePreviousCommand() {
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        button().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        button().assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("comando precedente")))
    }
}
