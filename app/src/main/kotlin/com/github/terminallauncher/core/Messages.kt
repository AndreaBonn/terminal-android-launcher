package com.github.terminallauncher.core

/** Every line the terminal prints, in Italian (A7). */
object Messages {
    const val LAUNCH_ARROW = "→"

    fun launched(label: String) = "$LAUNCH_ARROW $label"

    fun launchFailed(label: String) = "impossibile aprire $label: l'app non è più disponibile"

    fun launchDenied(label: String) = "impossibile aprire $label: il sistema non lo consente"

    fun appNotFound(query: String) = "app non trovata: $query (scrivi app per l'elenco)"

    fun closeMatches(query: String) = "più app corrispondono a \"$query\":"

    fun commandNotFound(line: String) = "comando non trovato: $line (aiuto)"

    fun noHelp(topic: String) = "nessun aiuto su \"$topic\" (aiuto)"

    const val NO_HISTORY = "cronologia vuota"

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

    const val PROMPT_RESET = "prompt ripristinato: ${PromptFormat.DEFAULT}"
    const val PROMPT_TOO_LONG = "prompt troppo lungo: al massimo ${PromptFormat.MAX_LENGTH} caratteri"

    fun bootSet(enabled: Boolean) = "effetto di avvio " + if (enabled) "attivo" else "spento"

    fun bootStatus(enabled: Boolean) = "effetto di avvio: " + (if (enabled) "si" else "no") + " (avvio si|no)"

    const val SUGGESTIONS_PREFIX = "  forse: "

    fun suggestions(labels: List<String>) = SUGGESTIONS_PREFIX + labels.joinToString(", ")

    const val NOT_SAVED = "attenzione: memoria non scrivibile, la modifica vale fino al riavvio"
}
