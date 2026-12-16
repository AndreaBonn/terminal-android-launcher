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

/** Colors of the terminal; phase 2 replaces the default with the selectable themes. */
data class TerminalColors(val background: Color, val text: Color, val accent: Color, val error: Color)

private val DEFAULT_COLORS = TerminalColors(
    background = Color(0xFF0F1411),
    text = Color(0xFFB8F5C8),
    accent = Color(0xFF4ADE80),
    error = Color(0xFFFF8A80),
)

val TerminalPalette = staticCompositionLocalOf { DEFAULT_COLORS }

private val TERMINAL_FONT_SIZE = 15.sp

/** JetBrains Mono 2.304 (SIL OFL 1.1), bundled so the terminal looks the same on every phone. */
val TerminalFont = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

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
