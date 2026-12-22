package com.github.terminallauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The status line on a Pixel 8 Pro held upright (1344 px wide at 480 dpi, system font scale 1): the density is
 * given to the composition, so the answer does not depend on the size of the emulator that runs the test.
 * The Home screen pads the column by 8 dp on each side.
 */
class StatusLineWidthTest {
    @get:Rule
    val compose = createComposeRule()

    private fun lineCount(text: String, density: Density = PIXEL_8_PRO): Int {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides density) {
                Box(Modifier.width(with(density) { PIXEL_8_PRO_WIDTH_PX.toDp() }).padding(8.dp)) { StatusLine(text) }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag(STATUS_TAG).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
            .action?.invoke(layouts)
        return layouts.single().lineCount
    }

    @Test
    fun statusLine_widestNormalContentWithAlarm_isOneLine() {
        assertEquals(1, lineCount("22:00  mer 30 dic  100%+  sv ven 07:30"))
    }

    @Test
    fun statusLine_tooLongContent_wraps() {
        // The paired case: the measurement can see a second line, so the one above is a real result
        assertEquals(2, lineCount("22:00  mer 30 dic  100%+  sv ven 07:30  " + "x".repeat(WRAPPING_TAIL)))
    }

    private companion object {
        const val PIXEL_8_PRO_WIDTH_PX = 1344
        const val WRAPPING_TAIL = 30
        val PIXEL_8_PRO = Density(density = 3f, fontScale = 1f)
    }
}
