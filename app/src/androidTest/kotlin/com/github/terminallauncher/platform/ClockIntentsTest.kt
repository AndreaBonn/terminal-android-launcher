package com.github.terminallauncher.platform

import android.provider.AlarmClock
import com.github.terminallauncher.core.ClockRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockIntentsTest {
    @Test
    fun timer_carriesLengthInSecondsAndSkipsTheClockUi() {
        val intent = clockIntent(ClockRequest.Timer(5400))
        assertEquals(AlarmClock.ACTION_SET_TIMER, intent.action)
        assertEquals(5400, intent.getIntExtra(AlarmClock.EXTRA_LENGTH, -1))
        assertTrue(intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false))
    }

    @Test
    fun alarm_carriesHourAndMinuteAndSkipsTheClockUi() {
        val intent = clockIntent(ClockRequest.Alarm(hour = 7, minute = 30))
        assertEquals(AlarmClock.ACTION_SET_ALARM, intent.action)
        assertEquals(7, intent.getIntExtra(AlarmClock.EXTRA_HOUR, -1))
        assertEquals(30, intent.getIntExtra(AlarmClock.EXTRA_MINUTES, -1))
        assertTrue(intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false))
    }

    @Test
    fun alarmAtMidnight_keepsZeroHourAndMinute() {
        val intent = clockIntent(ClockRequest.Alarm(hour = 0, minute = 0))
        assertEquals(0, intent.getIntExtra(AlarmClock.EXTRA_HOUR, -1))
        assertEquals(0, intent.getIntExtra(AlarmClock.EXTRA_MINUTES, -1))
    }

    @Test
    fun showRequests_openTheListsWithoutSkipUiExtra() {
        val timers = clockIntent(ClockRequest.ShowTimers)
        val alarms = clockIntent(ClockRequest.ShowAlarms)
        assertEquals(AlarmClock.ACTION_SHOW_TIMERS, timers.action)
        assertEquals(AlarmClock.ACTION_SHOW_ALARMS, alarms.action)
        assertFalse(timers.hasExtra(AlarmClock.EXTRA_SKIP_UI))
        assertFalse(alarms.hasExtra(AlarmClock.EXTRA_SKIP_UI))
    }
}
