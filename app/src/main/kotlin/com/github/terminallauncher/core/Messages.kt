package com.github.terminallauncher.core

/** Every line the terminal prints, in Italian (A7). */
object Messages {
    const val LAUNCH_ARROW = "→"

    fun launched(label: String) = "$LAUNCH_ARROW $label"

    fun launchFailed(label: String) = "impossibile aprire $label: l'app non è più disponibile"

    fun launchDenied(label: String) = "impossibile aprire $label: il sistema non lo consente"
}
