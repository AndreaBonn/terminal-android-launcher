package com.github.terminallauncher.core

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** A color in OKLCH (lightness 0-1, chroma, hue in degrees), converted to sRGB ARGB for drawing. */
data class Oklch(val lightness: Double, val chroma: Double, val hue: Double) {
    fun toArgb(): Int {
        val radians = Math.toRadians(hue)
        val lab = doubleArrayOf(lightness, chroma * cos(radians), chroma * sin(radians))
        val lms = ColorMath.multiply(ColorMath.OKLAB_TO_LMS, lab).map { it.pow(CUBE) }.toDoubleArray()
        val (red, green, blue) = ColorMath.multiply(ColorMath.LMS_TO_LINEAR_SRGB, lms).map(ColorMath::encodeChannel)
        return ColorMath.OPAQUE or (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or blue
    }

    private companion object {
        const val CUBE = 3
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8
    }
}

/**
 * OKLab matrices (Björn Ottosson, https://bottosson.github.io/posts/oklab/) and the sRGB transfer curve
 * (IEC 61966-2-1, as used by WCAG 2.x relative luminance).
 */
object ColorMath {
    const val OPAQUE = 0xFF shl 24
    private const val MAX_CHANNEL = 255
    private const val ENCODE_LINEAR_LIMIT = 0.0031308
    private const val DECODE_LINEAR_LIMIT = 0.04045
    private const val LINEAR_SLOPE = 12.92
    private const val CURVE_SCALE = 1.055
    private const val CURVE_OFFSET = 0.055
    private const val CURVE_GAMMA = 2.4

    val OKLAB_TO_LMS = arrayOf(
        doubleArrayOf(1.0, 0.3963377774, 0.2158037573),
        doubleArrayOf(1.0, -0.1055613458, -0.0638541728),
        doubleArrayOf(1.0, -0.0894841775, -1.2914855480),
    )
    val LMS_TO_LINEAR_SRGB = arrayOf(
        doubleArrayOf(4.0767416621, -3.3077115913, 0.2309699292),
        doubleArrayOf(-1.2684380046, 2.6097574011, -0.3413193965),
        doubleArrayOf(-0.0041960863, -0.7034186147, 1.7076147010),
    )

    fun multiply(matrix: Array<DoubleArray>, vector: DoubleArray): List<Double> =
        matrix.map { row -> row.indices.sumOf { row[it] * vector[it] } }

    /** Linear light 0-1 to an 8-bit sRGB channel, clamping colors outside the sRGB gamut. */
    fun encodeChannel(linear: Double): Int {
        val value = linear.coerceIn(0.0, 1.0)
        val encoded = if (value <= ENCODE_LINEAR_LIMIT) {
            LINEAR_SLOPE * value
        } else {
            CURVE_SCALE * value.pow(1 / CURVE_GAMMA) - CURVE_OFFSET
        }
        return (encoded * MAX_CHANNEL).roundToInt()
    }

    /** An 8-bit sRGB channel to linear light 0-1. */
    fun decodeChannel(channel: Int): Double {
        val value = (channel and MAX_CHANNEL) / MAX_CHANNEL.toDouble()
        return if (value <= DECODE_LINEAR_LIMIT) value / LINEAR_SLOPE else ((value + CURVE_OFFSET) / CURVE_SCALE).pow(CURVE_GAMMA)
    }
}

/** WCAG 2.x contrast ratio between two opaque ARGB colors. */
object Contrast {
    private const val FLARE = 0.05
    private const val RED_WEIGHT = 0.2126
    private const val GREEN_WEIGHT = 0.7152
    private const val BLUE_WEIGHT = 0.0722

    fun ratio(first: Int, second: Int): Double {
        val (light, dark) = listOf(luminance(first), luminance(second)).sortedDescending()
        return (light + FLARE) / (dark + FLARE)
    }

    private fun luminance(argb: Int): Double = RED_WEIGHT * ColorMath.decodeChannel(argb shr 16) +
        GREEN_WEIGHT * ColorMath.decodeChannel(argb shr 8) + BLUE_WEIGHT * ColorMath.decodeChannel(argb)
}

/** [hint] is the dimmed text of the completion shown after the cursor. */
data class Theme(val name: String, val background: Int, val text: Int, val accent: Int, val error: Int, val hint: Int)

/**
 * Terminal themes. Backgrounds are near-black with a little chroma of the theme's hue, never pure #000;
 * contrast is checked by ThemesTest (text >= 7:1, accent, error and hint >= 4.5:1).
 */
object Themes {
    // Declared before the themes: object properties initialize top to bottom
    private const val BACKGROUND_LIGHTNESS = 0.17
    private const val BACKGROUND_CHROMA = 0.012
    private const val TEXT_LIGHTNESS = 0.9
    private const val HINT_LIGHTNESS = 0.66
    private val ERROR = Oklch(0.74, 0.15, 25.0)

    private const val ACCENT_LIGHTNESS = 0.82

    val VERDE = theme("verde", hue = 150.0, textChroma = 0.12, accent = Oklch(ACCENT_LIGHTNESS, 0.19, 145.0))
    val AMBRA = theme("ambra", hue = 75.0, textChroma = 0.12, accent = Oklch(ACCENT_LIGHTNESS, 0.16, 70.0))
    val MONO = theme("mono", hue = 250.0, textChroma = 0.005, accent = Oklch(ACCENT_LIGHTNESS, 0.01, 250.0))
    val ALL = listOf(VERDE, AMBRA, MONO)
    val DEFAULT = VERDE

    fun byName(name: String): Theme? = ALL.firstOrNull { it.name == name.lowercase() }

    private fun theme(name: String, hue: Double, textChroma: Double, accent: Oklch) = Theme(
        name = name,
        background = Oklch(BACKGROUND_LIGHTNESS, BACKGROUND_CHROMA, hue).toArgb(),
        text = Oklch(TEXT_LIGHTNESS, textChroma, hue).toArgb(),
        accent = accent.toArgb(),
        error = ERROR.toArgb(),
        hint = Oklch(HINT_LIGHTNESS, textChroma, hue).toArgb(),
    )
}

/** The menu of a bare `tema`: a row per theme, the current one marked; a tap fills the prompt, it never switches. */
internal object ThemeMenu {
    private const val CURRENT = "(attuale)"

    fun lines(current: String): List<TerminalLine> = CommandMenu.lines(CommandTable.theme) { source ->
        if (source == ValueSource.THEMES) Themes.ALL.map { MenuValue(it.name, CURRENT.takeIf { _ -> it.name == current }) } else emptyList()
    }
}
