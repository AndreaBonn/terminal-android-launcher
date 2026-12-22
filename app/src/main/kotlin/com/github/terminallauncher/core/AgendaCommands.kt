package com.github.terminallauncher.core

import java.time.LocalDateTime

/** `agenda`: the events of the next 48 hours. The permission is asked the first time, like the contacts. */
object AgendaCommands {
    const val PERMISSION_DENIED = "serve il permesso Calendario per l'agenda: concedilo da info terminal launcher"

    fun reply(directory: CalendarDirectory, now: () -> LocalDateTime): Reply {
        if (directory.state() == CalendarState.DENIED) return askPermission(directory, now)
        if (directory.isUnreadable()) return Reply.error("calendario non leggibile")
        if (!directory.isLoaded()) return Reply.error("calendario in caricamento, riprova")
        return Reply.text(*Agenda.list(directory.events(), now()).toTypedArray())
    }

    /** Asks for READ_CALENDAR; the command runs again if it is granted. */
    private fun askPermission(directory: CalendarDirectory, now: () -> LocalDateTime): Reply =
        Reply(effect = UiEffect.SystemRequest(SystemScreen.CalendarPermission) { granted ->
            if (granted) reply(directory, now) else Reply.error(PERMISSION_DENIED)
        })
}
