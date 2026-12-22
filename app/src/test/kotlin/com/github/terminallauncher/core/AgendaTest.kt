package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class AgendaTest {
    // Tuesday 22 December 2026, 10:00
    private val now = LocalDateTime.of(2026, 12, 22, 10, 0)

    private fun timed(title: String, day: Int, hour: Int, minute: Int = 0, hours: Long = 1) =
        LocalDateTime.of(2026, 12, day, hour, minute).let { CalendarEvent(title, it, it.plusHours(hours), allDay = false) }

    private fun allDay(title: String, day: Int, days: Long = 1) =
        LocalDateTime.of(2026, 12, day, 0, 0).let { CalendarEvent(title, it, it.plusDays(days), allDay = true) }

    @Test fun list_threeEventsOnTwoDays_groupsByDayWithTimes() {
        val events = listOf(timed("Riunione", 23, 9), timed("Dentista", 22, 15, 30), timed("Palestra", 22, 18))
        assertEquals(
            listOf("oggi", "  15:30  Dentista", "  18:00  Palestra", "domani", "  09:00  Riunione"),
            Agenda.list(events, now),
        )
    }

    @Test fun list_dayAfterTomorrow_isHeadedByWeekdayAndNumber() {
        assertEquals(listOf("gio 24", "  08:00  Treno"), Agenda.list(listOf(timed("Treno", 24, 8)), now))
    }

    @Test fun list_allDayEvent_hasNoTimeAndComesFirstInItsDay() {
        val events = listOf(timed("Dentista", 22, 15, 30), allDay("Compleanno Luca", 22))
        assertEquals(listOf("oggi", "         Compleanno Luca", "  15:30  Dentista"), Agenda.list(events, now))
    }

    @Test fun list_noEvents_saysNoneInTheNext48Hours() {
        assertEquals(listOf("nessun evento nelle prossime 48 ore"), Agenda.list(emptyList(), now))
    }

    @Test fun list_eventAlreadyStartedAndStillRunning_isListedUnderTodayWithItsStart() {
        val running = timed("Workshop", 22, 9, hours = 3)
        assertEquals(listOf("oggi", "  09:00  Workshop"), Agenda.list(listOf(running), now))
    }

    @Test fun list_eventStartedYesterdayAndRunning_isUnderToday() {
        val overnight = LocalDateTime.of(2026, 12, 21, 22, 0).let { CalendarEvent("Turno", it, it.plusHours(14), false) }
        assertEquals(listOf("oggi", "  22:00  Turno"), Agenda.list(listOf(overnight), now))
    }

    @Test fun list_endedEventAndEventEndingExactlyNow_areLeftOut() {
        val ended = timed("Colazione", 22, 8)
        val endsNow = timed("Call", 22, 9)
        assertEquals(listOf("nessun evento nelle prossime 48 ore"), Agenda.list(listOf(ended, endsNow), now))
    }

    @Test fun list_eventStartingAtOrAfter48HoursFromNow_isLeftOut() {
        val exactly = timed("Limite", 24, 10)
        val inside = timed("Dentro", 24, 9, 59)
        assertEquals(listOf("gio 24", "  09:59  Dentro"), Agenda.list(listOf(exactly, inside), now))
    }

    @Test fun list_allDayEventOfYesterdayEndingToday_isLeftOut_andOneOfTodayStays() {
        val yesterday = allDay("Ieri", 21)
        val today = allDay("Ferie", 22)
        assertEquals(listOf("oggi", "         Ferie"), Agenda.list(listOf(yesterday, today), now))
    }

    @Test fun list_titleWithLineBreaksAndBlank_isOneLineAndNeverEmpty() {
        val events = listOf(timed("Dentista\n  via Roma\t3", 22, 15), timed("   ", 22, 16))
        assertEquals(listOf("oggi", "  15:00  Dentista via Roma 3", "  16:00  (senza titolo)"), Agenda.list(events, now))
    }

    @Test fun nextLine_today_isTimeAndTitle() {
        assertEquals("ev 15:30 Dentista", Agenda.nextLine(listOf(timed("Dentista", 22, 15, 30)), now))
    }

    @Test fun nextLine_tomorrowAndLater_nameTheDay() {
        assertEquals("ev domani 09:00 Riunione", Agenda.nextLine(listOf(timed("Riunione", 23, 9)), now))
        assertEquals("ev gio 08:00 Treno", Agenda.nextLine(listOf(timed("Treno", 24, 8)), now))
    }

    @Test fun nextLine_noEventInTheWindow_isNull() {
        assertNull(Agenda.nextLine(emptyList(), now))
        assertNull(Agenda.nextLine(listOf(timed("Lontano", 25, 9), timed("Finito", 22, 8)), now))
    }

    @Test fun nextLine_picksTheEarliestStillRunningOrComing() {
        val events = listOf(timed("Dopo", 22, 18), timed("Finito", 22, 8), timed("In corso", 22, 9, hours = 2))
        assertEquals("ev 09:00 In corso", Agenda.nextLine(events, now))
    }

    @Test fun nextLine_aTimedEventBeatsAnAllDayOne_andAllDayAloneIsNamedByDay() {
        assertEquals("ev 15:30 Dentista", Agenda.nextLine(listOf(allDay("Ferie", 22), timed("Dentista", 22, 15, 30)), now))
        assertEquals("ev oggi Ferie", Agenda.nextLine(listOf(allDay("Ferie", 22)), now))
        assertEquals("ev domani Natale", Agenda.nextLine(listOf(allDay("Natale", 23)), now))
    }

    @Test fun nextLine_longerThanTheWidth_endsWithAnEllipsisAtExactlyTheWidth() {
        val line = Agenda.nextLine(listOf(timed("Dentista Rossi", 22, 15, 30)), now, columns = 12)
        assertEquals("ev 15:30 De…", line)
        assertEquals("ev 15:30 Dentista Rossi", Agenda.nextLine(listOf(timed("Dentista Rossi", 22, 15, 30)), now, columns = 23))
    }

    @Test fun nextLine_eventStartedYesterdayAndRunning_namesItsStartDay() {
        val overnight = LocalDateTime.of(2026, 12, 21, 22, 0).let { CalendarEvent("Turno", it, it.plusHours(14), false) }
        assertEquals("ev ieri 22:00 Turno", Agenda.nextLine(listOf(overnight), now))
    }

    @Test fun nextLine_eventStartedDaysAgoAndRunning_namesItsStartWeekday() {
        val trip = LocalDateTime.of(2026, 12, 19, 8, 0).let { CalendarEvent("Viaggio", it, it.plusDays(5), false) }
        assertEquals("ev sab 08:00 Viaggio", Agenda.nextLine(listOf(trip), now))
    }

    @Test fun describe_timedEvent_isTitleAndTime_allDayIsTitleAndWholeDay_noneIsNull() {
        assertEquals("prossimo evento Dentista alle 15:30", Agenda.describe(listOf(timed("Dentista", 22, 15, 30)), now))
        assertEquals("prossimo evento Ferie, tutto il giorno", Agenda.describe(listOf(allDay("Ferie", 22)), now))
        assertEquals("prossimo evento Riunione domani alle 09:00", Agenda.describe(listOf(timed("Riunione", 23, 9)), now))
        assertNull(Agenda.describe(emptyList(), now))
    }
}
