package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlarmCommandTest {
    private val requests = mutableListOf<ClockRequest>()
    private var accepted = true
    private val system = object : SystemActions by NoSystem {
        override fun clock(request: ClockRequest): Boolean {
            requests += request
            return accepted
        }
    }
    private val dispatcher = Dispatcher({ emptyList() }, Services(
        opener = { TerminalLine("") }, profiles = NoProfiles, system = system,
        settings = MemorySettings(), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
        widgets = NoWidgets.controller(), vpn = { false },
    ))
    private fun run(line: String) = dispatcher.handle(line, emptyList()).lines.map { it.text }
    private val timerUsage = "uso: timer 10m | 90s | 1h30m (massimo 24 h)"
    private val alarmUsage = "uso: sveglia 7:30 | 7.30 | 07:30 | 7"

    @Test fun parseTimer_acceptsMinutesSecondsAndHours() {
        assertEquals(600, AlarmCommands.parseTimer("10m")?.seconds)
        assertEquals(90, AlarmCommands.parseTimer("90s")?.seconds)
        assertEquals(5400, AlarmCommands.parseTimer("1h30m")?.seconds)
        assertEquals(5400, AlarmCommands.parseTimer("1h 30m")?.seconds)
        assertEquals(1, AlarmCommands.parseTimer("1s")?.seconds)
        assertEquals(86_400, AlarmCommands.parseTimer("24h")?.seconds)
        assertEquals(600, AlarmCommands.parseTimer("10M")?.seconds)
    }

    @Test fun parseTimer_rejectsOutOfRangeAndMalformed() {
        listOf("0s", "0m", "25h", "24h1s", "10", "m", "h30", "abc", "1.5h", "-5m", "").forEach {
            assertNull("«$it»", AlarmCommands.parseTimer(it))
        }
    }

    @Test fun parseAlarm_acceptsTheFourSpellings() {
        listOf("7:30", "7.30", "07:30").forEach { assertEquals(ClockRequest.Alarm(7, 30), AlarmCommands.parseAlarm(it)) }
        assertEquals(ClockRequest.Alarm(7, 0), AlarmCommands.parseAlarm("7"))
        assertEquals(ClockRequest.Alarm(0, 0), AlarmCommands.parseAlarm("0:00"))
        assertEquals(ClockRequest.Alarm(23, 59), AlarmCommands.parseAlarm("23:59"))
    }

    @Test fun parseAlarm_rejectsOutOfRangeAndMalformed() {
        listOf("24:00", "7:60", "25", "7:5", "7:", ":30", "abc", "-1", "7:30:00", "").forEach {
            assertNull("«$it»", AlarmCommands.parseAlarm(it))
        }
    }

    @Test fun timer_setsTheTimerAndConfirms() {
        assertEquals(listOf("timer di 10 min chiesto all'Orologio"), run("timer 10m"))
        assertEquals(listOf(ClockRequest.Timer(600)), requests)
    }

    @Test fun timer_confirmationNamesTheLengthInTheUnitsTyped() {
        assertEquals(listOf("timer di 1 h 30 min chiesto all'Orologio"), run("timer 1h 30m"))
        assertEquals(listOf("timer di 1 min 30 s chiesto all'Orologio"), run("timer 90s"))
    }

    @Test fun timer_invalidLength_showsUsageAndAsksNothing() {
        listOf("timer 0s", "timer 25h", "timer 10").forEach { assertEquals(it, listOf(timerUsage), run(it)) }
        assertEquals(emptyList<ClockRequest>(), requests)
    }

    @Test fun timer_withoutArgument_showsTheTimers() {
        assertEquals(listOf("timer dell'Orologio"), run("timer"))
        assertEquals(listOf(ClockRequest.ShowTimers), requests)
    }

    @Test fun alarm_setsTheAlarmAndConfirms() {
        assertEquals(listOf("sveglia alle 07:30 chiesta all'Orologio"), run("sveglia 7:30"))
        assertEquals(listOf("sveglia alle 07:00 chiesta all'Orologio"), run("sveglia 7"))
        assertEquals(listOf(ClockRequest.Alarm(7, 30), ClockRequest.Alarm(7, 0)), requests)
    }

    @Test fun alarm_invalidTime_showsUsageAndAsksNothing() {
        listOf("sveglia 24:00", "sveglia 7:60").forEach { assertEquals(it, listOf(alarmUsage), run(it)) }
        assertEquals(emptyList<ClockRequest>(), requests)
    }

    @Test fun alarm_withoutArgument_showsTheAlarms() {
        assertEquals(listOf("sveglie dell'Orologio"), run("sveglia"))
        assertEquals(listOf(ClockRequest.ShowAlarms), requests)
    }

    @Test fun clock_withoutClockApp_reportsTheErrorForEveryForm() {
        accepted = false
        val missing = listOf("nessuna app Orologio gestisce timer e sveglie")
        listOf("timer 1m", "sveglia 7:30", "timer", "sveglia").forEach { assertEquals(it, missing, run(it)) }
    }
}
