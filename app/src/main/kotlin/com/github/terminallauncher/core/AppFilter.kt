package com.github.terminallauncher.core

/** The `app <x>` / `ls <x>` filter: apps whose normalized label or package name contains the normalized text. */
object AppFilter {
    /** Matches in alphabetical order, as the full list is shown; profile marks stay in the labels. */
    fun filter(apps: List<AppEntry>, text: String?): List<AppEntry> {
        val needle = text?.let(AppNames::normalize)
        val matching = if (needle == null) apps else apps.filter { contains(it, needle) }
        return matching.sortedBy { it.label.lowercase() }
    }

    // A filter of only separators normalizes to "" and would match every app: it matches none
    private fun contains(app: AppEntry, needle: String): Boolean =
        needle.isNotEmpty() && (needle in AppNames.normalize(app.label) || needle in AppNames.normalize(app.packageName))
}

/** The numbered rows of `app`/`ls` and the `apri <n>` that reads the same numbers (decision D11). */
object AppList {
    const val GUIDE = "tocca un'app per aprirla, o scrivi apri <n>"
    private const val NO_APPS = "nessuna app nella lista"
    private val WHITESPACE = Regex("\\s+")

    /** The numbers are those of the full list, so a filtered `ls` and `apri <n>` agree (R7). */
    fun rows(all: List<AppEntry>, filter: String?): List<TerminalLine> {
        val full = AppFilter.filter(all, null)
        // Built once per list: a lookup per row would be quadratic on a phone with hundreds of apps
        val positions = full.withIndex().associate { (index, app) -> app to index + 1 }
        val nameCounts = full.groupingBy { AppNames.normalize(it.label) }.eachCount()
        val items = AppFilter.filter(all, filter).map { app ->
            val number = positions.getValue(app)
            NumberedRows.Item(app.label, action(app, number, nameCounts), number, app.ref)
        }
        return NumberedRows.format(listOf(NumberedRows.Group(null, items)), GUIDE)
    }

    /** `apri <label>` opens at once; a label that names no single app (same name twice, no letters) falls back to the number. */
    private fun action(app: AppEntry, number: Int, nameCounts: Map<String, Int>): LineAction {
        val key = AppNames.normalize(app.label)
        val unique = key.isNotEmpty() && nameCounts[key] == 1
        return LineAction("${CommandNames.OPEN} ${if (unique) app.label else number}", runsAtOnce = true, label = app.label)
    }

    /** The number of a line shaped `apri <digits>`, 0 when it does not fit an Int; null for any other line. */
    fun numberOf(line: String): Int? {
        val words = line.trim().split(WHITESPACE)
        if (words.size != 2 || words[0].lowercase() != CommandNames.OPEN) return null
        if (words[1].isEmpty() || !words[1].all { it in '0'..'9' }) return null
        return words[1].toIntOrNull() ?: 0
    }

    fun byNumber(all: List<AppEntry>, number: Int): AppEntry? = AppFilter.filter(all, null).getOrNull(number - 1)

    fun outOfRange(all: List<AppEntry>): String {
        val size = AppFilter.filter(all, null).size
        return if (size == 0) NO_APPS else "numero fuori lista: scegli da 1 a $size"
    }
}
