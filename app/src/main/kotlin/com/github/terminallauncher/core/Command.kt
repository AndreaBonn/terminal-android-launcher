package com.github.terminallauncher.core

enum class ProfileAction { PAUSE, RESUME }

enum class PrivateAction { OPEN, CLOSE }

/**
 * `widget` shows or hides the panel; `widget aggiungi [nome|n] [LxA]`; `widget dimensione <n> [LxA]`;
 * `widget sposta <n> <pagina>`; `widget rimuovi <n>`; `widget pulisci`; `widget stato`.
 */
sealed interface WidgetAction {
    data object Toggle : WidgetAction
    /** [size] is the cells asked for with a trailing `LxA`; null leaves the choice to the flow. */
    data class Add(val name: String?, val size: CellSpan? = null) : WidgetAction
    /** `widget dimensione`: [number] null lists the panel, [size] null lists the sizes the widget allows. */
    data class Resize(val number: Int?, val size: CellSpan?) : WidgetAction
    /** `widget sposta <n> <pagina>`: both 1-based, [number] is the global one. */
    data class Move(val number: Int, val page: Int) : WidgetAction
    /** [number] null is `widget rimuovi` alone: it lists the panel instead of removing. */
    data class Remove(val number: Int?) : WidgetAction
    data object Purge : WidgetAction
    /** `widget stato`: prints the migration signal, one line, read-only. */
    data object Status : WidgetAction
}

/** `notifiche` lists the band's rows, `notifiche <n>` opens one, `notifiche accesso` opens the system page. */
sealed interface NotificationAction {
    data object List : NotificationAction
    data class Open(val number: Int) : NotificationAction
    data object Access : NotificationAction
}

/** `rm alert` lists the band's rows, `rm alert <n>` removes one, `rm alert tutto` removes all of them. */
sealed interface AlertAction {
    data object List : AlertAction
    data class One(val number: Int) : AlertAction
    data object All : AlertAction
}

/**
 * The contact commands: `chiama` and `sms` take a name or a number, `chi` prints a contact, the chat words open a
 * messaging app's chat, the mail words write to the contact's address, the work words only open the app.
 */
enum class ContactKind(val word: String, val app: MessagingApp? = null, val mail: MailApp? = null, val work: WorkApp? = null) {
    CALL("chiama"),
    SMS("sms"),
    WHATSAPP("whatsapp", MessagingApp.WHATSAPP),
    TELEGRAM("telegram", MessagingApp.TELEGRAM),
    SIGNAL("signal", MessagingApp.SIGNAL),
    WHO("chi"),
    GMAIL("gmail", mail = MailApp.GMAIL),
    PROTONMAIL("protonmail", mail = MailApp.PROTONMAIL),
    OUTLOOK("outlook", mail = MailApp.OUTLOOK),
    SLACK("slack", work = WorkApp.SLACK),
    WEBEX("webex", work = WorkApp.WEBEX),
    ;

    /** The app the bare word opens, when there is one. */
    val target: NamedApp? get() = app ?: mail ?: work

    /** True for `chiama` and `sms`, the words that take a bare phone number. */
    val isPhoneKind: Boolean get() = this == CALL || this == SMS
}

/**
 * `sfondo blocco` draws the terminal picture on the lock screen (after a `conferma` when the lock screen shows a
 * picture the person chose), `sfondo ripristina` takes it off.
 */
enum class WallpaperAction { LOCK, LOCK_CONFIRMED, RESTORE }

/** A parsed input line. User-facing command names live in [CommandNames]. */
sealed interface Command {
    data class Open(val query: String) : Command
    data class Calculate(val expression: String) : Command
    data object SysInfo : ToolCommand
    /** `app [filtro]` / `ls [filtro]`: every app, or those whose name or package contains [filter]. */
    data class ListApps(val filter: String?) : Command
    data class Help(val topic: String?) : Command
    data object Clear : Command
    data object History : Command

    /** `fav`: the five lines run most often. */
    data object Favorites : Command

    /** `cronologia pulisci` or `history clear`: forgets the history in memory and on the phone. */
    data object ClearHistory : Command
    data class Info(val app: String) : ToolCommand
    data class Uninstall(val app: String) : ToolCommand
    data class Settings(val page: String?) : ToolCommand
    data class Profile(val action: ProfileAction?) : ToolCommand
    data class Private(val action: PrivateAction?) : ToolCommand
    data class Theme(val name: String?) : ToolCommand
    data class Prompt(val template: String?) : ToolCommand
    data class Boot(val enabled: Boolean?) : ToolCommand
    data class User(val name: String?) : ToolCommand

    /** `alias` lists; `alias nome=destinazione` defines (both null when listing). */
    data class Alias(val name: String?, val destination: String?) : ToolCommand
    data class Unalias(val name: String) : ToolCommand

    /** `sc [app] [numero|nome]`; arguments are resolved against the installed shortcuts by ShortcutCommands. */
    data class Shortcut(val args: List<String>) : ToolCommand
    data class Widget(val action: WidgetAction) : ToolCommand
    data class Vpn(val action: VpnAction) : ToolCommand
    data class Search(val query: String?) : ToolCommand
    data class Navigate(val place: String?) : ToolCommand

    /** `timer [durata]` and `sveglia [orario]`; the argument is the raw text, read by AlarmCommands. */
    data class Timer(val length: String?) : ToolCommand
    data class Alarm(val time: String?) : ToolCommand

    /** `chiama|sms|whatsapp|telegram|signal|chi|gmail|protonmail|outlook|slack|webex [nome o numero] [n]`; the argument is the raw text, read by ContactCommands. */
    data class Reach(val kind: ContactKind, val argument: String?) : ToolCommand
    data class Notifications(val action: NotificationAction) : ToolCommand

    /** `rm`: [action] is null when the words after it are not `alert [n|tutto]`, and the reply is the usage. */
    data class Remove(val action: AlertAction?) : ToolCommand
    data object Voice : ToolCommand

    /** `agenda`: the events of the next 48 hours. */
    data object Agenda : ToolCommand

    /** `sfondo [blocco|ripristina]`: [action] is null for the bare word, which prints the usage. */
    data class Wallpaper(val action: WallpaperAction?) : ToolCommand
    data object Empty : Command

    /** Commands that act on the phone or the launcher's settings; the dispatcher routes them as one group. */
    sealed interface ToolCommand : Command

    /** A known command used with arguments it does not accept; `line` is what the user typed. */
    data class Unknown(val line: String) : Command
}

/** Every command word in one place, so aliases and completion can tell commands from app names. */
object CommandNames {
    const val CALC = "calc"
    const val SYSINFO = "sysinfo"
    const val OPEN = "apri"
    const val APPS = "app"
    const val HELP = "aiuto"
    const val CLEAR = "pulisci"
    const val HISTORY = "cronologia"
    const val FAVORITES = "fav"
    const val INFO = "info"
    const val UNINSTALL = "disinstalla"
    const val SETTINGS = "impostazioni"
    const val PROFILE = "profilo"
    const val PRIVATE = "privato"
    const val THEME = "tema"
    const val PROMPT = "prompt"
    const val USER = "utente"
    const val BOOT = "avvio"
    const val ALIAS = "alias"
    const val UNALIAS = "togli-alias"
    const val SHORTCUT = "sc"
    const val WIDGET = "widget"
    const val WIDGET_ADD = "aggiungi"
    const val WIDGET_REMOVE = "rimuovi"
    const val WIDGET_RESIZE = "dimensione"
    const val WIDGET_MOVE = "sposta"
    const val VPN = "vpn"
    const val SEARCH = "cerca"
    const val NAVIGATE = "naviga"
    const val TIMER = "timer"
    const val ALARM = "sveglia"
    const val VOICE = "voce"
    const val AGENDA = "agenda"
    const val WALLPAPER = "sfondo"
    const val CALL = "chiama"
    const val SMS = "sms"
    const val WHATSAPP = "whatsapp"
    const val TELEGRAM = "telegram"
    const val SIGNAL = "signal"
    const val WHO = "chi"
    const val GMAIL = "gmail"
    const val PROTONMAIL = "protonmail"
    const val OUTLOOK = "outlook"
    const val SLACK = "slack"
    const val WEBEX = "webex"
    const val NOTIFICATIONS = "notifiche"
    const val REMOVE = "rm"

    const val SYNONYM_CLEAR = "clear"
    const val SYNONYM_HISTORY = "history"
    const val SYNONYM_LS = "ls"
    const val SYNONYM_HELP = "help"


    /** English synonym to the Italian command it stands for. */
    val SYNONYMS: Map<String, String> = mapOf(SYNONYM_CLEAR to CLEAR, SYNONYM_HISTORY to HISTORY, SYNONYM_LS to APPS, SYNONYM_HELP to HELP)

    val ALL: List<String> = listOf(
        OPEN, APPS, HELP, CLEAR, HISTORY, FAVORITES, INFO, UNINSTALL, SETTINGS, PROFILE, PRIVATE, THEME, PROMPT, USER, BOOT, ALIAS,
        UNALIAS, SHORTCUT, WIDGET, VPN, VOICE, CALC, SYSINFO, SEARCH, NAVIGATE, TIMER, ALARM,
        CALL, SMS, WHATSAPP, TELEGRAM, SIGNAL, WHO, GMAIL, PROTONMAIL, OUTLOOK, SLACK, WEBEX, NOTIFICATIONS,
        REMOVE, AGENDA, WALLPAPER,
    ) + SYNONYMS.keys
}
