package com.github.terminallauncher.core

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** The prompt template set with `prompt`: `{utente}` and `{ora}` are replaced when it is drawn. */
object PromptFormat {
    const val DEFAULT = "bonn@telefono:~$"
    const val MAX_LENGTH = 40

    // No public API gives an app the Android user's name: {utente} is the name of the default prompt
    private const val USER = "bonn"
    private const val USER_TOKEN = "{utente}"
    private const val TIME_TOKEN = "{ora}"
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

    fun render(template: String, time: LocalTime): String =
        template.replace(USER_TOKEN, USER).replace(TIME_TOKEN, time.format(TIME_FORMAT))
}
