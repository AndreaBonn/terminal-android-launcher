package com.github.terminallauncher.core

import org.json.JSONArray
import org.json.JSONException

/** Where the submitted lines are kept between starts (platform/HistoryRepository writes history.json). */
interface HistoryStore {
    fun load(): List<String>

    /** False when [entries] could not be written: the history still works in memory. */
    fun save(entries: List<String>): Boolean

    /** No storage: the history lives as long as the process, as before history.json. */
    object None : HistoryStore {
        override fun load(): List<String> = emptyList()
        override fun save(entries: List<String>): Boolean = true
    }
}

/**
 * JSON array of the last [History.MAX_ENTRIES] lines, oldest first. A line holding a URI with a password, in any
 * command or none, is never written: the launcher stores no credential (assets/plan.md, fase 3).
 */
object HistoryCodec {
    const val FILE_NAME = "history.json"

    // `nome=uri` and quoted URIs are split too, so the URI is a word of its own
    private val WORD_SEPARATORS = Regex("[\\s=\"']+")

    fun encode(entries: List<String>): String = JSONArray(entries.filterNot(::holdsPassword)).toString()

    /** Invalid JSON, or JSON that is not an array of strings, throws IllegalArgumentException. */
    fun decode(text: String): List<String> = try {
        val array = JSONArray(text)
        (0 until array.length()).map { array.getString(it) }.filter { it.isNotBlank() }.takeLast(History.MAX_ENTRIES)
    } catch (error: JSONException) {
        throw IllegalArgumentException("history is not a JSON array of strings", error)
    }

    private fun holdsPassword(line: String): Boolean = line.split(WORD_SEPARATORS).any(AliasBook::isLinkWithPassword)
}
