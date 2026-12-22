package com.github.terminallauncher.core

import java.text.Normalizer

/** The host part of the prompt: the device name made safe to draw, `android` when nothing usable is left. */
object HostName {
    const val FALLBACK = "android"
    private const val MAX_LENGTH = 20
    private val NOT_HOST_CHARS = Regex("[^a-z0-9-]")
    private val DASH_RUNS = Regex("-{2,}")

    /** Lowercase, accents dropped, spaces and underscores to `-`, only `[a-z0-9-]`, at most 20 characters. */
    fun normalize(raw: String?): String {
        val plain = Accents.strip(raw.orEmpty()).lowercase()
            .replace(Regex("[\\s_]+"), "-")
            .replace(NOT_HOST_CHARS, "")
            .replace(DASH_RUNS, "-")
        return plain.trim('-').take(MAX_LENGTH).trim('-').ifEmpty { FALLBACK }
    }
}

internal object Accents {
    private val MARKS = Regex("\\p{Mn}+")

    fun strip(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "")
}
