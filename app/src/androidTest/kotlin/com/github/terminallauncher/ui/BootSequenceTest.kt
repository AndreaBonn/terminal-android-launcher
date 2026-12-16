package com.github.terminallauncher.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.terminallauncher.core.BootSequence
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BootSequenceTest {
    @get:Rule
    val compose = createComposeRule()

    private fun viewModel() = TerminalViewModel(
        CommandHandler { _, _ -> Reply() },
        apps = { emptyList() },
        settings = MutableStateFlow(LauncherSettings(bootEffect = true)),
    )

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun typing_completesWithin1500ms() {
        var done = false
        compose.mainClock.autoAdvance = false
        compose.setContent { BootTyping { done = true } }
        compose.mainClock.advanceTimeBy(BOOT_LIMIT_MS)
        assertTrue(done)
        assertTrue(shown(BootSequence.LINES.last()))
    }

    @Test
    fun firstScreenOfTheProcess_withAnimations_plays() {
        BootGate.reset()
        val viewModel = viewModel()
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = true) }
        compose.waitForIdle()
        assertTrue(shown(BootSequence.LINES.last()))
    }

    @Test
    fun animationsOff_noBootLines() {
        BootGate.reset()
        val viewModel = viewModel()
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        compose.waitForIdle()
        assertFalse(viewModel.ui.value.booting)
        assertFalse(shown(BootSequence.LINES.first()))
        // Positive pair: the same view model does boot when asked, so the check above can fail
        compose.runOnUiThread { viewModel.startBoot() }
        assertTrue(viewModel.ui.value.booting)
    }

    private companion object {
        const val BOOT_LIMIT_MS = 1_500L
    }
}
