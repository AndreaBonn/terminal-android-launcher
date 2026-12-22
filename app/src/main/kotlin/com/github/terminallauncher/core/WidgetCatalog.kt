package com.github.terminallauncher.core

/** A provider in the numbered list: [number] is its 1-based position in the full sorted list, [name] what to type. */
data class CatalogEntry(val number: Int, val provider: WidgetProvider, val name: String) {
    /** [name] with its app when the app is not already the name: "Meteo (Google)"; for rows outside the grouped list. */
    val fullName: String
        get() = provider.appLabel.let { app -> if (app.isBlank() || app.equals(name, ignoreCase = true)) name else "$name ($app)" }
}

/** The entries of one app, in list order. */
data class CatalogGroup(val appLabel: String, val entries: List<CatalogEntry>)

/**
 * The widget list the user sees: providers sorted by (app, label, size) and numbered 1..N. The numbering is
 * recomputed from the providers given each time, so a number is only valid for the list it was read from.
 * A label shows its size only when the same app ships two widgets with that label.
 */
class WidgetCatalog(providers: List<WidgetProvider>) {
    val entries: List<CatalogEntry> = build(providers)

    fun groups(): List<CatalogGroup> =
        entries.groupBy { it.provider.appLabel }.map { (app, items) -> CatalogGroup(app, items) }

    fun byNumber(number: Int): CatalogEntry? = entries.getOrNull(number - 1)

    /** Entries whose label matches [query] (case and accents ignored), best first, keeping full-list numbers. */
    fun search(query: String): List<CatalogEntry> {
        val needle = AppNames.normalize(query)
        if (needle.isEmpty()) return emptyList()
        return entries.mapNotNull { entry -> rankOf(needle, entry)?.let { entry to it } }
            .sortedWith(compareBy({ it.second }, { it.first.number }))
            .map { it.first }
    }

    private fun rankOf(needle: String, entry: CatalogEntry): MatchRank? {
        val label = AppNames.normalize(entry.provider.label)
        return when {
            label == needle -> MatchRank.EXACT
            label.startsWith(needle) -> MatchRank.PREFIX
            AppNames.words(entry.provider.label).any { it.startsWith(needle) } -> MatchRank.WORD_PREFIX
            else -> null
        }
    }

    private companion object {
        val order = compareBy<WidgetProvider>(
            { it.appLabel.lowercase() }, { it.appLabel }, { it.label.lowercase() }, { it.label },
            { cellCount(it.cells, 0) }, { cellCount(it.cells, 1) },
        )

        /** Width (0) or height (1) of "4x2" as a number, so 2x2 sorts before 10x2. */
        fun cellCount(cells: String, index: Int): Int = cells.split('x').getOrNull(index)?.toIntOrNull() ?: 0

        fun build(providers: List<WidgetProvider>): List<CatalogEntry> {
            val sorted = providers.sortedWith(order)
            val duplicated = sorted.groupingBy { it.appLabel to it.label }.eachCount().filterValues { it > 1 }.keys
            return sorted.mapIndexed { index, provider ->
                val sized = (provider.appLabel to provider.label) in duplicated && provider.cells.isNotEmpty()
                CatalogEntry(index + 1, provider, if (sized) "${provider.label} ${provider.cells}" else provider.label)
            }
        }
    }
}
