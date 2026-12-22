package com.github.terminallauncher.core

/** Help pages printed by `aiuto [argomento]` and its synonym `help`. */
object HelpTexts {
    private const val NAME_WIDTH = 13

    private fun row(name: String, what: String) = "  ${name.padEnd(NAME_WIDTH)} $what"

    /** The index: one short line per command, grouped; `help <comando>` has the details. */
    val GENERAL = listOf(
        "help <comando>: uso ed esempi",
        "app:",
        row("apri", "apre un'app"),
        row("app", "(ls) elenca le app"),
        row("info", "informazioni dell'app"),
        row("disinstalla", "toglie un'app"),
        row("sc", "scorciatoie dell'app"),
        row("alias", "scorciatoie per nome"),
        row("togli-alias", "toglie un alias"),
        "contatti e messaggi:",
        row("chiama", "apre il compositore"),
        row("sms", "scrive un messaggio"),
        row("whatsapp", "chat del contatto"),
        row("telegram", "chat del contatto"),
        row("signal", "chat del contatto"),
        row("chi", "numeri ed email"),
        row("gmail", "bozza di email"),
        row("protonmail", "bozza di email"),
        row("outlook", "bozza di email"),
        row("slack", "apre l'app"),
        row("webex", "apre l'app"),
        "strumenti:",
        row("calc", "calcola"),
        row("cerca", "cerca sul web"),
        row("naviga", "indicazioni stradali"),
        row("timer", "avvia un timer"),
        row("sveglia", "imposta una sveglia"),
        row("agenda", "eventi delle 48 ore"),
        row("widget", "pannello dei widget"),
        "notifiche:",
        row("notifiche", "conversazioni in attesa"),
        row("rm", "toglie le notifiche"),
        "terminale:",
        row("tema", "colori"),
        row("prompt", "cambia il prompt"),
        row("utente", "il nome nel prompt"),
        row("avvio", "effetto di avvio"),
        row("sfondo", "sfondo del blocco"),
        row("pulisci", "(clear) svuota schermo"),
        row("cronologia", "(history) ultimi comandi"),
        row("fav", "i 5 comandi più usati"),
        row("aiuto", "(help) questa guida"),
        "sistema:",
        row("impostazioni", "pagine di sistema"),
        row("profilo", "profilo di lavoro"),
        row("privato", "spazio privato"),
        row("vpn", "Tailscale e NordVPN"),
        row("voce", "riconoscimento vocale"),
        row("sysinfo", "informazioni di sistema"),
        "altro: help sistema, help licenze",
    )

    val SYSTEM = listOf(
        "il launcher sostituisce solo la schermata Home; il resto è del sistema e non lo tocca:",
        "  tendina delle notifiche e impostazioni rapide: scorri dal bordo superiore",
        "  app recenti: scorri dal basso e tieni premuto, oppure il tasto recenti",
        "  gesti di navigazione, Indietro e Home: come prima",
        "  blocco schermo, impronta, volto e PIN: li gestisce il sistema",
        "  le app che chiedono la loro impronta o il loro PIN lo fanno come dall'icona",
        "tornare al launcher di prima:",
        "  impostazioni home, poi scegli il launcher del telefono",
        "  oppure dal PC: make home o make uninstall",
    )

    val LICENSES = listOf(
        "font: JetBrains Mono 2.304, Copyright 2020 The JetBrains Mono Project Authors",
        "  distribuito con licenza SIL Open Font License 1.1",
        "  testo completo nell'APK: assets/licenses/OFL.txt",
        "icone delle notifiche: sei glifi di Font Awesome 6.5.1 (CC BY 4.0), presi dalla release",
        "  Nerd Fonts v3.5.1 di JetBrains Mono; il carattere resta sotto OFL (assets/licenses/OFL.txt)",
        "  avviso completo nell'APK: assets/licenses/NERD_FONTS_ICONS.txt",
    )

    val SHORTCUTS = Messages.SHORTCUTS_USAGE + listOf(
        "le scorciatoie sono quelle che l'app pubblica: WhatsApp di solito solo chat recenti o fissate",
        "  per un contatto qualsiasi: alias kasia=https://wa.me/<numero>",
        "funzionano solo con Terminal Launcher come Home (impostazioni home)",
    )

    val NOTIFICATIONS = listOf(
        "notifiche: sotto la riga di stato, una riga per conversazione, chiamata persa o app in elenco (mail, SMS)",
        "  notifiche           stato dell'accesso e righe numerate",
        "  notifiche <n>       apre la notifica della riga n, come dalla tendina",
        "  notifiche accesso   apre la pagina di sistema dove si attiva l'accesso",
        "  rm alert            righe numerate, un tasto per riga (poi Invio)",
        "  rm alert <n>        toglie la riga n dell'ultimo elenco, anche dalla tendina",
        "  rm alert tutto      toglie tutte le righe della fascia e nient'altro",
        "il launcher legge titolo e mittente, mai il testo dei messaggi, e non scrive niente su file",
        "se l'accesso risulta grigio nella pagina di sistema: impostazioni con restrizioni",
        "  info terminal launcher, menu con i tre puntini, consenti impostazioni con restrizioni",
    )

    val COMMANDS: List<CommandHelp> get() = HELP_TABLE

    private fun render(help: CommandHelp) =
        help.usage + help.notes + "esempi:" + help.examples.map { "  $it" }

    fun page(topic: String?): List<String>? {
        val name = topic?.let { CommandNames.SYNONYMS[it] ?: it }
        return when (name) {
            null -> GENERAL
            SYSTEM_TOPIC -> SYSTEM
            LICENSES_TOPIC -> LICENSES
            else -> COMMANDS.firstOrNull { it.name == name }?.let(::render)
        }
    }

    private const val SYSTEM_TOPIC = "sistema"
    private const val LICENSES_TOPIC = "licenze"
}
