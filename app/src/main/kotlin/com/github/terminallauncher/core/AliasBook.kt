package com.github.terminallauncher.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Where an alias points: an app looked up by name when used, or a URI opened with ACTION_VIEW. */
sealed interface AliasTarget {
    data class App(val query: String) : AliasTarget
    data class Link(val uri: String) : AliasTarget
}

/** Why `alias nome=destinazione` was refused; each one has a message in Messages.aliasRejected. */
enum class AliasRejection {
    INVALID_NAME, COMMAND_NAME, SCRIPT_SCHEME, LOCAL_DATA_SCHEME, INTENT_SCHEME, PASSWORD_IN_URI, TOO_LONG,
}

sealed interface AliasResult {
    data class Added(val book: AliasBook) : AliasResult
    data class Rejected(val reason: AliasRejection) : AliasResult
}

/** Immutable set of aliases. Only the URI is stored, never a credential (A11, plan "Fuori scope"). */
data class AliasBook(val entries: Map<String, AliasTarget> = emptyMap()) {

    fun add(name: String, destination: String): AliasResult {
        val key = name.lowercase()
        if (!NAME.matches(key)) return AliasResult.Rejected(AliasRejection.INVALID_NAME)
        if (key in CommandNames.ALL) {
            return AliasResult.Rejected(AliasRejection.COMMAND_NAME)
        }
        val trimmed = destination.trim()
        rejectionOf(trimmed)?.let { return AliasResult.Rejected(it) }
        return AliasResult.Added(copy(entries = entries + (key to targetOf(trimmed))))
    }

    fun remove(name: String): AliasBook = copy(entries = entries - name.lowercase())

    companion object {
        /** Longer destinations would be saved, reloaded at every start and fail anyway in startActivity. */
        const val MAX_DESTINATION = 2_048

        /** The names among [names] that are also commands; the viewmodel only has the names, not the book. */
        /** Alias names saved before they became a command: the command now wins, the alias stays until removed. */
        fun shadowedBy(names: Iterable<String>): List<String> = names.filter { it in CommandNames.ALL }

        private val NAME = Regex("[a-z0-9_-]{1,20}")
        private val WHITESPACE = Regex("\\s")
        private val URI_AUTHORITY_END = charArrayOf('/', '?', '#')
        private val SCHEME = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):(.+)$")
        private val REJECTED = mapOf(
            "javascript" to AliasRejection.SCRIPT_SCHEME,
            "file" to AliasRejection.LOCAL_DATA_SCHEME,
            "content" to AliasRejection.LOCAL_DATA_SCHEME,
            "intent" to AliasRejection.INTENT_SCHEME,
        )

        /** An RFC 3986 scheme and no whitespace make a link ("Notes: work" is an app name). */
        private fun targetOf(destination: String): AliasTarget =
            if (SCHEME.matches(destination) && !WHITESPACE.containsMatchIn(destination)) {
                AliasTarget.Link(destination)
            } else {
                AliasTarget.App(destination)
            }

        /** Checked on every destination, link or not, so whitespace cannot smuggle a refused scheme in. */
        private fun rejectionOf(destination: String): AliasRejection? {
            if (destination.length > MAX_DESTINATION) return AliasRejection.TOO_LONG
            val match = SCHEME.find(destination) ?: return null
            REJECTED[match.groupValues[1].lowercase()]?.let { return it }
            return AliasRejection.PASSWORD_IN_URI.takeIf { hasPassword(match.groupValues[2]) }
        }

        /** True when [text] is a URI whose userinfo carries a password, whatever its scheme or length. */
        fun isLinkWithPassword(text: String): Boolean = SCHEME.find(text)?.let { hasPassword(it.groupValues[2]) } ?: false

        /**
         * True when the userinfo carries a password (RFC 3986 3.2.1). The slashes before the authority are
         * optional here: browsers normalize "https:user:pw@host" and "https:\\user:pw@host" to the same URL.
         */
        private fun hasPassword(rest: String): Boolean {
            val afterSlashes = rest.trimStart('/', '\\')
            // Browsers also end the authority at '\\', android.net.Uri does not. The browser reading is a prefix
            // of this one, so a password it finds is found here too: checking this reading covers both
            return userInfoHasPassword(afterSlashes, URI_AUTHORITY_END)
        }

        private fun userInfoHasPassword(text: String, ends: CharArray): Boolean {
            val end = text.indexOfAny(ends).takeIf { it >= 0 } ?: text.length
            return text.substring(0, end).substringBeforeLast('@', missingDelimiterValue = "").contains(':')
        }
    }
}

/** JSON codec of the alias book; invalid JSON throws IllegalArgumentException (FileStore sets the file aside). */
object AliasCodec {
    const val FILE_NAME = "aliases.json"
    private const val ALIASES = "aliases"
    private const val NAME = "name"
    private const val TYPE = "type"
    private const val TARGET = "target"
    private const val TYPE_APP = "app"
    private const val TYPE_LINK = "link"


    fun encode(book: AliasBook): String {
        val list = JSONArray()
        book.entries.forEach { (name, target) ->
            val (type, value) = when (target) {
                is AliasTarget.App -> TYPE_APP to target.query
                is AliasTarget.Link -> TYPE_LINK to target.uri
            }
            list.put(JSONObject().put(NAME, name).put(TYPE, type).put(TARGET, value))
        }
        return JSONObject().put(ALIASES, list).toString()
    }

    /**
     * Every entry goes through AliasBook.add again, so a hand-edited file cannot bring in a refused scheme or a
     * password (those entries are dropped); a missing or null field makes the whole file corrupt.
     */
    fun decode(text: String): AliasBook = try {
        val list = JSONObject(text).getJSONArray(ALIASES)
        (0 until list.length()).fold(AliasBook()) { book, index ->
            val json = list.getJSONObject(index)
            require(!json.isNull(NAME) && !json.isNull(TARGET)) { "alias $index has no name or target" }
            when (val result = book.add(json.getString(NAME), json.getString(TARGET))) {
                is AliasResult.Added -> result.book
                is AliasResult.Rejected -> book
            }
        }
    } catch (error: JSONException) {
        throw IllegalArgumentException("aliases are not valid JSON", error)
    }
}

/** Where the dispatcher reads and writes aliases (platform/AliasRepository persists them). */
interface AliasStore {
    val book: AliasBook
    /** Keeps [book] in memory; false when it could not also be written to storage. */
    fun save(book: AliasBook): Boolean
}
