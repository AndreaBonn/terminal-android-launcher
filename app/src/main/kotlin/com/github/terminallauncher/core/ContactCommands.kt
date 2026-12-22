package com.github.terminallauncher.core

enum class ContactsState { GRANTED, DENIED }

/** The contacts the launcher may read; [state] is read live, so a permission given or taken away shows at once. */
interface ContactDirectory {
    fun state(): ContactsState

    /** Empty unless [state] is GRANTED. */
    fun contacts(): List<Contact>

    /** False while the first load is still running: an empty [contacts] then means "not yet", not "nobody". */
    fun isLoaded(): Boolean = true

    /** Loads the contacts now, on the calling thread (never the main one); a no-op where there is nothing to load. */
    fun loadNow() {}

    object None : ContactDirectory {
        override fun state() = ContactsState.GRANTED
        override fun contacts(): List<Contact> = emptyList()
    }
}

/** What the commands open (platform/SystemIntents.kt); each returns false when no installed app handles it. */
interface ContactActions {
    /** Opens the dialler with [number] typed in, never calls; an empty number opens it empty. */
    fun dial(number: String): Boolean

    /** Opens the message composer for [number], never sends. */
    fun composeSms(number: String): Boolean

    /** The package of the default SMS app, or null when there is none; it opens through the app opener (I1). */
    fun defaultSmsPackage(): String?

    /** Opens [row], a data row published by [app], with `ACTION_VIEW` and the row's mimetype. */
    fun openChat(app: MessagingApp, row: DataRow): Boolean

    /** Opens [app]'s composer addressed to [address], never sends; false when the app does not answer. */
    fun composeEmail(app: MailApp, address: String): Boolean = false

    object None : ContactActions {
        override fun dial(number: String) = false
        override fun composeSms(number: String) = false
        override fun defaultSmsPackage(): String? = null
        override fun openChat(app: MessagingApp, row: DataRow) = false
    }
}

/** What the contact commands need from the rest of the launcher, grouped so the dispatcher passes one value. */
class ContactEnv(
    val directory: ContactDirectory,
    val actions: ContactActions,
    val apps: () -> List<AppEntry>,
    val opener: AppOpener,
)

/** `chiama`, `sms`, the chat words, `chi` and the mail and work words (assets/plan.md, fase 14). Nothing here calls or sends (I8). */
object ContactCommands {
    const val PERMISSION_DENIED =
        "serve il permesso Contatti per i nomi: usa un numero, oppure concedilo da info terminal launcher"
    private const val UNAVAILABLE = "questa azione non è disponibile su questo telefono"
    private val INDEX = Regex("^(.+)\\s+(\\d{1,2})$")

    fun reply(command: Command.Reach, env: ContactEnv): Reply {
        val argument = command.argument ?: return withoutArgument(command.kind, env)
        if (command.kind.work != null) return workApp(command.kind, env)
        if (command.kind.isPhoneKind && Contacts.isPhoneNumber(argument)) return byNumber(command.kind, argument.trim(), env)
        if (env.directory.state() == ContactsState.DENIED) return askPermission(command, env)
        // Granted but never loaded: the permission came from outside the app (Settings, adb), so no refresh followed it
        if (!env.directory.isLoaded()) return Reply(effect = UiEffect.Background { loadThenReach(command.kind, argument, env) })
        return byName(command.kind, argument, env)
    }

    private fun loadThenReach(kind: ContactKind, argument: String, env: ContactEnv): Reply {
        env.directory.loadNow()
        if (!env.directory.isLoaded()) return Reply.error("contatti in caricamento, riprova")
        return byName(kind, argument, env)
    }

    private fun withoutArgument(kind: ContactKind, env: ContactEnv): Reply {
        if (kind == ContactKind.WHO) return Reply.error("uso: chi <nome>")
        val app = kind.target ?: return if (kind == ContactKind.CALL) done(env.actions.dial(""), kind.word) else openSmsApp(env)
        return openApp(kind, app, env)
    }

    private fun openApp(kind: ContactKind, app: NamedApp, env: ContactEnv): Reply {
        val installed = installed(app, env)
        if (installed != null) return Reply(listOf(env.opener.open(installed)))
        // Only a variant installed (WhatsApp Business): a strong match opens it; a weak one never does ("slack" is not "Clock")
        val strong = AppMatcher.match(kind.word, env.apps()).filter { it.rank <= MatchRank.WORD_PREFIX }
        val variant = strong.filter { it.rank == MatchRank.EXACT }.singleOrNull() ?: strong.singleOrNull()
        return when {
            variant != null -> Reply(listOf(env.opener.open(variant.entry)))
            strong.isEmpty() -> Reply.error(notInstalled(app))
            // An error line, so a work word does not announce "apro l'app" above a list
            else -> Reply(listOf(TerminalLine(Messages.closeMatches(kind.word), LineKind.ERROR)) + strong.map { TerminalLine("  ${it.entry.label}") })
        }
    }

    /** Slack and Webex publish no way to open a chat by name: say so and open the app, whatever the name. */
    private fun workApp(kind: ContactKind, env: ContactEnv): Reply {
        val opened = openApp(kind, requireNotNull(kind.work), env)
        if (opened.lines.firstOrNull()?.kind == LineKind.ERROR) return opened
        return opened.copy(lines = listOf(TerminalLine("${kind.word} non apre chat per nome: apro l'app")) + opened.lines)
    }

    private fun openSmsApp(env: ContactEnv): Reply {
        val smsApp = env.actions.defaultSmsPackage()?.let { pkg -> env.apps().firstOrNull { it.packageName == pkg } }
        return smsApp?.let { Reply(listOf(env.opener.open(it))) } ?: Reply.error(UNAVAILABLE)
    }

    private fun byNumber(kind: ContactKind, number: String, env: ContactEnv): Reply {
        val ok = if (kind == ContactKind.CALL) env.actions.dial(number) else env.actions.composeSms(number)
        return done(ok, "${kind.word} $number")
    }

    /** Asks for READ_CONTACTS the first time a name is used; the command runs again if it is granted. */
    private fun askPermission(command: Command.Reach, env: ContactEnv): Reply =
        Reply(effect = UiEffect.SystemRequest(SystemScreen.ContactsPermission) { granted ->
            if (granted) reply(command, env) else Reply.error(PERMISSION_DENIED)
        })

    private fun byName(kind: ContactKind, argument: String, env: ContactEnv): Reply {
        val numbered = INDEX.matchEntire(argument.trim())
        val withIndex = numbered?.takeIf { kind != ContactKind.WHO }?.let { match(it.groupValues[1], env) to it.groupValues[2].toInt() }
        // "kasia 2" is a name and an index only if the name alone finds a contact and the whole text does not
        val (found, index) = if (withIndex != null && match(argument, env).isEmpty()) withIndex else match(argument, env) to null
        return when {
            found.isEmpty() -> Reply.error("nessun contatto: ${argument.trim()}")
            found.size > 1 -> Reply.text("più contatti corrispondono a \"${argument.trim()}\":", *candidateLines(found))
            else -> act(kind, found.single(), index, env)
        }
    }

    /** One line per candidate; the numbers join the name only for namesakes, the one thing that tells them apart. */
    private fun candidateLines(found: List<Contact>): Array<String> {
        val names = found.groupingBy { AppNames.normalize(it.name) }.eachCount()
        return found.map { contact ->
            val numbers = contact.phones.joinToString(", ")
            if (names.getValue(AppNames.normalize(contact.name)) > 1 && numbers.isNotEmpty()) "  ${contact.name}  $numbers" else "  ${contact.name}"
        }.toTypedArray()
    }

    private fun match(query: String, env: ContactEnv) = ContactMatcher.match(query, env.directory.contacts())

    private fun act(kind: ContactKind, contact: Contact, index: Int?, env: ContactEnv): Reply {
        if (kind == ContactKind.WHO) return describe(contact)
        kind.mail?.let { return mailAction(it, contact, index, env) }
        val app = kind.app ?: return phoneAction(kind, contact, index, env)
        val installed = installed(app, env) ?: return Reply.error(notInstalled(app))
        val row = contact.messaging[app] ?: return Reply.error("${contact.name} non ha ${app.label} nei contatti")
        return if (env.actions.openChat(app, row)) {
            Reply.text("${app.label}: ${contact.name}")
        } else {
            Reply.error(Messages.launchFailed(installed.label))
        }
    }

    /** `chi`: the name, then one line per number and per address. */
    private fun describe(contact: Contact): Reply {
        val details = contact.phones.map { "  tel    $it" } + contact.emails.map { "  email  $it" }
        return Reply.text(contact.name, *details.ifEmpty { listOf("  nessun numero né email") }.toTypedArray())
    }

    private fun mailAction(app: MailApp, contact: Contact, index: Int?, env: ContactEnv): Reply {
        val installed = installed(app, env) ?: return Reply.error(notInstalled(app))
        val emails = contact.emails
        if (emails.isEmpty()) return Reply.error("${contact.name} non ha email")
        if (emails.size > 1 && index == null) {
            val prefix = "${app.word} ${contact.name.lowercase()}"
            return choices(pickHeader(contact, emails.size, "email", prefix), prefix, emails) { "scrivi a $it" }
        }
        val address = emails.getOrNull((index ?: 1) - 1) ?: return Reply.error("${contact.name} ha ${emails.size} email: scegli da 1 a ${emails.size}")
        return if (env.actions.composeEmail(app, address)) Reply.text("${app.label}: ${contact.name} $address") else Reply.error(Messages.launchFailed(installed.label))
    }

    /**
     * The numbers or addresses of one contact as numbered rows under [header], which says how to pick one. A row
     * carries `<prefix> <n>`; whether a tap runs at once is [TapRun]'s call, so `chiama` goes and `gmail` waits.
     */
    private fun choices(header: String, prefix: String, values: List<String>, label: (String) -> String): Reply {
        val items = values.mapIndexed { index, value ->
            val command = "$prefix ${index + 1}"
            NumberedRows.Item(value, LineAction(command, TapRun.runsAtOnce(command), label(value)))
        }
        return Reply(NumberedRows.format(listOf(NumberedRows.Group(header, items))))
    }

    /**
     * `<n> email` or `<n> numeri` line plus the way to pick: `gmail luca rossi <n>`. When a tapped row only fills
     * the prompt (TapRun), the line says Enter is needed, or the tap would look like it did nothing.
     */
    private fun pickHeader(contact: Contact, count: Int, noun: String, prefix: String): String {
        val enter = if (TapRun.runsAtOnce("$prefix 1")) "" else ", poi premi Invio"
        return "${contact.name} ha $count $noun: tocca una riga$enter o scrivi $prefix <n>"
    }

    private fun phoneAction(kind: ContactKind, contact: Contact, index: Int?, env: ContactEnv): Reply {
        val phones = contact.phones
        if (phones.isEmpty()) return Reply.error("${contact.name} non ha numeri")
        if (phones.size > 1 && index == null) {
            val prefix = "${kind.word} ${contact.name.lowercase()}"
            return choices(pickHeader(contact, phones.size, "numeri", prefix), prefix, phones) { "${kind.word} ${contact.name} $it" }
        }
        val number = phones.getOrNull((index ?: 1) - 1) ?: return Reply.error("${contact.name} ha ${phones.size} numeri: scegli da 1 a ${phones.size}")
        return byNumber(kind, number, env).let { if (it.lines.firstOrNull()?.kind == LineKind.ERROR) it else Reply.text("${kind.word} ${contact.name}: $number") }
    }

    private fun installed(app: NamedApp, env: ContactEnv): AppEntry? = env.apps().firstOrNull { it.packageName == app.packageName }

    private fun notInstalled(app: NamedApp) = "${app.label} non è installata"

    private fun done(ok: Boolean, what: String): Reply = if (ok) Reply.text(what) else Reply.error(UNAVAILABLE)
}
