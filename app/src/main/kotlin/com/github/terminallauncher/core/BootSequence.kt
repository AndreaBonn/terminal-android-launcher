package com.github.terminallauncher.core

/** The optional boot effect (`avvio si`): a few lines typed out in under 1.5 s. */
object BootSequence {
    val LINES = listOf(
        "terminal launcher 0.1.0",
        "> catalogo delle app ... ok",
        "> profili ... ok",
        "> pronto. scrivi aiuto",
    )
    const val DURATION_MS = 1_200L

    private val TOTAL_CHARS = LINES.sumOf { it.length }

    /** The lines as typed after [elapsedMs]: characters appear at a constant rate over [DURATION_MS]. */
    fun typed(elapsedMs: Long): List<String> {
        var remaining = (TOTAL_CHARS * elapsedMs.coerceIn(0, DURATION_MS) / DURATION_MS).toInt()
        val shown = mutableListOf<String>()
        for (line in LINES) {
            if (remaining <= 0) break
            shown += line.take(remaining)
            remaining -= line.length
        }
        return shown
    }
}
