package com.github.terminallauncher.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.CommandParser
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.SettingsCommands
import com.github.terminallauncher.platform.FileStore
import com.github.terminallauncher.platform.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** The question of the first start and the prompt it leads to, on a real settings.json in a fresh folder. */
class FirstStartNameTest {
    @get:Rule
    val compose = createComposeRule()

    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "name-${System.nanoTime()}")
        .also { it.mkdirs() }

    private fun newViewModel(): TerminalViewModel {
        val settings = SettingsRepository(FileStore(folder))
        val handler = CommandHandler { line, _ -> SettingsCommands.reply(CommandParser.parse(line), settings) }
        val extras = TerminalExtras(settingsControl = settings, deviceName = { "Pixel 8" })
        return TerminalViewModel(handler, apps = { emptyList() }, settings = settings.flow, extras = extras)
    }

    private fun show(viewModel: TerminalViewModel) = compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }

    private fun shown(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun type(text: String) {
        compose.onNodeWithTag(INPUT_TAG).performTextInput(text)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
    }

    @Test
    fun firstStart_questionThenNameInThePrompt() {
        show(newViewModel())
        assertTrue(shown(Messages.ASK_NAME))
        assertTrue(shown("user@pixel-8:~$"))
        type("kasia")
        assertTrue(shown("kasia@pixel-8:~$"))
        assertFalse(shown("comando non trovato"))
        assertTrue(shown(Messages.userSet("kasia")))
    }

    @Test
    fun afterTheAnswer_aNewActivityDoesNotAskAndKeepsTheName() {
        val first = newViewModel()
        show(first)
        type("kasia")
        val second = newViewModel()
        assertEquals(emptyList<String>(), second.ui.value.lines.map { it.text })
        assertEquals("kasia@pixel-8:~$", second.promptText())
    }

    @Test
    fun emptyAnswer_keepsTheFallbackAndTheQuestionDoesNotReturn() {
        show(newViewModel())
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
        compose.waitForIdle()
        assertTrue(shown("user@pixel-8:~$"))
        assertEquals(emptyList<String>(), newViewModel().ui.value.lines.map { it.text })
    }

    @Test
    fun utenteCommand_changesThePrompt() {
        show(newViewModel())
        type("kasia")
        type("utente anna")
        assertTrue(shown("anna@pixel-8:~$"))
        assertTrue(shown(Messages.userSet("anna")))
    }
}
