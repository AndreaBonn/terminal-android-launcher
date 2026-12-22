package com.github.terminallauncher.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One calendar event as the launcher shows it; [end] is exclusive and, for an all-day event, a local midnight. */
data class CalendarEvent(val title: String, val start: LocalDateTime, val end: LocalDateTime, val allDay: Boolean)

/** The next 48 hours of the calendar: the `agenda` listing and the fixed next-event line (assets/plan.md, O17). */
object Agenda {
    const val NONE = "nessun evento nelle prossime 48 ore"
    private const val WINDOW_HOURS = 48L
    private const val UNTITLED = "(senza titolo)"
    private const val ELLIPSIS = "…"
    private const val LINE_MARK = "ev"
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ITALIAN)
    private val HEADING = DateTimeFormatter.ofPattern("EEE d", Locale.ITALIAN)
    private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.ITALIAN)
    private val WHITESPACE = Regex("\\s+")

    /** An event row is `HH:mm  title`; an all-day one has no time, so its title lines up with the others. */
    private val NO_TIME = " ".repeat("HH:mm  ".length)

    /** Events still running or yet to start, starting before 48 hours from [now], earliest first, all-day first in a day. */
    private fun upcoming(events: List<CalendarEvent>, now: LocalDateTime): List<CalendarEvent> =
        events.filter { it.end.isAfter(now) && it.start.isBefore(now.plusHours(WINDOW_HOURS)) }
            .sortedWith(compareBy({ dayOf(it, now) }, { !it.allDay }, { it.start }, { it.title }))

    /** The day an event is listed under: its own, or today when it began earlier and is still running. */
    private fun dayOf(event: CalendarEvent, now: LocalDateTime): LocalDate = maxOf(event.start.toLocalDate(), now.toLocalDate())

    /** One group per day, the events numbered 1, 2, 3... across days like every list; no row is tappable. */
    fun list(events: List<CalendarEvent>, now: LocalDateTime): List<TerminalLine> {
        val coming = upcoming(events, now)
        if (coming.isEmpty()) return listOf(TerminalLine(NONE))
        val groups = coming.groupBy { dayOf(it, now) }.map { (day, ofDay) ->
            NumberedRows.Group(heading(day, now.toLocalDate()), ofDay.map { NumberedRows.Item(row(it)) })
        }
        return NumberedRows.format(groups)
    }

    private fun heading(day: LocalDate, today: LocalDate): String = when (day) {
        today -> "oggi"
        today.plusDays(1) -> "domani"
        else -> day.format(HEADING).replace(".", "")
    }

    private fun row(event: CalendarEvent): String =
        if (event.allDay) NO_TIME + title(event) else "${event.start.format(TIME)}  ${title(event)}"

    private fun title(event: CalendarEvent): String = event.title.trim().replace(WHITESPACE, " ").ifEmpty { UNTITLED }

    /** A timed event comes before an all-day one: a holiday must not hide the dentist. */
    private fun next(events: List<CalendarEvent>, now: LocalDateTime): CalendarEvent? {
        val coming = upcoming(events, now)
        return coming.firstOrNull { !it.allDay } ?: coming.firstOrNull()
    }

    /**
     * `ev 15:30 Dentista`, with the day of its start when that is not today (`ev domani 09:00 ...`, `ev gio 08:00 ...`,
     * `ev ieri 22:00 ...` for one still running), cut to [columns] with an ellipsis.
     */
    fun nextLine(events: List<CalendarEvent>, now: LocalDateTime, columns: Int = Int.MAX_VALUE): String? {
        val event = next(events, now) ?: return null
        val day = dayPrefix(event, now)
        val whenText = if (event.allDay) day.ifEmpty { "oggi " } else day + event.start.format(TIME) + " "
        return fit("$LINE_MARK $whenText${title(event)}", columns)
    }

    /** What a screen reader says for [nextLine]: the title and the time, not the abbreviation `ev`. */
    fun describe(events: List<CalendarEvent>, now: LocalDateTime): String? {
        val event = next(events, now) ?: return null
        val day = dayPrefix(event, now)
        val whenText = if (event.allDay) "${day}tutto il giorno" else "${day}alle ${event.start.format(TIME)}"
        return "prossimo evento ${title(event)}${if (event.allDay) "," else ""} $whenText"
    }

    /** The word for the day an event started on, with a trailing space; empty for today. */
    private fun dayPrefix(event: CalendarEvent, now: LocalDateTime): String {
        val today = now.toLocalDate()
        val start = event.start.toLocalDate()
        return when (start) {
            today -> ""
            today.plusDays(1) -> "domani "
            today.minusDays(1) -> "ieri "
            else -> start.format(WEEKDAY).replace(".", "") + " "
        }
    }

    private fun fit(text: String, columns: Int): String =
        if (text.length <= columns || columns <= 1) text else text.take(columns - 1) + ELLIPSIS
}
