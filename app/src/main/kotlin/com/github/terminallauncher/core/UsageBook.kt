package com.github.terminallauncher.core

/** Where the usage counts are kept between starts (platform/UsageRepository writes usage.json). */
interface UsageStore {
    fun load(): List<UsageEntry>

    /** False when [entries] could not be written: the counts still work in memory. */
    fun save(entries: List<UsageEntry>): Boolean

    /** Writes [entries] without making the caller wait (a line was counted, nobody needs the outcome). */
    fun saveInBackground(entries: List<UsageEntry>) {
        save(entries)
    }

    object None : UsageStore {
        override fun load(): List<UsageEntry> = emptyList()
        override fun save(entries: List<UsageEntry>): Boolean = true
    }
}

/** The counter plus its file: every counted line is written, `cronologia pulisci` empties both. */
class UsageBook(private val store: UsageStore = UsageStore.None) {
    private var counter = UsageCounter(store.load())

    /** Counts [line] when it counts; the file is written off the main thread; a failed write is logged by FileStore and the counts go on in memory. */
    fun record(line: String) {
        val updated = counter.record(line)
        if (updated === counter) return
        counter = updated
        store.saveInBackground(counter.entries)
    }

    fun top(limit: Int): List<UsageEntry> = counter.top(limit)

    /** Forgets everything; false when usage.json could not be emptied. */
    fun clear(): Boolean {
        counter = UsageCounter()
        return store.save(emptyList())
    }
}
