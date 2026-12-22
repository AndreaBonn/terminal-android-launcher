package com.github.terminallauncher.core

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Battery as reported by ACTION_BATTERY_CHANGED: level 0-100 and whether a charger is plugged in. */
data class BatteryStatus(val level: Int, val charging: Boolean)

/** The status line at the top of the terminal: "15:42  mar 16 dic  87%+". */
object StatusFormat {
    private const val SEPARATOR = "  "
    private const val CHARGING_MARK = "+"
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ITALIAN)
    private val DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ITALIAN)
    private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.ITALIAN)
    private const val ALARM_MARK = "sv"

    fun format(now: LocalDateTime, battery: BatteryStatus?, nextAlarm: LocalDateTime? = null): String {
        val parts = listOfNotNull(
            now.format(TIME),
            now.format(DATE).replace(".", ""),
            battery?.let { "${it.level}%" + if (it.charging) CHARGING_MARK else "" },
            nextAlarm?.let { ALARM_MARK + " " + alarmText(now, it) },
        )
        return parts.joinToString(SEPARATOR)
    }

    /** Within 24 hours only the time; later, the weekday too (`ven 07:30`). */
    private fun alarmText(now: LocalDateTime, alarm: LocalDateTime): String {
        val time = alarm.format(TIME)
        if (!alarm.isAfter(now.plusDays(1))) return time
        return alarm.format(WEEKDAY).replace(".", "") + " " + time
    }
}
