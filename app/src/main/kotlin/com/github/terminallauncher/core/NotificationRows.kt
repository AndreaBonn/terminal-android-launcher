package com.github.terminallauncher.core

/** What the listener reads from one active notification: no message text, ever (I7). */
data class NotificationFact(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val conversationTitle: String?,
    val messageCount: Int,
    val number: Int,
    val isGroupSummary: Boolean,
    val isOngoing: Boolean,
    val category: String?,
    val isConversation: Boolean,
    val postTime: Long,
    val profile: Int,
    /** The app is on the list of Q15 or is the default SMS app: its notifications show even when they are no conversation. */
    val isAllowlisted: Boolean = false,
)

/**
 * One line of the band: [keys] are the notifications it stands for, empty for the `+N altre` line. [text] is plain
 * terminal text (two-letter code, used by `notifiche` and `rm alert`); [display] is what the band draws, with the app's
 * glyph in a two-cell column in place of the code.
 */
data class NotificationRow(val text: String, val keys: List<String>, val description: String = text, val display: String = text)

/**
 * Turns the active notifications into the lines of the band under the status line (A17, A18): conversations and
 * missed calls only (Q12), one line per (app, conversation, profile), most recent first.
 */
object NotificationRows {
    const val MAX_ROWS = 4
    private const val MISSED_CALL = "missed_call"
    private const val MISSED_CALL_LABEL = "⚠"
    private const val MISSED_CALL_NAME = "chiamata persa"
    private const val UNKNOWN_NAME = "sconosciuto"
    private const val ELLIPSIS = "…"
    private const val LABEL_LENGTH = 2
    private const val FALLBACK_LABEL = "--"
    private val APP_LABELS = mapOf(
        "com.whatsapp" to "wa", "com.whatsapp.w4b" to "wa",
        "org.telegram.messenger" to "tg", "org.telegram.messenger.web" to "tg",
        "org.thoughtcrime.securesms" to "sg",
        "com.google.android.apps.messaging" to "sm",
        "com.google.android.gm" to "gm",
    )

    private val EMOJI_TYPES = listOf(
        Character.SURROGATE, Character.OTHER_SYMBOL, Character.PRIVATE_USE, Character.NON_SPACING_MARK, Character.FORMAT, Character.ENCLOSING_MARK,
    ).map { it.toInt() }

    private data class Group(val label: String, val glyph: Char?, val name: String, val facts: List<NotificationFact>) {
        /** Only the summary of an allowlisted app's mails: the title of a summary says nothing the count does not. */
        val summaryOnly get() = facts.all { it.isGroupSummary }
    }

    /** Q15 plus the default SMS app, [defaultSmsPackage] being read by the platform at every update. */
    fun isAllowlisted(packageName: String, defaultSmsPackage: String?): Boolean =
        packageName in ALLOWLIST || packageName == defaultSmsPackage

    private val ALLOWLIST: Set<String> =
        (MessagingApp.entries.map { it.packageName } + MailApp.entries.map { it.packageName } + WorkApp.entries.map { it.packageName }).toSet()

    fun build(facts: List<NotificationFact>, columns: Int, maxRows: Int = MAX_ROWS): List<NotificationRow> {
        val groups = shown(facts)
            .groupBy { Triple(it.packageName, conversationName(it), it.profile) }
            .map { (_, members) -> Group(label(members.first()), glyph(members.first()), conversationName(members.first()), members) }
            .sortedByDescending { group -> group.facts.maxOf { it.postTime } }
        val rows = groups.take(maxRows).map { row(it, columns) }
        val hidden = groups.size - rows.size
        return if (hidden > 0) rows + NotificationRow("+$hidden altre", emptyList()) else rows
    }

    /**
     * Conversations, missed calls and the allowlisted apps (Q12, Q15). A group summary adds no row, unless it is all
     * an allowlisted app's non-conversation notifications have: then it stands for them with its number (A18). A summary
     * with no number is an orphan the system has not cleared yet, and says nothing.
     */
    private fun shown(facts: List<NotificationFact>): List<NotificationFact> {
        val candidates = facts.filter { !it.isOngoing && (it.isConversation || it.category == MISSED_CALL || it.isAllowlisted) }
        val withOwnRows = candidates.filter { !it.isGroupSummary }.map { it.packageName to it.profile }.toSet()
        return candidates.filter {
            !it.isGroupSummary || (it.isAllowlisted && !it.isConversation && it.number > 0 && (it.packageName to it.profile) !in withOwnRows)
        }
    }

    private fun conversationName(fact: NotificationFact): String {
        val raw = fact.conversationTitle?.takeIf { it.isNotBlank() } ?: fact.title
        val clean = raw.filter { !isSymbolOrSurrogate(it) }.trim()
        return clean.ifEmpty { UNKNOWN_NAME }
    }

    /** Symbols, surrogates, private use (the band's icons) and the invisible parts of an emoji sequence (variation selector, joiner, keycap). */
    private fun isSymbolOrSurrogate(char: Char) = Character.getType(char) in EMOJI_TYPES

    private fun label(fact: NotificationFact): String = when {
        fact.category == MISSED_CALL -> MISSED_CALL_LABEL
        else -> APP_LABELS[fact.packageName] ?: asciiPrefix(fact.appLabel)
    }

    /** Missed calls keep their `⚠`, which JetBrains Mono has; the other apps get the Nerd Font glyph when the table has one. */
    private fun glyph(fact: NotificationFact): Char? = if (fact.category == MISSED_CALL) null else AppGlyphs.of(fact.packageName)

    private fun asciiPrefix(appLabel: String): String {
        val letters = java.text.Normalizer.normalize(appLabel, java.text.Normalizer.Form.NFD)
            .filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }
        return letters.take(LABEL_LENGTH).lowercase().ifEmpty { FALLBACK_LABEL }
    }

    private fun fit(name: String, room: Int) = if (name.length > room && room > 1) name.take(room - 1) + ELLIPSIS else name

    private fun row(group: Group, columns: Int): NotificationRow {
        val count = group.facts.sumOf { maxOf(it.number, it.messageCount, 1) }
        val prefix = group.label + " "
        val suffix = if (count > 1) " ($count)" else ""
        val text = if (group.summaryOnly) group.label + suffix else prefix + fit(group.name, columns - prefix.length - suffix.length) + suffix
        // A one-character icon is padded to the two cells of a code, so the names stay in one column
        val icon = (group.glyph?.toString() ?: group.label).padEnd(LABEL_LENGTH)
        val display = if (group.summaryOnly) (group.glyph?.toString() ?: group.label) + suffix
        else "$icon " + fit(group.name, columns - (LABEL_LENGTH + 1) - suffix.length) + suffix
        val app = if (group.label == MISSED_CALL_LABEL) MISSED_CALL_NAME else group.facts.first().appLabel
        val newestFirst = group.facts.sortedByDescending { it.postTime }
        return NotificationRow(text, newestFirst.map { it.key }, "$app ${group.name}$suffix", display)
    }
}
