package com.github.terminallauncher.core

/** One normalized line and how many times it was run. */
data class UsageEntry(val line: String, val count: Int)

/**
 * How often each line ran, for `fav`. A line is counted whole (`whatsapp kasia` is one entry, not two words) after
 * lower-casing and compressing spaces. [entries] runs from the least to the most recently run, so a tie in the
 * count goes to the newer line. Immutable: [record] returns a new counter.
 */
class UsageCounter(val entries: List<UsageEntry> = emptyList()) {

    fun record(line: String): UsageCounter {
        val key = normalize(line)
        if (!isCounted(key)) return this
        val previous = entries.firstOrNull { it.line == key }
        val moved = entries.filterNot { it.line == key } + UsageEntry(key, (previous?.count ?: 0) + 1)
        return UsageCounter(if (moved.size > MAX_ENTRIES) withoutLeastUsed(moved) else moved)
    }

    /** The [limit] most run lines; the most recent first among equals. */
    fun top(limit: Int): List<UsageEntry> = entries.asReversed().sortedByDescending { it.count }.take(limit)

    /** Drops the least used entry, the oldest among equals, never the line just recorded (the last one). */
    private fun withoutLeastUsed(all: List<UsageEntry>): List<UsageEntry> {
        val others = all.dropLast(1)
        val victim = others.minByOrNull { it.count } ?: return all
        return others.toMutableList().also { it.remove(victim) } + all.last()
    }

    private fun isCounted(key: String): Boolean = when (CommandParser.parse(key)) {
        Command.Empty, Command.History, Command.ClearHistory, Command.Favorites, is Command.Unknown -> false
        else -> !HistoryCodec.holdsPassword(key)
    }

    companion object {
        const val MAX_ENTRIES = 200
        private val SPACES = Regex("\\s+")

        fun normalize(line: String): String = line.trim().lowercase().replace(SPACES, " ")
    }
}
