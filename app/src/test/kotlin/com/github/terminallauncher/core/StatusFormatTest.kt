package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class StatusFormatTest {
    private val time = LocalDateTime.of(2026, 12, 15, 15, 42)

    @Test
    fun charging_addsPlus() {
        assertEquals("15:42  mar 15 dic  87%+", StatusFormat.format(time, BatteryStatus(level = 87, charging = true)))
    }

    @Test
    fun full_andLow_batteryLevels() {
        assertEquals("15:42  mar 15 dic  100%", StatusFormat.format(time, BatteryStatus(100, charging = false)))
        assertEquals("15:42  mar 15 dic  5%", StatusFormat.format(time, BatteryStatus(5, charging = false)))
    }

    @Test
    fun unknownBattery_showsOnlyTimeAndDate() {
        assertEquals("09:05  mer 2 gen", StatusFormat.format(LocalDateTime.of(2030, 1, 2, 9, 5), null))
    }
}
