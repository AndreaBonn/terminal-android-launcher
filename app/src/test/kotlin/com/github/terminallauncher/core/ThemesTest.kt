package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemesTest {
    @Test
    fun everyTheme_textOnBackground_isAtLeast7to1() {
        Themes.ALL.forEach { theme ->
            val ratio = Contrast.ratio(theme.text, theme.background)
            assertTrue("${theme.name} text $ratio", ratio >= 7.0)
        }
    }

    @Test
    fun everyTheme_errorAndAccentOnBackground_areAtLeast4_5to1() {
        Themes.ALL.forEach { theme ->
            assertTrue("${theme.name} error", Contrast.ratio(theme.error, theme.background) >= 4.5)
            assertTrue("${theme.name} accent", Contrast.ratio(theme.accent, theme.background) >= 4.5)
        }
    }

    @Test
    fun everyTheme_backgroundIsNotPureBlack() {
        Themes.ALL.forEach { assertNotEquals(theme(it.name).name, PURE_BLACK, it.background) }
    }

    @Test
    fun names_areVerdeAmbraMono() {
        assertEquals(listOf("verde", "ambra", "mono"), Themes.ALL.map { it.name })
        assertEquals("ambra", Themes.byName("AMBRA")?.name)
    }

    @Test
    fun contrast_blackOnWhite_is21() {
        assertEquals(21.0, Contrast.ratio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
    }

    @Test
    fun oklch_whiteAndBlack_mapToSrgbExtremes() {
        assertEquals(0xFFFFFFFF.toInt(), Oklch(1.0, 0.0, 0.0).toArgb())
        assertEquals(0xFF000000.toInt(), Oklch(0.0, 0.0, 0.0).toArgb())
    }

    private fun theme(name: String) = Themes.byName(name)!!

    private companion object {
        const val PURE_BLACK = 0xFF000000.toInt()
    }
}
