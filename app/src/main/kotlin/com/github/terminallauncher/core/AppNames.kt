package com.github.terminallauncher.core

import java.text.Normalizer

/** Text normalization shared by matching and completion. */
object AppNames {
    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")

    /** Lowercase, accents removed, everything that is not a letter or digit dropped: "Caffè Latte" -> "caffelatte". */
    fun normalize(text: String): String = fold(text).replace(NON_ALPHANUMERIC, "")

    /** Normalized words: "com.android.dialer" -> [com, android, dialer]. */
    fun words(text: String): List<String> = fold(text).split(NON_ALPHANUMERIC).filter { it.isNotEmpty() }

    /** Levenshtein distance (insert, delete, substitute; each costs 1). */
    fun editDistance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val substitution = previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
            }
            previous = current
        }
        return previous[b.length]
    }

    private fun fold(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(COMBINING_MARKS, "")
}
