package com.github.terminallauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.github.terminallauncher.R
import androidx.compose.ui.unit.sp
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Theme
import com.github.terminallauncher.core.Themes

/** Colors of the terminal, provided by TerminalScreen from the `tema` setting. */
data class TerminalColors(val background: Color, val text: Color, val accent: Color, val error: Color, val hint: Color)

/** Compose colors of a core theme (ARGB ints computed from OKLCH in core/Themes.kt). */
fun colorsOf(theme: Theme) = TerminalColors(
    background = Color(theme.background),
    text = Color(theme.text),
    accent = Color(theme.accent),
    error = Color(theme.error),
    hint = Color(theme.hint),
)

val TerminalPalette = staticCompositionLocalOf { colorsOf(Themes.DEFAULT) }

private val TERMINAL_FONT_SIZE = 15.sp

/** JetBrains Mono 2.304 (SIL OFL 1.1), bundled so the terminal looks the same on every phone. */
val TerminalFont = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

/**
 * Six app glyphs and the microphone from JetBrains Mono Nerd Font Mono (Font Awesome 6.5.1, CC BY 4.0), one text cell
 * wide. Used per glyph (notification band, voice button): a family does not fall back from one of its fonts to another.
 */
val IconFont = FontFamily(Font(R.font.nerd_icons_subset, FontWeight.Normal))

@Composable
fun inputStyle() = TextStyle(fontFamily = TerminalFont, fontSize = TERMINAL_FONT_SIZE, color = TerminalPalette.current.text)

@Composable
fun promptStyle() = inputStyle().copy(color = TerminalPalette.current.accent)

@Composable
fun lineStyle(kind: LineKind): TextStyle = when (kind) {
    LineKind.ECHO -> inputStyle().copy(color = TerminalPalette.current.accent)
    LineKind.OUTPUT -> inputStyle()
    LineKind.ERROR -> inputStyle().copy(color = TerminalPalette.current.error)
}
