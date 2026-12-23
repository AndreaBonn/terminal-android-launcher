package com.github.terminallauncher.ui

import com.github.terminallauncher.core.AppGlyphs
import com.github.terminallauncher.core.VoicePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MicLabelTest {
    @Test
    fun idle_showsTheMicrophoneIcon_fiveCellsWide() {
        assertEquals("[ ${AppGlyphs.MICROPHONE} ]", micLabel(VoicePhase.IDLE))
        assertEquals(micLabel(VoicePhase.IDLE), micLabel(VoicePhase.ASKING_PERMISSION))
    }

    @Test
    fun microphoneIcon_isDrawnWithTheIconFont() {
        assertTrue(AppGlyphs.isGlyph(AppGlyphs.MICROPHONE))
        assertTrue(AppGlyphs.MICROPHONE in AppGlyphs.ALL)
    }

    @Test
    fun busyPhases_keepTheirWords() {
        assertEquals("[REC]", micLabel(VoicePhase.LISTENING))
        assertEquals("[...]", micLabel(VoicePhase.RECOGNIZING))
    }
}
