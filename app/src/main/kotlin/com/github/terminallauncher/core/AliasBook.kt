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
enum class AliasRejection { INVALID_NAME, COMMAND_NAME, SCRIPT_SCHEME, LOCAL_DATA_SCHEME, INTENT_SCHEME, PASSWORD_IN_URI }

sealed interface AliasResult {
    data class Added(val book: AliasBook) : AliasResult
    data class Rejected(val reason: AliasRejection) : AliasResult
}

/** Immutable set of aliases. Only the URI is stored, never a credential (A11, plan "Fuori scope"). */
data class AliasBook(val entries: Map<String, AliasTarget> = emptyMap()) {

    fun add(name: String, destination: String): AliasResult {
        val key = name.lowercase()
        if (!NAME.matches(key)) return AliasResult.Rejected(AliasRejection.INVALID_NAME)
        if (key in CommandNames.ALL || key in CommandNames.RESERVED) {
            return AliasResult.Rejected(AliasRejection.COMMAND_NAME)
        }
        val trimmed = destination.trim()
        rejectionOf(trimmed)?.let { return AliasResult.Rejected(it) }
        return AliasResult.Added(copy(entries = entries + (key to targetOf(trimmed))))
    }

    fun remove(name: String): AliasBook = copy(entries = entries - name.lowercase())

    private companion object {
        val NAME = Regex("[a-z0-9_-]{1,20}")
        val SCHEME = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):(.+)$")
        val REJECTED = mapOf(
            "javascript" to AliasRejection.SCRIPT_SCHEME,
            "file" to AliasRejection.LOCAL_DATA_SCHEME,
            "content" to AliasRejection.LOCAL_DATA_SCHEME,
            "intent" to AliasRejection.INTENT_SCHEME,
        )

        /** A destination with an RFC 3986 scheme is a link; anything else names an app. */
        fun targetOf(destination: String): AliasTarget =
            if (SCHEME.matches(destination)) AliasTarget.Link(destination) else AliasTarget.App(destination)

        fun rejectionOf(destination: String): AliasRejection? {
            val match = SCHEME.find(destination) ?: return null
            REJECTED[match.groupValues[1].lowercase()]?.let { return it }
            return AliasRejection.PASSWORD_IN_URI.takeIf { hasPassword(match.groupValues[2]) }
        }

        /** "//user:password@host..." carries a password in the userinfo part (RFC 3986 3.2.1). */
        fun hasPassword(rest: String): Boolean {
            if (!rest.startsWith("//")) return false
            val authority = rest.removePrefix("//").substringBefore('/').substringBefore('?')
            return authority.substringBeforeLast('@', missingDelimiterValue = "").contains(':')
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

    fun decode(text: String): AliasBook = try {
        val list = JSONObject(text).getJSONArray(ALIASES)
        AliasBook((0 until list.length()).associate { index -> entryOf(list.getJSONObject(index)) })
    } catch (error: JSONException) {
        throw IllegalArgumentException("aliases are not valid JSON", error)
    }

    private fun entryOf(json: JSONObject): Pair<String, AliasTarget> {
        val target = json.getString(TARGET)
        val value = if (json.getString(TYPE) == TYPE_LINK) AliasTarget.Link(target) else AliasTarget.App(target)
        return json.getString(NAME) to value
    }
}

/** Where the dispatcher reads and writes aliases (platform/AliasRepository persists them). */
interface AliasStore {
    val book: AliasBook
    /** Keeps [book] in memory; false when it could not also be written to storage. */
    fun save(book: AliasBook): Boolean
}
