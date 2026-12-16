package com.github.terminallauncher.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.pressKey
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.Reply
import androidx.compose.ui.layout.boundsInRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class SuggestionsTest {
    @get:Rule
    val compose = createComposeRule()

    private val handled = mutableListOf<String>()
    private val apps = listOf(
        AppEntry("Fotocamera", "com.android.camera2", "com.android.camera.CameraLauncher", 0),
        AppEntry("Chrome", "com.android.chrome", "com.google.Main", 0),
    )

    @Before
    fun setUp() {
        val viewModel = TerminalViewModel(CommandHandler { line, _ -> handled += line; Reply() }, apps = { apps })
        compose.setContent { TerminalScreen(viewModel) }
    }

    private val input get() = compose.onNodeWithTag(INPUT_TAG)

    @Test
    fun typing_partialName_showsChip() {
        input.performTextInput("fotoc")
        compose.onNodeWithText("Fotocamera").assertExists()
    }

    @Test
    fun tapChip_afterUninstall_onlyCompletesTheInput() {
        input.performTextInput("disinstalla fotoc")
        compose.onNodeWithText("Fotocamera").performClick()
        input.assertTextEquals("disinstalla Fotocamera")
        assertEquals(emptyList<String>(), handled)
    }

    @Test
    fun tapAppChip_runsTheLine() {
        input.performTextInput("fotoc")
        compose.onNodeWithText("Fotocamera").performClick()
        compose.waitForIdle()
        assertEquals(listOf("Fotocamera"), handled)
    }

    @Test
    fun completeButton_writesTheDimmedRest() {
        input.performTextInput("chr")
        compose.onNodeWithTag(COMPLETE_TAG).assertIsEnabled().performClick()
        input.assertTextEquals("Chrome")
        compose.onNodeWithTag(COMPLETE_TAG).assertIsNotEnabled()
    }

    @Test
    fun tabKey_completesTheInput() {
        input.performTextInput("chr")
        input.performKeyInput { pressKey(Key.Tab) }
        input.assertTextEquals("Chrome")
    }

    @Test
    fun upKey_recallsThePreviousCommand() {
        input.performTextInput("aiuto")
        input.performImeAction()
        input.performKeyInput { pressKey(Key.DirectionUp) }
        input.assertTextEquals("aiuto")
    }

    @Test
    fun emptyInput_showsRecentCommandsAsChips() {
        input.performTextInput("aiuto")
        input.performImeAction()
        input.performTextInput("pulisci")
        input.performImeAction()
        val pulisci = compose.onNodeWithText("pulisci").assertExists().fetchSemanticsNode().boundsInRoot
        val aiuto = compose.onNodeWithText("aiuto").assertExists().fetchSemanticsNode().boundsInRoot
        assertTrue("most recent first: $pulisci vs $aiuto", pulisci.left < aiuto.left)
        // pulisci changes the screen, so a tap only puts it in the prompt
        compose.onNodeWithText("pulisci").performClick()
        input.assertTextEquals("pulisci")
    }
}
