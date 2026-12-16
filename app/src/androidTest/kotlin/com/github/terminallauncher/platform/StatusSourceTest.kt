package com.github.terminallauncher.platform

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusSourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun resetBattery() {
        shell("dumpsys battery reset")
    }

    @Test
    fun batteryLevelChange_isEmittedWithinFiveSeconds() = runBlocking {
        shell("dumpsys battery unplug")
        shell("dumpsys battery set level 41")
        withTimeout(TIMEOUT_MS) { statusFlow(context).first { it.battery?.level == 41 } }
        val seen = withTimeout(TIMEOUT_MS) {
            statusFlow(context).first { snapshot ->
                if (snapshot.battery?.level == 41) shell("dumpsys battery set level 42")
                snapshot.battery?.level == 42
            }
        }
        assertEquals(false, seen.battery?.charging)
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
