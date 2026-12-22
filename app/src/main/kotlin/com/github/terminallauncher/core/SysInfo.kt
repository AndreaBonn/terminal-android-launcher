package com.github.terminallauncher.core

import java.math.BigDecimal
import java.math.RoundingMode

data class BatteryFacts(val percent: Int, val charging: Boolean)

data class SystemFacts(
    val manufacturer: String,
    val model: String,
    val release: String,
    val sdk: Int,
    val battery: BatteryFacts?,
    val freeBytes: Long,
    val totalBytes: Long,
    val uptimeMillis: Long,
)

fun interface SystemInfoSource { fun read(): SystemFacts }

fun formatSystemFacts(facts: SystemFacts): List<String> {
    val model = modelName(facts.manufacturer, facts.model)
    val battery = facts.battery?.let { "${it.percent}%" + if (it.charging) "+" else "" } ?: "n/d"
    return listOf(
        "modello   $model",
        "android   ${facts.release} (API ${facts.sdk})",
        "batteria  $battery",
        "spazio    ${gigabytes(facts.freeBytes)} GB liberi su ${gigabytes(facts.totalBytes)} GB",
        "acceso da ${uptime(facts.uptimeMillis)}",
    )
}

/** "Google Pixel 8 Pro" either way; a lowercase maker ("samsung") is capitalized, a blank one left out. */
private fun modelName(manufacturer: String, model: String): String {
    val maker = manufacturer.trim().replaceFirstChar { it.uppercase() }
    return if (maker.isEmpty() || model.startsWith(maker, ignoreCase = true)) model else "$maker $model"
}

/** Leading zero units are dropped ("27 min", "2 h 5 min"); once days show, every unit does. */
private fun uptime(millis: Long): String {
    val minutes = millis / MILLIS_PER_MINUTE
    val days = minutes / MINUTES_PER_DAY
    val hours = minutes % MINUTES_PER_DAY / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        days > 0 -> "$days g $hours h $rest min"
        hours > 0 -> "$hours h $rest min"
        else -> "$rest min"
    }
}

private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 1440

private fun gigabytes(bytes: Long): String = BigDecimal.valueOf(bytes).divide(BigDecimal.valueOf(1_000_000_000), 1, RoundingMode.HALF_UP)
    .stripTrailingZeros().toPlainString().replace('.', ',')
