package com.github.terminallauncher.core

/** Help pages printed by `aiuto [argomento]`. */
object HelpTexts {
    val GENERAL = listOf(
        "comandi:",
        "  <nome app>        apre l'app, anche con errori di battitura",
        "  apri <app>        apre l'app",
        "  app               elenca le app",
        "  info <app>        informazioni app del sistema",
        "  disinstalla <app> conferma di disinstallazione del sistema",
        "  impostazioni [wifi|bluetooth|schermo|suoni|batteria|app|home]",
        "  cronologia        ultimi comandi",
        "  pulisci           svuota lo schermo",
        "  profilo [lavoro pausa|riprendi]  stato o pausa del profilo di lavoro",
        "  privato [apri|chiudi]            spazio privato (lo sblocco lo chiede il sistema)",
        "  aiuto [argomento] questa guida",
        "Tab completa, frecce su e giù scorrono la cronologia",
    )

    fun page(topic: String?): List<String>? = when (topic) {
        null -> GENERAL
        else -> null
    }
}
