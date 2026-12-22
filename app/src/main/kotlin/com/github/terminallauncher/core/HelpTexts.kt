package com.github.terminallauncher.core

/** Help pages printed by `aiuto [argomento]`. */
object HelpTexts {
    val GENERAL = listOf(
        "comandi:",
        "  <nome app>        apre l'app, anche con errori di battitura",
        "  apri <app>        apre l'app",
        "  app (ls) [testo]  elenca le app, o solo quelle il cui nome o pacchetto contiene il testo",
        "  info <app>        informazioni app del sistema",
        "  disinstalla <app> conferma di disinstallazione del sistema",
        "  impostazioni [wifi|bluetooth|schermo|suoni|batteria|app|home]",
        "  tema [verde|ambra|mono]  colori del terminale",
        "  prompt [testo]    cambia il prompt ({utente}, {host}, {ora}); da solo torna al default",
        "  utente [nome]     il nome nel prompt; da solo lo mostra",
        "  avvio [si|no]     effetto di avvio",
        "  alias [nome=app|link]  scorciatoie per nome; togli-alias <nome>",
        "  sc <app> [n|nome] scorciatoie dell'app (serve Terminal Launcher come Home)",
        "  widget [aggiungi <nome>|rimuovi <n>|pulisci]  pannello dei widget",
        "  vpn [su|giu|nord] Tailscale accesa o spenta, NordVPN aperta",
        "  voce              quale riconoscimento vocale usa il microfono",
        "  calc <espressione>  calcola un’espressione",
        "  sysinfo           informazioni di sistema",
        "  cerca <testo>     cerca sul web",
        "  naviga <luogo>    apre le indicazioni stradali",
        "  chiama [nome|numero] [n]  apre il compositore, non chiama; n sceglie fra più numeri",
        "  sms [nome|numero] [n]     apre la composizione del messaggio, non lo invia",
        "  whatsapp|telegram|signal [nome]  apre la chat del contatto; da soli, l'app",
        "  chi <nome>        numeri ed email del contatto",
        "  gmail|protonmail|outlook <nome> [n]  apre la bozza di email al contatto, non la invia",
        "  slack|webex       apre l'app (non aprono chat per nome)",
        "  agenda            gli eventi delle prossime 48 ore; il prossimo sta sotto la riga di stato",
        "  sfondo blocco     sfondo del blocco schermo in stile terminale; sfondo ripristina lo toglie",
        "  notifiche [n|accesso]  conversazioni in attesa; n apre la n-esima",
        "  rm alert [n|tutto]  toglie le notifiche della fascia, anche dalla tendina",
        "  timer [10m|1h30m]  avvia un timer (max 24 h)",
        "  sveglia [7:30]    imposta una sveglia",
        "  cronologia (history) [pulisci]  ultimi 30 comandi; pulisci li cancella anche dal telefono",
        "  fav               i 5 comandi più lanciati; un tocco li rilancia",
        "  pulisci (clear)   svuota lo schermo",
        "  profilo [lavoro pausa|riprendi]  stato o pausa del profilo di lavoro",
        "  privato [apri|chiudi]            spazio privato (lo sblocco lo chiede il sistema)",
        "  aiuto [argomento] questa guida; aiuto sistema, aiuto licenze",
        "[→] completa il nome in grigio; un tocco su un suggerimento apre l'app o lo mette nel prompt",
        "con una tastiera fisica: Tab completa, frecce su e giù scorrono la cronologia",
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

    fun page(topic: String?): List<String>? = when (topic) {
        null -> GENERAL
        SYSTEM_TOPIC -> SYSTEM
        LICENSES_TOPIC -> LICENSES
        CommandNames.SHORTCUT -> SHORTCUTS
        CommandNames.NOTIFICATIONS, CommandNames.REMOVE -> NOTIFICATIONS
        else -> null
    }

    private const val SYSTEM_TOPIC = "sistema"
    private const val LICENSES_TOPIC = "licenze"
}
