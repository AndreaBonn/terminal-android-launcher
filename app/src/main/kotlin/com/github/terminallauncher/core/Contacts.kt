package com.github.terminallauncher.core

/** An installed app a contact command opens: found by its package, labelled in messages. */
interface NamedApp {
    val label: String
    val packageName: String
}

/** Mail apps `gmail`, `protonmail` and `outlook` write to: ACTION_SENDTO mailto restricted to the package (docs/adr/006-contatti.md). */
enum class MailApp(val word: String, override val label: String, override val packageName: String) : NamedApp {
    GMAIL("gmail", "Gmail", "com.google.android.gm"),
    PROTONMAIL("protonmail", "Proton Mail", "ch.protonmail.android"),
    OUTLOOK("outlook", "Outlook", "com.microsoft.office.outlook"),
}

/** Work apps that have no way to open a chat by name: the command only opens the app. */
enum class WorkApp(val word: String, override val label: String, override val packageName: String) : NamedApp {
    SLACK("slack", "Slack", "com.Slack"),
    WEBEX("webex", "Webex", "com.cisco.webex.meetings"),
}

/**
 * A messaging app that publishes a data row for each contact it knows (assets/plan.md A20). The mimetypes are
 * a convention of the apps, not an API: they live here, in one table (docs/adr/006-contatti.md).
 */
enum class MessagingApp(val word: String, override val label: String, override val packageName: String, val mimetype: String) :
    NamedApp {
    WHATSAPP("whatsapp", "WhatsApp", "com.whatsapp", "vnd.android.cursor.item/vnd.com.whatsapp.profile"),
    TELEGRAM(
        "telegram", "Telegram", "org.telegram.messenger",
        "vnd.android.cursor.item/vnd.org.telegram.messenger.android.profile",
    ),
    SIGNAL(
        "signal", "Signal", "org.thoughtcrime.securesms",
        "vnd.android.cursor.item/vnd.org.thoughtcrime.securesms.contact",
    ),
    ;

    companion object {
        fun forMimetype(mimetype: String): MessagingApp? = entries.firstOrNull { it.mimetype == mimetype }
    }
}

/** A row of `ContactsContract.Data`: its id and mimetype are what `ACTION_VIEW` needs to open it. */
data class DataRow(val id: Long, val mimetype: String)

data class Contact(
    val id: Long,
    val name: String,
    val phones: List<String>,
    val messaging: Map<MessagingApp, DataRow> = emptyMap(),
    val emails: List<String> = emptyList(),
)

/** What the platform read: one `Data` row with the columns the launcher asks for. */
data class RawContactRow(val contactId: Long, val name: String, val rowId: Long, val mimetype: String, val data1: String?)

object Contacts {
    const val PHONE_MIMETYPE = "vnd.android.cursor.item/phone_v2"
    const val EMAIL_MIMETYPE = "vnd.android.cursor.item/email_v2"
    val MIMETYPES: List<String> = listOf(PHONE_MIMETYPE, EMAIL_MIMETYPE) + MessagingApp.entries.map { it.mimetype }
    /** One bare mailbox: a list, a display name or a space would put more than one recipient in the `mailto:`. */
    private val MAILBOX = Regex("^[^\\s,;<>@]+@[^\\s,;<>@]+$")
    private val PHONE_NUMBER = Regex("^\\+?[0-9 ()-]{3,}$")

    /** True for what can be dialled: digits with an optional leading plus, spaces, brackets and dashes. */
    fun isPhoneNumber(text: String): Boolean = PHONE_NUMBER.matches(text.trim())

    /** Groups data rows into contacts, sorted by name; a number written twice is kept once. */
    fun from(rows: List<RawContactRow>): List<Contact> =
        rows.groupBy { it.contactId }.map { (id, own) -> build(id, own) }.sortedBy { AppNames.normalize(it.name) }

    private fun build(id: Long, rows: List<RawContactRow>): Contact {
        val phones = rows.filter { it.mimetype == PHONE_MIMETYPE }.mapNotNull { it.data1?.takeIf(String::isNotBlank) }.distinct()
        val emails = rows.filter { it.mimetype == EMAIL_MIMETYPE }.mapNotNull { it.data1?.trim()?.takeIf(MAILBOX::matches) }.distinct()
        val chats = rows.mapNotNull { row -> MessagingApp.forMimetype(row.mimetype)?.let { it to DataRow(row.rowId, row.mimetype) } }
        return Contact(id, rows.first().name, phones, chats.toMap(), emails)
    }
}

/**
 * Finds contacts by name: exact, then prefix, then prefix of a word; no fuzzy match, a person is not an app.
 * A prefix needs [MIN_PREFIX] characters, so one stray letter never picks someone to call.
 */
object ContactMatcher {
    private const val MIN_PREFIX = 2

    /** The contacts of the strongest rank that has any, so "kasia" among "Kasia" and "Kasia Rossi" is the exact one. */
    fun match(query: String, contacts: List<Contact>): List<Contact> {
        val wanted = AppNames.normalize(query)
        if (wanted.isEmpty()) return emptyList()
        val ranked = contacts.mapNotNull { contact -> rank(wanted, contact.name)?.let { it to contact } }
        val best = ranked.minOfOrNull { it.first } ?: return emptyList()
        return ranked.filter { it.first == best }.map { it.second }
    }

    private fun rank(wanted: String, name: String): Int? {
        val whole = AppNames.normalize(name)
        return when {
            whole == wanted -> EXACT
            wanted.length < MIN_PREFIX -> null
            whole.startsWith(wanted) -> PREFIX
            AppNames.words(name).any { it.startsWith(wanted) } -> WORD_PREFIX
            else -> null
        }
    }

    private const val EXACT = 0
    private const val PREFIX = 1
    private const val WORD_PREFIX = 2
}
