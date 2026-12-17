package com.github.terminallauncher.platform

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.core.BatteryStatus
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

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
