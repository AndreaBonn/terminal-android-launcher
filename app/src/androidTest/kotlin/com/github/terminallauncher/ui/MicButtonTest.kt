package com.github.terminallauncher.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.ItalianModel
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Recognizer
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.VoiceEvent
import com.github.terminallauncher.core.VoicePhase
import com.github.terminallauncher.core.VoiceRecognizer
import com.github.terminallauncher.core.VoiceSupport
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The hold-to-talk gesture on the real button, with a recognizer that answers what the test says. */
class MicButtonTest {
    @get:Rule
    val compose = createComposeRule()

    private class FakeRecognizer : VoiceRecognizer {
        val calls = mutableListOf<String>()
        var listener: ((VoiceEvent) -> Unit)? = null
        override fun start(recognizer: Recognizer, onEvent: (VoiceEvent) -> Unit) {
            calls += "start"
            listener = onEvent
        }
        override fun stop() { calls += "stop" }
        override fun cancel() { calls += "cancel" }
        override fun downloadModel() = Unit
    }

    private val recognizer = FakeRecognizer()
    private val handled = mutableListOf<String>()
    private val viewModel = TerminalViewModel(
        CommandHandler { line, _ -> handled += line; Reply() },
        apps = { emptyList() },
        settings = MutableStateFlow(LauncherSettings()),
        extras = TerminalExtras(
            voice = VoiceDeps(recognizer, { VoiceSupport(onDevice = true, italian = ItalianModel.INSTALLED, system = false) }, { true }),
        ),
    )

    private fun mic() = compose.onNodeWithTag(MIC_TAG)

    private fun state(phase: VoicePhase) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, micState(phase))

    private fun listening() {
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        mic().performTouchInput { down(center) }
        compose.runOnIdle { recognizer.listener!!(VoiceEvent.Ready) }
        mic().assert(state(VoicePhase.LISTENING))
    }

    @Test
    fun holdSpeakAndLift_runsTheHeardLine() {
        listening()
        mic().performTouchInput { up() }
        compose.runOnIdle { recognizer.listener!!(VoiceEvent.Heard("chrome")) }
        compose.waitForIdle()
        assertEquals(listOf("start", "stop"), recognizer.calls)
        assertEquals(listOf("chrome"), handled)
        mic().assert(state(VoicePhase.IDLE))
    }

    /** A finger sliding a little off the 48dp target keeps listening until it lifts. */
    @Test
    fun slidingOffTheButton_keepsListeningUntilLift() {
        listening()
        mic().performTouchInput { moveTo(centerLeft.copy(x = -width.toFloat())) }
        compose.waitForIdle()
        assertEquals(listOf("start"), recognizer.calls)
        mic().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(listOf("start", "stop"), recognizer.calls)
    }

    /** A gesture the system cancels still releases the recognizer. */
    @Test
    fun aCancelledGesture_stillReleases() {
        listening()
        mic().performTouchInput { cancel() }
        compose.waitForIdle()
        assertEquals(listOf("start", "stop"), recognizer.calls)
    }

    @Test
    fun talkBack_seesAButtonWithItsState_andOneActionStartsAndStops() {
        compose.setContent { TerminalScreen(viewModel, animationsEnabled = false) }
        mic().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        mic().assert(state(VoicePhase.IDLE))
        mic().performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnIdle { recognizer.listener!!(VoiceEvent.Ready) }
        mic().assert(state(VoicePhase.LISTENING))
        mic().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("start", "stop"), recognizer.calls)
    }

    @Test
    fun everyLabel_hasTheSameWidth_soThePromptDoesNotMove() {
        assertEquals(1, VoicePhase.entries.map { micLabel(it).length }.distinct().size)
    }
}
