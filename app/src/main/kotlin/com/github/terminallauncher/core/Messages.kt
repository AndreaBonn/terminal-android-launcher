package com.github.terminallauncher.core

/** Every line the terminal prints, in Italian (A7). */
object Messages {
    const val LAUNCH_ARROW = "→"

    fun launched(label: String) = "$LAUNCH_ARROW $label"

    fun launchFailed(label: String) = "impossibile aprire $label: l'app non è più disponibile"

    fun launchDenied(label: String) = "impossibile aprire $label: il sistema non lo consente"

    fun noAppContains(filter: String) = "nessuna app contiene \"$filter\""

    fun appNotFound(query: String) = "app non trovata: $query (scrivi app per l'elenco)"

    fun closeMatches(query: String) = "più app corrispondono a \"$query\":"

    fun commandNotFound(line: String) = "comando non trovato: $line (aiuto)"

    fun noHelp(topic: String) = "nessun aiuto su \"$topic\": ecco i comandi"

    fun aliasShadowed(name: String) = "alias $name oscurato dal comando $name: togli-alias $name e ridefiniscilo con un altro nome"

    const val NO_HISTORY = "cronologia vuota"
    const val NO_FAVORITES = "ancora nessun comando"
    const val HISTORY_CLEARED = "cronologia cancellata, anche dal telefono"
    const val HISTORY_NOT_CLEARED = "cronologia cancellata solo fino al riavvio: memoria del telefono non scrivibile"

    const val WORK_MARK = "[lavoro]"
    const val PRIVATE_MARK = "[privato]"
    const val CLONE_MARK = "[clone]"

    const val NO_WORK_PROFILE = "nessun profilo di lavoro su questo telefono"
    const val WORK_PAUSED = "profilo di lavoro in pausa"
    const val WORK_RESUMED = "profilo di lavoro attivo"
    const val WORK_UNLOCK_PROMPT = "sblocca il profilo di lavoro nella richiesta del sistema"
    const val PROFILE_DENIED = "il sistema non ha accettato la richiesta"

    fun workStatus(state: ProfileState) =
        "profilo di lavoro: " + if (state == ProfileState.RUNNING) "attivo" else "in pausa"

    const val PRIVATE_UNSUPPORTED = "spazio privato non disponibile su questa versione di Android"
    const val NO_PRIVATE_SPACE = "nessuno spazio privato su questo telefono"
    const val PRIVATE_OPENED = "spazio privato aperto"
    const val PRIVATE_CLOSED = "spazio privato chiuso"
    const val PRIVATE_UNLOCK_PROMPT = "sblocca lo spazio privato nella richiesta del sistema"
    const val PRIVATE_SETTINGS_OPENED = "apro le impostazioni dello spazio privato"

    fun privateStatus(state: ProfileState) =
        "spazio privato: " + if (state == ProfileState.RUNNING) "aperto" else "chiuso"

    fun appInfoOpened(label: String) = "informazioni su $label"

    fun uninstallConfirm(label: String) = "conferma la disinstallazione di $label nella richiesta del sistema"

    fun uninstallSystemApp(label: String) = "$label è un'app di sistema: non si può disinstallare"

    fun settingsOpened(word: String?) = "impostazioni" + (word?.let { " $it" } ?: "")

    fun unknownSettingsPage(word: String) =
        "pagina sconosciuta: $word (" + SettingsPage.WORDS.joinToString(", ") + ")"

    const val SETTINGS_UNAVAILABLE = "questa pagina di impostazioni non c'è su questo telefono"

    fun themeList(names: List<String>, current: String) = "temi: ${names.joinToString(", ")} (attuale: $current)"

    fun themeSet(name: String) = "tema $name"

    fun unknownTheme(name: String, names: List<String>) = "tema sconosciuto: $name (${names.joinToString(", ")})"

    fun promptSet(template: String) = "prompt: $template"

    fun userSet(name: String) = "utente: $name"

    fun userIs(name: String) = "utente: $name"

    const val USER_INVALID = "nome non valido: lettere, cifre, . _ - e al massimo 20 caratteri, senza spazi"
    const val USER_NONE = "nessun nome impostato: il prompt mostra ${PromptFormat.FALLBACK_USER}; usa utente <nome>"
    const val ASK_NAME = "come ti chiami? (Invio per saltare)"

    const val PROMPT_RESET = "prompt ripristinato: ${PromptFormat.DEFAULT}"
    const val PROMPT_TOO_LONG = "prompt troppo lungo: al massimo ${PromptFormat.MAX_LENGTH} caratteri"

    fun bootSet(enabled: Boolean) = "effetto di avvio " + if (enabled) "attivo" else "spento"

    fun bootStatus(enabled: Boolean) = "effetto di avvio: " + (if (enabled) "si" else "no") + " (avvio si|no)"

    const val SUGGESTIONS_PREFIX = "  forse: "

    fun suggestions(labels: List<String>) = SUGGESTIONS_PREFIX + labels.joinToString(", ")

    const val NOT_SAVED = "attenzione: memoria non scrivibile, la modifica vale fino al riavvio"

    const val NO_ALIASES = "nessun alias (alias nome=app oppure alias nome=link)"

    fun aliasAdded(name: String, destination: String) = "alias $name = $destination"

    fun aliasRemoved(name: String) = "alias $name tolto"

    fun aliasUnknown(name: String) = "nessun alias $name"

    fun aliasAppMissing(name: String) = "alias $name: app non installata"

    fun linkOpened(uri: String) = "$LAUNCH_ARROW $uri"

    fun noAppForLink(uri: String) = "nessuna app apre questo link: $uri"

    fun aliasRejected(reason: AliasRejection) = "alias rifiutato: " + when (reason) {
        AliasRejection.INVALID_NAME -> "il nome usa solo a-z, 0-9, _ e -, massimo 20 caratteri"
        AliasRejection.COMMAND_NAME -> "il nome è già un comando"
        AliasRejection.SCRIPT_SCHEME -> "javascript: eseguirebbe codice nel browser"
        AliasRejection.LOCAL_DATA_SCHEME -> "file: e content: esporrebbero file locali o dati di altre app"
        AliasRejection.INTENT_SCHEME -> "intent: aprirebbe componenti arbitrari"
        AliasRejection.PASSWORD_IN_URI -> "niente password nel link: la chiede l'app che lo apre"
        AliasRejection.TOO_LONG -> "destinazione troppo lunga: al massimo ${AliasBook.MAX_DESTINATION} caratteri"
    }

    const val SHORTCUTS_NEED_HOME = "scorciatoie disponibili solo con Terminal Launcher come Home (impostazioni home)"

    val SHORTCUTS_USAGE = listOf(
        "sc <app>                 elenca le scorciatoie dell'app, numerate",
        "sc <app> <numero|nome>   apre una scorciatoia (es. sc whatsapp kasia)",
    )

    fun shortcutsOf(label: String) = "scorciatoie di $label:"

    fun noShortcuts(label: String) = "$label non pubblica scorciatoie"

    fun shortcutDisabled(label: String, reason: String?) = "$label (disattivata" + (reason?.let { ": $it" } ?: "") + ")"

    const val WIDGET_DENIED = "widget non aggiunto: permesso negato"
    const val WIDGET_CANCELLED = "widget non aggiunto: configurazione annullata"

    fun widgetNotFound(name: String) = "nessun widget si chiama \"$name\"."

    fun widgetAmbiguous(name: String) = "\"$name\" è ambiguo: scegli un numero."

    fun widgetNoNumber(number: Int, count: Int) = "nessun widget numero $number (1-$count)"

    fun widgetAdding(label: String) = "aggiungo: $label"

    const val WIDGETS_ADD_GUIDE = "tocca un widget per aggiungerlo, o scrivi widget aggiungi <n>"

    const val WIDGETS_NONE_INSTALLED = "nessun widget installato"

    fun widgetAdded(label: String) = "widget aggiunto: $label"

    fun widgetRemoved(label: String) = "$label: tolto"

    fun widgetOutOfRange(number: Int, count: Int) = "nessun widget numero $number (ce ne sono $count)"

    fun widgetOrphans(count: Int) = "widget fuori dal pannello: $count (scrivi \"widget pulisci\" per eliminarli)"

    const val WIDGETS_NONE_SAVED = "nessun widget salvato"

    fun widgetsStatus(widgets: Int, pages: Int, format: Int) = "$widgets widget, $pages pagine, formato $format"

    fun widgetsPurged(count: Int) = "widget eliminati: $count"

    const val WIDGETS_REMOVE_GUIDE = "tocca un widget per toglierlo"

    const val WIDGETS_NONE = "nessun widget nel pannello"

    // Pages, sizes and moves of the widget panel (revision 6)
    fun widgetPageMissing(page: Int, last: Int) = "pagina $page non esiste (1-$last)"

    fun widgetPageFull(page: Int, size: String) = "pagina $page piena per un $size"

    fun widgetAlreadyOnPage(label: String, page: Int) = "$label è già a pagina $page"

    fun widgetMoved(label: String, page: Int) = "$label: spostato a pagina $page"

    fun widgetPageHeader(page: Int) = "pagina $page"

    fun widgetSizeTitle(label: String) = "dimensione di $label:"

    fun widgetSizeNotAllowed(size: String, label: String) = "dimensione $size non ammessa per $label"

    const val WIDGET_SIZE_DEFAULT = " (predefinita)"

    fun widgetResized(label: String, size: String) = "$label: $size"

    fun widgetResizedToPage(label: String, size: String, page: Int) = "$label: $size, spostato a pagina $page"

    const val WIDGETS_RESIZE_GUIDE = "scegli un widget, poi la dimensione: widget dimensione <n> <LxA>"


    const val ADD_ROW = "[+ aggiungi]"

    const val REMOVE_ROW = "[rimuovi]"

    const val RESIZE_ROW = "[dimensione]"

    const val MOVE_ROW = "[sposta]"

    /** When every row only fills the prompt, the guide says Enter is needed: otherwise a tap looks like it did nothing. */
    fun menuGuide(command: String, waits: Boolean) =
        if (waits) "tocca una riga e conferma con Invio, o scrivi $command <scelta>" else "tocca una riga o scrivi $command <scelta>"

    const val WIDGETS_EMPTY = "nessun widget nel pannello (scrivi \"widget aggiungi\" per l'elenco)"

    fun widgetUninstalled(packageName: String) = "widget non più installato ($packageName)"

    fun widgetGone(provider: String) = "widget tolto: ${provider.substringBefore('/')} non è più installata"

    const val VPN_REQUEST_SENT = "richiesta inviata a Tailscale (controlla l'icona della chiave nella barra)"
    const val VPN_REQUEST_FAILED = "Tailscale non accetta la richiesta: apro l'app"

    fun appMissing(label: String) = "$label non è installata"

    const val VOICE_CHECKING = "voce: verifica in corso, riprova tra poco"
    const val VOICE_ON_DEVICE = "voce: riconoscimento sul telefono, italiano installato; l'audio non esce dal telefono"
    const val VOICE_ON_DEVICE_DOWNLOAD = "voce: riconoscimento sul telefono; il modello italiano si scarica al primo uso"
    const val VOICE_ON_DEVICE_UNCHECKED = "voce: riconoscimento sul telefono (non so dire se l'italiano è installato)"
    const val VOICE_SYSTEM = "voce: riconoscimento del servizio di sistema; l'audio può uscire dal telefono"
    const val VOICE_NONE = "voce: nessun riconoscimento vocale su questo telefono"
    const val VOICE_SYSTEM_WARNING = "microfono: uso il servizio di sistema, l'audio può uscire dal telefono"
    const val VOICE_DOWNLOADING = "microfono: scarico il modello italiano, riprova tra qualche minuto"
    const val VOICE_TOO_SHORT = "microfono: tieni premuto finché non compare [REC], poi parla"
    const val VOICE_PERMISSION_GRANTED = "microfono: permesso concesso, tieni premuto il microfono e parla"
    const val VOICE_PERMISSION_DENIED = "microfono: permesso negato (si cambia in impostazioni app)"
    const val VOICE_NOTHING_HEARD = "microfono: non ho sentito niente"
    const val VOICE_NO_MODEL = "microfono: modello italiano non disponibile (scrivi voce)"
    const val VOICE_SERVICE_ERROR = "microfono: il riconoscimento vocale non risponde, riprova"
    const val VOICE_PERMISSION_PENDING = "microfono: prima rispondi alla richiesta del permesso"
    const val VOICE_CANCELLED = "microfono: ascolto annullato"
    const val VOICE_AUDIO_BUSY = "microfono: non riesco a registrare, forse lo usa un'altra app"
    const val VOICE_NO_NETWORK = "microfono: il servizio di sistema non raggiunge la rete (scrivi voce)"
    const val VOICE_NO_ITALIAN = "voce: il riconoscimento sul telefono non ha l'italiano e non c'è un servizio di sistema"
}
