package com.github.terminallauncher.core

/**
 * Words the recognizer should favour (RecognizerIntent.EXTRA_BIASING_STRINGS, Android 13+): app names such as
 * "Tailscale" are not Italian words and are misheard without them. Apps first, then aliases, then commands.
 */
object VoiceHints {
    /** A bound on what goes in the intent; the API documents no limit, a launcher list can be long. */
    const val MAX = 200

    fun of(apps: List<AppEntry>, aliases: List<String>): List<String> =
        (apps.map { it.label } + aliases + CommandNames.ALL).distinct().take(MAX)
}
