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

    private val evening = LocalDateTime.of(2026, 12, 15, 22, 0)
    private val battery = BatteryStatus(87, charging = false)

    @Test
    fun alarmWithin24Hours_showsOnlyTheTime() {
        val alarm = LocalDateTime.of(2026, 12, 16, 7, 30)
        assertEquals("22:00  mar 15 dic  87%  sv 07:30", StatusFormat.format(evening, battery, alarm))
    }

    @Test
    fun alarmBeyond24Hours_showsTheWeekday() {
        val alarm = LocalDateTime.of(2026, 12, 18, 7, 30)
        assertEquals("22:00  mar 15 dic  87%  sv ven 07:30", StatusFormat.format(evening, battery, alarm))
    }

    @Test
    fun alarmExactly24HoursAway_stillShowsOnlyTheTime() {
        val alarm = LocalDateTime.of(2026, 12, 16, 22, 0)
        assertEquals("22:00  mar 15 dic  87%  sv 22:00", StatusFormat.format(evening, battery, alarm))
    }

    @Test
    fun noAlarm_addsNothing() {
        assertEquals("22:00  mar 15 dic  87%", StatusFormat.format(evening, battery, null))
    }

    @Test
    fun alarmWithoutBattery_followsTheDate() {
        val alarm = LocalDateTime.of(2026, 12, 16, 7, 30)
        assertEquals("22:00  mar 15 dic  sv 07:30", StatusFormat.format(evening, null, alarm))
    }
}
