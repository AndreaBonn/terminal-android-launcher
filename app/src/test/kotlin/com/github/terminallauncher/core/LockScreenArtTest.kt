package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockScreenArtTest {
    private val prompt = "mario@pixel9:~$"
    private val lines = LockScreenArt.lines(prompt)

    private fun layout(width: Int = 1344, height: Int = 2992, text: List<ArtLine> = lines) = LockScreenArt.layout(text, width, height)

    @Test fun lines_areExactlyTheFiveRowsOfTheTerminal() {
        assertEquals(
            listOf(
                ArtLine("mario@pixel9:~$ stato", ArtRole.PROMPT),
                ArtLine("schermo  bloccato", ArtRole.TEXT),
                ArtLine("rete     ok", ArtRole.DIM),
                ArtLine("sync     ok", ArtRole.DIM),
                ArtLine("mario@pixel9:~$ ", ArtRole.PROMPT, cursor = true),
            ),
            lines,
        )
    }

    @Test fun lines_carryThePromptItWasGiven_andNothingElseFromThePhone() {
        val other = LockScreenArt.lines("lei@casa:~#")
        assertEquals("lei@casa:~# stato", other.first().text)
        assertEquals("lei@casa:~# ", other.last().text)
        // the three status rows do not depend on the prompt, so no personal data can reach them
        assertEquals(lines.drop(1).dropLast(1), other.drop(1).dropLast(1))
    }

    @Test fun portrait_putsTheShortSideFirst_whateverTheOrientationReported() {
        assertEquals(ArtSize(1344, 2992), LockScreenArt.portrait(1344, 2992))
        assertEquals(ArtSize(1344, 2992), LockScreenArt.portrait(2992, 1344))
        assertEquals(ArtSize(1080, 1080), LockScreenArt.portrait(1080, 1080))
    }

    @Test fun layout_1344x2992_putsNoRowInTheTopHalf_andNoneBeyondTheWidth() {
        val art = layout()
        assertEquals(5, art.rows.size)
        assertTrue(art.rows.all { it.top >= 2992 * 0.5f })
        assertTrue(art.rows.all { it.right <= 1344 })
    }

    @Test fun layout_staysBelowTheLargeSystemClock_andAboveTheUnlockIcon() {
        // Measured on the API 35 emulator (ADR 012): the two-line clock ends at 65% of the height, the unlock icon starts at 86%
        val art = layout()
        assertTrue(art.rows.first().top >= 2992 * 0.66f)
        assertTrue(art.rows.last().top + art.rowHeight <= 2992 * 0.85f)
    }

    @Test fun layout_rowsRunTopToBottom_withTheBaselineInsideTheirRow() {
        val art = layout()
        assertEquals(listOf(0, 1, 2, 3, 4), art.rows.sortedBy { it.top }.map { art.rows.indexOf(it) })
        assertTrue(art.rows.all { it.baseline > it.top && it.baseline < it.top + art.rowHeight })
    }

    @Test fun layout_aLongPrompt_shrinksTheTextInsteadOfRunningOffTheScreen() {
        val long = LockScreenArt.lines("x".repeat(PromptFormat.MAX_LENGTH))
        val shortArt = layout()
        val longArt = layout(text = long)
        assertTrue(longArt.textSize < shortArt.textSize)
        assertTrue(longArt.rows.all { it.right <= 1344 })
    }

    @Test fun layout_aLandscapeSizedPicture_keepsTheBlockInTheLowerArea() {
        val art = layout(width = 2992, height = 1344)
        assertTrue(art.rows.first().top >= 1344 * 0.66f)
        assertTrue(art.rows.last().top + art.rowHeight <= 1344 * 0.85f)
        assertTrue(art.rows.all { it.right <= 2992 })
    }

    @Test fun layout_cursorRowIsOneColumnLongerThanItsText() {
        val art = layout()
        val cursorRow = art.rows.last()
        assertEquals(art.left + (cursorRow.line.text.length + 1) * art.advance, cursorRow.right, 0.01f)
        assertFalse(art.rows.first().line.cursor)
        assertEquals(art.left + art.rows.first().line.text.length * art.advance, art.rows.first().right, 0.01f)
    }
}
