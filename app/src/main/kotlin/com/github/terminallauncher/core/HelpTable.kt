package com.github.terminallauncher.core

private fun help(name: String, usage: List<String>, vararg examples: String, notes: List<String> = emptyList()) =
    CommandHelp(name = name, usage = usage, examples = examples.toList(), notes = notes)

/** The last lines of the notifications text: privacy line and the restricted-settings hint. */

private fun reach(name: String, what: String) = help(
    name,
    listOf("$name [nome]", "  $what", "  da solo apre l'app"),
    name,
    "$name mario",
)

private fun mail(name: String) = help(
    name,
    listOf("$name <nome> [n]", "  apre la bozza di email al contatto", "  non la invia; n sceglie l'indirizzo"),
    "$name mario",
    "$name mario 2",
)

/** Usage of a command of the table: the bare word, then each synopsis line from the table with its description. */
private fun tableUsage(spec: CommandSpec, head: List<String>, vararg descriptions: String): List<String> {
    val synopsis = CommandTable.synopsis(spec)
    require(synopsis.size == descriptions.size) { "${spec.name}: ${synopsis.size} synopsis lines, ${descriptions.size} descriptions" }
    return head + synopsis.zip(descriptions).flatMap { (line, text) -> listOf(line) + text.split("\n").map { "  $it" } }
}

/** The opening of a page: the bare command and what it does. */
private fun bare(spec: CommandSpec): List<String> = listOf(spec.name, "  ${spec.help}")

/** Usage and examples of every command: one row each, rendered by [HelpTexts.page]. */
internal val HELP_TABLE: List<CommandHelp> = listOf(
    help(CommandNames.OPEN, listOf("apri <app>", "  apre l'app; di solito basta il nome,", "  anche con errori di battitura"), "apri maps", "apri calcolatrice"),
    help(
        CommandNames.APPS,
        listOf("app [testo]  (ls [testo])", "  elenca le app; con un testo solo", "  quelle il cui nome o pacchetto", "  lo contiene"),
        "app",
        "app foto",
        "ls chrome",
    ),
    help(
        CommandNames.HELP,
        listOf("aiuto [comando]  (help)", "  da solo: l'indice dei comandi", "  con un comando: uso ed esempi", "  aiuto sistema, aiuto licenze"),
        "help",
        "help alias",
        "aiuto rm",
        "help sistema",
        notes = listOf(
            "[→] completa il nome in grigio; un tocco", "  su un suggerimento lo apre",
            "[↑] comando precedente",
            "le righe numerate si toccano:", "  aprono subito o si scrivono", "  nel prompt",
            "con una tastiera fisica: Tab completa,", "  le frecce scorrono la cronologia",
        ),
    ),
    help(CommandNames.CLEAR, listOf("pulisci  (clear)", "  svuota lo schermo"), "pulisci", "clear"),
    help(
        CommandNames.HISTORY,
        tableUsage(CommandTable.history, listOf("cronologia  (history)", "  gli ultimi 30 comandi, numerati"), "li cancella anche dal telefono"),
        "cronologia",
        "history",
        "cronologia pulisci",
    ),
    help(CommandNames.FAVORITES, listOf("fav", "  i 5 comandi più lanciati;", "  un tocco li rilancia"), "fav"),
    help(CommandNames.INFO, listOf("info <app>", "  informazioni dell'app del sistema"), "info chrome"),
    help(
        CommandNames.UNINSTALL,
        listOf("disinstalla <app>", "  chiede conferma al sistema;", "  le app di sistema non si tolgono"),
        "disinstalla vlc",
    ),
    help(
        CommandNames.SETTINGS,
        listOf("impostazioni [pagina]", "  wifi, bluetooth, schermo, suoni,", "  batteria, app, home"),
        "impostazioni wifi",
        "impostazioni home",
    ),
    help(
        CommandNames.PROFILE,
        tableUsage(CommandTable.profile, emptyList(), "da solo: stato del profilo di lavoro\npausa lo mette in pausa"),
        "profilo",
        "profilo lavoro pausa",
        "profilo lavoro riprendi",
    ),
    help(
        CommandNames.PRIVATE,
        tableUsage(CommandTable.private, emptyList(), "apre lo spazio privato", "lo richiude; lo sblocco lo chiede\nil sistema, da solo ne dice lo stato"),
        "privato",
        "privato apri",
        "privato chiudi",
    ),
    help(
        CommandNames.THEME,
        listOf("tema [verde|ambra|mono]", "  cambia i colori del terminale;", "  da solo elenca i temi"),
        "tema",
        "tema ambra",
        "tema mono",
    ),
    help(
        CommandNames.PROMPT,
        listOf("prompt [testo]", "  cambia il prompt; da solo torna", "  al default", "  segnaposto: {utente} {host} {ora}"),
        "prompt {utente}@{host}:~$",
        "prompt {ora} >",
        "prompt",
    ),
    help(CommandNames.USER, listOf("utente [nome]", "  il nome nel prompt; da solo lo", "  mostra"), "utente", "utente mario"),
    help(CommandNames.BOOT, listOf("avvio [si|no]", "  l'effetto all'accensione"), "avvio no", "avvio si"),
    help(
        CommandNames.ALIAS,
        listOf(
            "alias [nome=app|link]",
            "  da solo elenca gli alias",
            "  nome=app: scorciatoia per un'app",
            "  nome='link': apre un indirizzo",
            "  per toglierlo: togli-alias <nome>",
        ),
        "alias",
        "alias wa=whatsapp",
        "alias kasia='https://wa.me/39333123'",
    ),
    help(CommandNames.UNALIAS, listOf("togli-alias <nome>", "  toglie l'alias; l'app resta"), "togli-alias kasia"),
    help(
        CommandNames.SHORTCUT,
        Messages.SHORTCUTS_USAGE,
        "sc whatsapp",
        "sc whatsapp kasia",
        notes = HelpTexts.SHORTCUTS.drop(Messages.SHORTCUTS_USAGE.size),
    ),
    help(
        CommandNames.WIDGET,
        tableUsage(CommandTable.widget, bare(CommandTable.widget), "aggiunge un widget (con misura)", "cambia la misura del widget n", "sposta il widget n in una pagina", "toglie il widget numero n", "toglie i widget rimasti orfani", "widget, pagine e formato del file"),
        "widget",
        "widget aggiungi meteo",
        "widget aggiungi meteo 2x2",
        "widget aggiungi 3 2x2",
        "widget dimensione 2 4x2",
        "widget dimensione 1 4x2",
        "widget sposta 3 2",
        "widget sposta 2 1",
        "widget rimuovi 1",
        "widget pulisci",
        "widget stato",
    ),
    help(
        CommandNames.VPN,
        tableUsage(CommandTable.vpn, emptyList(), "accende Tailscale", "la spegne", "apre NordVPN; da solo apre Tailscale"),
        "vpn",
        "vpn su",
        "vpn giu",
        "vpn nord",
    ),
    help(CommandNames.VOICE, listOf("voce", "  quale riconoscimento vocale usa", "  il microfono"), "voce"),
    help(
        CommandNames.CALC,
        listOf("calc <espressione>", "  calcola; da solo apre la", "  calcolatrice"),
        "calc 2+3*4",
        "calc (12+8)/4",
    ),
    help(CommandNames.SYSINFO, listOf("sysinfo", "  informazioni di sistema"), "sysinfo"),
    help(CommandNames.SEARCH, listOf("cerca <testo>", "  cerca sul web"), "cerca ricetta carbonara"),
    help(CommandNames.NAVIGATE, listOf("naviga <luogo>", "  apre le indicazioni stradali"), "naviga stazione Termini"),
    help(
        CommandNames.TIMER,
        listOf("timer [durata]", "  avvia un timer, al massimo 24 h", "  formati: 10m, 1h30m"),
        "timer 10m",
        "timer 1h30m",
    ),
    help(CommandNames.ALARM, listOf("sveglia [orario]", "  imposta una sveglia, es. 7:30"), "sveglia 7:30"),
    help(
        CommandNames.CALL,
        listOf("chiama [nome|numero] [n]", "  apre il compositore, non chiama", "  n sceglie fra più numeri"),
        "chiama mario",
        "chiama 3331234567",
        "chiama mario 2",
    ),
    help(
        CommandNames.SMS,
        listOf("sms [nome|numero] [n]", "  apre il messaggio, non lo invia", "  n sceglie fra più numeri"),
        "sms mario",
        "sms 3331234567",
        "sms mario 2",
    ),
    reach(CommandNames.WHATSAPP, "apre la chat del contatto"),
    reach(CommandNames.TELEGRAM, "apre la chat del contatto"),
    reach(CommandNames.SIGNAL, "apre la chat del contatto"),
    help(CommandNames.WHO, listOf("chi <nome>", "  numeri ed email del contatto"), "chi mario"),
    mail(CommandNames.GMAIL),
    mail(CommandNames.PROTONMAIL),
    mail(CommandNames.OUTLOOK),
    help(CommandNames.SLACK, listOf("slack", "  apre l'app, non apre chat per nome"), "slack"),
    help(CommandNames.WEBEX, listOf("webex", "  apre l'app, non apre chat per nome"), "webex"),
    help(
        CommandNames.NOTIFICATIONS,
        tableUsage(
            CommandTable.notifications,
            listOf("notifiche", "  stato dell'accesso e righe numerate", "notifiche <n>", "  apre la notifica della riga n"),
            "apre la pagina di sistema dove\nsi attiva l'accesso",
        ),
        "notifiche",
        "notifiche 2",
        "notifiche accesso",
        notes = HelpTexts.NOTIFICATION_NOTES,
    ),
    help(
        CommandNames.REMOVE,
        tableUsage(
            CommandTable.remove,
            listOf("rm alert", "  le righe numerate", "rm alert <n>", "  toglie la riga n"),
            "toglie la fascia intera\nanche dalla tendina",
        ),
        "rm alert",
        "rm alert 2",
        "rm alert tutto",
    ),
    help(CommandNames.AGENDA, listOf("agenda", "  gli eventi delle prossime 48 ore;", "  il prossimo sta sotto la riga di stato"), "agenda"),
    help(
        CommandNames.WALLPAPER,
        tableUsage(CommandTable.wallpaper, emptyList(), "sfondo del blocco schermo in stile\nterminale", "lo toglie; da solo mostra il menu"),
        "sfondo blocco",
        "sfondo ripristina",
    ),
)
