package com.github.terminallauncher.core

/**
 * The submitted lines and whether each one failed the last time it ran. Up and Down walk every line, so a typo
 * can be fixed; the chips of the empty prompt and history.json keep only lines that worked, so a failed line
 * is never one tap away and does not come back after a restart.
 */
class CommandMemory(private val store: HistoryStore) {
    var history = History(store.load())
        private set
    private var failed: Set<String> = emptySet()
    private var saved: List<String> = history.entries

    /** Every line, oldest first, the one being run included. */
    val entries: List<String> get() = history.entries

    /** Adds [line] before it runs; [settle] records how it went. */
    fun add(line: String) {
        history = history.add(line)
    }

    /** Records whether [line] failed and writes the lines that worked, when they changed. */
    fun settle(line: String, hasFailed: Boolean) {
        val key = line.trim()
        failed = if (hasFailed) failed + key else failed - key
        val worked = entries.filterNot { it in failed }
        // An empty line or a repeat leaves them as they were: no need to rewrite the file on every Enter
        if (worked == saved) return
        saved = worked
        // A failed write is logged by FileStore; the history keeps working in memory, so nothing is printed
        store.save(worked)
    }

    /** Forgets everything; false when history.json could not be emptied. */
    fun clear(): Boolean {
        history = History()
        failed = emptySet()
        saved = emptyList()
        return store.save(emptyList())
    }

    /** The most recent distinct lines that worked, newest first. */
    fun recent(limit: Int): List<String> = entries.asReversed().distinct().filterNot { it in failed }.take(limit)

    fun up(): String? = move(history.up())

    fun down(): String? = move(history.down())

    private fun move(moved: History): String? {
        history = moved
        return moved.current
    }
}
