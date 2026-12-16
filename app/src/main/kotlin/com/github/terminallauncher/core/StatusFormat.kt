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

    fun format(now: LocalDateTime, battery: BatteryStatus?): String {
        val parts = listOfNotNull(
            now.format(TIME),
            now.format(DATE).replace(".", ""),
            battery?.let { "${it.level}%" + if (it.charging) CHARGING_MARK else "" },
        )
        return parts.joinToString(SEPARATOR)
    }
}
