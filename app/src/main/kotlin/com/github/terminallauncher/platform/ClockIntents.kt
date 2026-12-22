package com.github.terminallauncher.platform

import android.content.Intent
import android.provider.AlarmClock
import com.github.terminallauncher.core.ClockRequest

/** The public Clock intent for [request]; the extras skip the Clock UI so the terminal stays in front when it honours them. */
internal fun clockIntent(request: ClockRequest): Intent = when (request) {
    is ClockRequest.Timer -> Intent(AlarmClock.ACTION_SET_TIMER)
        .putExtra(AlarmClock.EXTRA_LENGTH, request.seconds)
        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    is ClockRequest.Alarm -> Intent(AlarmClock.ACTION_SET_ALARM)
        .putExtra(AlarmClock.EXTRA_HOUR, request.hour)
        .putExtra(AlarmClock.EXTRA_MINUTES, request.minute)
        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    ClockRequest.ShowTimers -> Intent(AlarmClock.ACTION_SHOW_TIMERS)
    ClockRequest.ShowAlarms -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
}
