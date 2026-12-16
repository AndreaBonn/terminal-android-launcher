package com.github.terminallauncher.core

/** How a query matched an app, best first: the enum order is the ranking. */
enum class MatchRank { EXACT, PREFIX, WORD_PREFIX, SUBSEQUENCE, FUZZY }

data class AppMatch(val entry: AppEntry, val rank: MatchRank)

/**
 * Ranks apps against a typed name: exact > prefix > word prefix > subsequence > fuzzy, where fuzzy is an edit
 * distance <= 2 from the label or one of its words, or <= 1 from the label's start ("calc" finds "Calendario").
 * Label and package name are both searched; ties go to the main profile, then alphabetical order.
 */
object AppMatcher {
    private const val MAX_EDIT_DISTANCE = 2
    private const val MAX_PREFIX_EDIT_DISTANCE = 1
    private const val MIN_FUZZY_LENGTH = 4
    private val MARKS = Regex("\\s*[\\[(][^\\])]*[\\])]")

    private val tieBreak = compareBy<AppMatch>({ it.rank }, { it.entry.profile }, { it.entry.label.lowercase() })

    fun match(query: String, apps: List<AppEntry>): List<AppMatch> {
        val needle = AppNames.normalize(query)
        if (needle.isEmpty()) return emptyList()
        return apps.mapNotNull { app -> rankOf(needle, app)?.let { AppMatch(app, it) } }.sortedWith(tieBreak)
    }

    /** The [limit] apps whose normalized label is nearest to [query] by edit distance, for "did you mean". */
    fun closest(query: String, apps: List<AppEntry>, limit: Int): List<AppEntry> {
        val needle = AppNames.normalize(query)
        return apps.sortedBy { AppNames.editDistance(needle, AppNames.normalize(it.label)) }.take(limit)
    }

    private fun rankOf(needle: String, app: AppEntry): MatchRank? {
        val label = AppNames.normalize(app.label)
        val words = AppNames.words(app.label) + AppNames.words(app.packageName)
        // Marks like [lavoro] or (info) name the profile: they pick an exact app but must not make loose matches
        val bare = app.label.replace(MARKS, "")
        val bareLabel = AppNames.normalize(bare)
        return when {
            label == needle -> MatchRank.EXACT
            label.startsWith(needle) -> MatchRank.PREFIX
            words.any { it.startsWith(needle) } -> MatchRank.WORD_PREFIX
            isSubsequence(needle, bareLabel) -> MatchRank.SUBSEQUENCE
            isNear(needle, listOf(bareLabel) + AppNames.words(bare)) -> MatchRank.FUZZY
            else -> null
        }
    }

    private fun isSubsequence(needle: String, text: String): Boolean {
        var next = 0
        for (char in text) {
            if (next < needle.length && char == needle[next]) next++
        }
        return next == needle.length
    }

    private fun isNear(needle: String, candidates: List<String>): Boolean {
        if (needle.length < MIN_FUZZY_LENGTH) return false
        val label = candidates.first()
        return candidates.any { AppNames.editDistance(needle, it) <= MAX_EDIT_DISTANCE } ||
            AppNames.editDistance(needle, label.take(needle.length)) <= MAX_PREFIX_EDIT_DISTANCE
    }
}
