package com.github.terminallauncher.core

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** A color in OKLCH (lightness 0-1, chroma, hue in degrees), converted to sRGB ARGB for drawing. */
data class Oklch(val lightness: Double, val chroma: Double, val hue: Double) {
    fun toArgb(): Int {
        val radians = Math.toRadians(hue)
        val a = chroma * cos(radians)
        val b = chroma * sin(radians)
        val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        val red = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val green = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val blue = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        return OPAQUE or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
    }

    private fun channel(linear: Double): Int {
        val clamped = linear.coerceIn(0.0, 1.0)
        val encoded = if (clamped <= 0.0031308) 12.92 * clamped else 1.055 * clamped.pow(1 / 2.4) - 0.055
        return (encoded * MAX_CHANNEL).roundToInt()
    }

    private companion object {
        const val OPAQUE = 0xFF shl 24
        const val MAX_CHANNEL = 255
    }
}

/** WCAG 2.x contrast ratio between two opaque ARGB colors. */
object Contrast {
    fun ratio(first: Int, second: Int): Double {
        val (light, dark) = listOf(luminance(first), luminance(second)).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun luminance(argb: Int): Double =
        0.2126 * linear(argb shr 16) + 0.7152 * linear(argb shr 8) + 0.0722 * linear(argb)

    private fun linear(channel: Int): Double {
        val value = (channel and 0xFF) / 255.0
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }

}

data class Theme(val name: String, val background: Int, val text: Int, val accent: Int, val error: Int)

/**
 * Terminal themes. Backgrounds are near-black with a little chroma of the theme's hue, never pure #000;
 * contrast is checked by ThemesTest (text >= 7:1, accent and error >= 4.5:1).
 */
object Themes {
    // Declared before the themes: object properties initialize top to bottom
    private const val BACKGROUND_LIGHTNESS = 0.17
    private const val BACKGROUND_CHROMA = 0.012
    private const val TEXT_LIGHTNESS = 0.9
    private val ERROR = Oklch(0.74, 0.15, 25.0)

    val VERDE = theme("verde", hue = 150.0, textChroma = 0.12, accent = Oklch(0.82, 0.19, 145.0))
    val AMBRA = theme("ambra", hue = 75.0, textChroma = 0.12, accent = Oklch(0.82, 0.16, 70.0))
    val MONO = theme("mono", hue = 250.0, textChroma = 0.005, accent = Oklch(0.82, 0.01, 250.0))
    val ALL = listOf(VERDE, AMBRA, MONO)
    val DEFAULT = VERDE

    fun byName(name: String): Theme? = ALL.firstOrNull { it.name == name.lowercase() }

    private fun theme(name: String, hue: Double, textChroma: Double, accent: Oklch) = Theme(
        name = name,
        background = Oklch(BACKGROUND_LIGHTNESS, BACKGROUND_CHROMA, hue).toArgb(),
        text = Oklch(TEXT_LIGHTNESS, textChroma, hue).toArgb(),
        accent = accent.toArgb(),
        error = ERROR.toArgb(),
    )
}
