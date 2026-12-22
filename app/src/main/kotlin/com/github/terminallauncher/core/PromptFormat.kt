package com.github.terminallauncher.core

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** The prompt template set with `prompt`: `{utente}`, `{host}` and `{ora}` are replaced when it is drawn. */
object PromptFormat {
    const val DEFAULT = "{utente}@{host}:~$"
    const val MAX_LENGTH = 40

    /** Shown while the person has not given a name: the literal the user asked for (O12). */
    const val FALLBACK_USER = "user"
    private const val USER_TOKEN = "{utente}"
    private const val HOST_TOKEN = "{host}"
    private const val TIME_TOKEN = "{ora}"
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

    /** [host] is the raw device name: it is normalized here, so every draw shows a safe host. */
    fun render(template: String, time: LocalTime, user: String?, host: String?): String = template
        .replace(USER_TOKEN, user ?: FALLBACK_USER)
        .replace(HOST_TOKEN, HostName.normalize(host))
        .replace(TIME_TOKEN, time.format(TIME_FORMAT))
}
