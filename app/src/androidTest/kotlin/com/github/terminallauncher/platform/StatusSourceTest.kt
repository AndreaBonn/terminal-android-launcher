package com.github.terminallauncher.platform

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.core.BatteryStatus
import com.github.terminallauncher.core.StatusFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusSourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun settleBattery() = awaitBatterySettled()

    @After
    fun restoreBattery() = resetBattery()

    /**
     * One collector for the whole test, registered before any change: a collector registered while the level is
     * being changed can miss that broadcast (it reads the sticky value of before the change and is not in the
     * receiver list of the change), which is how the test failed once in the full suite. The launcher shows in
     * front while it collects, as in use: ACTION_BATTERY_CHANGED is deferred to a process in the background
     * (DEFERRAL_POLICY_UNTIL_ACTIVE), which made this test time out without an activity.
     */
    @Test
    fun batteryLevelChange_isEmittedWithinFiveSeconds() = ActivityScenario.launch(MainActivity::class.java).use {
        collectBatteryChanges()
    }

    private fun collectBatteryChanges() = runBlocking<Unit> {
        val latest = MutableStateFlow<BatteryStatus?>(null)
        val collector = launch(Dispatchers.Default) { statusFlow(context).collect { latest.value = it.battery } }
        try {
            withTimeout(TIMEOUT_MS) { latest.first { it != null } }
            shell("dumpsys battery unplug")
            setBatteryLevel(41)
            withTimeout(TIMEOUT_MS) { latest.first { it?.level == 41 } }
            setBatteryLevel(42)
            val seen = withTimeout(TIMEOUT_MS) { latest.first { it?.level == 42 } }
            assertEquals(false, seen?.charging)
        } finally {
            collector.cancelAndJoin()
        }
    }

    /**
     * Any app's alarm counts, so the alarm is set the way another app would: the public SET_ALARM intent, with
     * the Clock UI skipped. The alarm is removed by its label afterwards, whatever the outcome.
     */
    @Test
    fun alarmAddedAndRemoved_isEmittedWithinFiveSeconds() = ActivityScenario.launch(MainActivity::class.java).use {
        runBlocking<Unit> {
            val latest = MutableStateFlow<StatusSnapshot?>(null)
            val collector = launch(Dispatchers.Default) { statusFlow(context).collect { latest.value = it } }
            try {
                val initial = withTimeout(TIMEOUT_MS) { latest.first { it != null } }
                assertEquals("rimuovi le sveglie dell'AVD: la prova parte senza prossima sveglia", null, initial?.nextAlarm)
                shell("am start -a android.intent.action.SET_ALARM --ei android.intent.extra.alarm.HOUR $ALARM_HOUR " +
                    "--ei android.intent.extra.alarm.MINUTES $ALARM_MINUTE --es android.intent.extra.alarm.MESSAGE $ALARM_LABEL " +
                    "--ez android.intent.extra.alarm.SKIP_UI true")
                val seen = withTimeout(TIMEOUT_MS) { latest.first { it?.nextAlarm != null } }
                assertEquals(ALARM_HOUR, seen?.nextAlarm?.hour)
                assertEquals(ALARM_MINUTE, seen?.nextAlarm?.minute)
                assertTrue(StatusFormat.format(seen!!.now, seen.battery, seen.nextAlarm).contains(" sv "))
                dismissAlarm()
                withTimeout(TIMEOUT_MS) { latest.first { it?.nextAlarm == null } }
            } finally {
                dismissAlarm()
                collector.cancelAndJoin()
            }
        }
    }

    private fun dismissAlarm() {
        shell("am start -a android.intent.action.DISMISS_ALARM --es android.intent.extra.alarm.SEARCH_MODE android.label " +
            "--es android.intent.extra.alarm.MESSAGE $ALARM_LABEL")
    }

    private companion object {
        const val ALARM_HOUR = 7
        const val ALARM_MINUTE = 30
        const val ALARM_LABEL = "p13test"
        const val TIMEOUT_MS = 5_000L
    }
}
