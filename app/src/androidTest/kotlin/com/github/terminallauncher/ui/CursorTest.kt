package com.github.terminallauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test

class CursorTest {
    @get:Rule
    val compose = createComposeRule()

    private fun visible(expected: Boolean) = SemanticsMatcher.expectValue(CursorVisible, expected)

    private fun show(blinking: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val visible = rememberCursorVisible(blinking)
            Box(Modifier.testTag(TAG).cursorVisibility(visible))
        }
    }

    @Test
    fun blinking_isVisibleAtStart_andHiddenAfter530ms() {
        show(blinking = true)
        compose.onNodeWithTag(TAG).assert(visible(true))
        compose.mainClock.advanceTimeBy(CURSOR_BLINK_MS.toLong() + FRAME_MS)
        compose.onNodeWithTag(TAG).assert(visible(false))
        compose.mainClock.advanceTimeBy(CURSOR_BLINK_MS.toLong())
        compose.onNodeWithTag(TAG).assert(visible(true))
    }

    @Test
    fun animationsOff_cursorStaysVisible() {
        show(blinking = false)
        compose.mainClock.advanceTimeBy(CURSOR_BLINK_MS.toLong() + FRAME_MS)
        compose.onNodeWithTag(TAG).assert(visible(true))
    }

    private companion object {
        const val TAG = "cursor"
        const val FRAME_MS = 32L
    }
}
