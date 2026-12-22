package com.github.terminallauncher.core

/** What the Clock app is asked to do. */
sealed interface ClockRequest {
    data class Timer(val seconds: Int) : ClockRequest
    data class Alarm(val hour: Int, val minute: Int) : ClockRequest
    data object ShowTimers : ClockRequest
    data object ShowAlarms : ClockRequest
}

/** `timer` and `sveglia`: parsing is pure, the Clock app is reached through [SystemActions.clock]. */
object AlarmCommands {
    private const val SECONDS_PER_MINUTE = 60
    private const val SECONDS_PER_HOUR = 3600
    private const val MAX_SECONDS = 24 * SECONDS_PER_HOUR
    private const val MAX_HOUR = 23
    private const val MAX_MINUTE = 59
    private const val TIMER_USAGE = "uso: timer 10m | 90s | 1h30m (massimo 24 h)"
    private const val ALARM_USAGE = "uso: sveglia 7:30 | 7.30 | 07:30 | 7"
    private const val NO_CLOCK = "nessuna app Orologio gestisce timer e sveglie"
    private val DURATION = Regex("(?:(\\d{1,5})h)?\\s*(?:(\\d{1,5})m)?\\s*(?:(\\d{1,5})s)?", RegexOption.IGNORE_CASE)
    private val TIME = Regex("(\\d{1,2})(?:[:.](\\d{2}))?")

    fun timer(length: String?, system: SystemActions): Reply {
        length ?: return show(ClockRequest.ShowTimers, "timer dell'Orologio", system)
        val request = parseTimer(length) ?: return Reply.error(TIMER_USAGE)
        return if (system.clock(request)) {
            Reply.text("timer di ${describe(request.seconds)} chiesto all'Orologio")
        } else {
            Reply.error(NO_CLOCK)
        }
    }

    fun alarm(time: String?, system: SystemActions): Reply {
        time ?: return show(ClockRequest.ShowAlarms, "sveglie dell'Orologio", system)
        val request = parseAlarm(time) ?: return Reply.error(ALARM_USAGE)
        return if (system.clock(request)) {
            Reply.text("sveglia alle %02d:%02d chiesta all'Orologio".format(request.hour, request.minute))
        } else {
            Reply.error(NO_CLOCK)
        }
    }

    /** `10m`, `90s`, `1h30m`, `1h 30m`: 1 s to 24 h, null when the text is not a duration or is out of range. */
    fun parseTimer(length: String): ClockRequest.Timer? {
        val groups = DURATION.matchEntire(length.trim())?.destructured ?: return null
        val (hours, minutes, seconds) = groups.toList().map { it.toIntOrNull() ?: 0 }
        val total = hours * SECONDS_PER_HOUR + minutes * SECONDS_PER_MINUTE + seconds
        return ClockRequest.Timer(total).takeIf { total in 1..MAX_SECONDS }
    }

    /** `7:30`, `7.30`, `07:30`, `7`: null when the hour or the minute is out of range. */
    fun parseAlarm(time: String): ClockRequest.Alarm? {
        val (hour, minute) = TIME.matchEntire(time.trim())?.destructured ?: return null
        val request = ClockRequest.Alarm(hour.toInt(), minute.toIntOrNull() ?: 0)
        return request.takeIf { it.hour <= MAX_HOUR && it.minute <= MAX_MINUTE }
    }

    private fun show(request: ClockRequest, text: String, system: SystemActions): Reply =
        if (system.clock(request)) Reply.text(text) else Reply.error(NO_CLOCK)

    private fun describe(seconds: Int): String = listOf(
        seconds / SECONDS_PER_HOUR to "h",
        seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE to "min",
        seconds % SECONDS_PER_MINUTE to "s",
    ).filter { it.first > 0 }.joinToString(" ") { "${it.first} ${it.second}" }
}
