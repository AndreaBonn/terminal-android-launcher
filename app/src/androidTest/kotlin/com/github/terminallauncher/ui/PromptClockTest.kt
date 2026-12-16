package com.github.terminallauncher.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalTime

class PromptClockTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun timeInPrompt_followsTheClock() {
        var now = LocalTime.of(9, 5, 59)
        val viewModel = TerminalViewModel(
            CommandHandler { _, _ -> Reply() },
            apps = { emptyList() },
            settings = MutableStateFlow(LauncherSettings(prompt = "[{ora}]")),
        )
        compose.mainClock.autoAdvance = false
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false, clock = { now }) }
        compose.mainClock.advanceTimeByFrame()
        assertTrue(shown("[09:05] "))
        now = LocalTime.of(9, 6, 0)
        compose.mainClock.advanceTimeBy(SECOND_MS)
        assertTrue(shown("[09:06] "))
    }

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private companion object {
        const val SECOND_MS = 1_000L
    }
}
