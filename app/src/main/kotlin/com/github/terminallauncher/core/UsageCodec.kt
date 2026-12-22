package com.github.terminallauncher.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * JSON array of `{"line", "count"}`, least recently run first. A line holding a URI with a password is never
 * written, like in history.json: the launcher stores no credential.
 */
object UsageCodec {
    const val FILE_NAME = "usage.json"
    private const val LINE = "line"
    private const val COUNT = "count"

    fun encode(entries: List<UsageEntry>): String = JSONArray(
        entries.filterNot { HistoryCodec.holdsPassword(it.line) }
            .map { JSONObject().put(LINE, it.line).put(COUNT, it.count) },
    ).toString()

    /** Invalid JSON, or JSON that is not an array of such objects, throws IllegalArgumentException. */
    fun decode(text: String): List<UsageEntry> = try {
        val array = JSONArray(text)
        (0 until array.length()).map { array.getJSONObject(it) }
            .map { UsageEntry(it.getString(LINE), it.getInt(COUNT)) }
            .filter { it.line.isNotBlank() && it.count > 0 }
            .takeLast(UsageCounter.MAX_ENTRIES)
    } catch (error: JSONException) {
        throw IllegalArgumentException("usage is not a JSON array of {line, count}", error)
    }
}
