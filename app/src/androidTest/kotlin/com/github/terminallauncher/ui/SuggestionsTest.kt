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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.doubleClick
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
    fun tapChip_completesTheInput() {
        input.performTextInput("fotoc")
        compose.onNodeWithText("Fotocamera").performClick()
        // A single tap fires once the double-tap window has passed without a second tap
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_WINDOW_MS)
        input.assertTextEquals("Fotocamera")
    }

    @Test
    fun doubleTapUniqueChip_runsTheLine() {
        input.performTextInput("fotoc")
        compose.onNodeWithText("Fotocamera").performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertEquals(listOf("Fotocamera"), handled)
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
        compose.onNodeWithText("pulisci").performClick()
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_WINDOW_MS)
        input.assertTextEquals("pulisci")
    }

    private companion object {
        const val DOUBLE_TAP_WINDOW_MS = 1_000L
    }
}
