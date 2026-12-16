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

    const val NOT_YET_AVAILABLE = "comando non ancora disponibile"

    const val NO_HISTORY = "cronologia vuota"
}
