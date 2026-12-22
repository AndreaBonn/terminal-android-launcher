package com.github.terminallauncher.platform

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Home key can be lost: Chrome's first run and the App info trampoline of Settings start an activity of their
 * own a few tens of ms after the key, and that start lands on top of Home (measured in the full suite, B5).
 */
class PressHomeTest {
    @After
    fun backHome() {
        pressHomeAndWait()
    }

    private fun top() = shell("dumpsys activity activities").lineSequence().firstOrNull { "topResumedActivity" in it }.orEmpty()

    @Test
    fun pressHomeAndWait_whenALateStartCoversTheFirstPress_pressesAgainUntilHomeIsOnTop() {
        shell("am start -n com.android.settings/.Settings")
        assertTrue("settings not in front: ${top()}", waitFor(5_000L) { "com.android.settings" in top() })
        var presses = 0
        pressHomeAndWait(timeoutMs = 20_000L) {
            presses++
            // First press: the key is overtaken by a start that lands after it; the second one is the real key
            if (presses == 1) shell("am start -n com.android.settings/.Settings\\\$WifiSettingsActivity") else shell("input keyevent KEYCODE_HOME")
        }
        assertEquals(2, presses)
        assertTrue("Home not on top: ${top()}", homePackage().orEmpty() in top())
    }

    @Test
    fun pressHomeAndWait_whenHomeIsAlreadyOnTop_pressesNothing() {
        pressHomeAndWait()
        var presses = 0
        pressHomeAndWait { presses++ }
        assertEquals(0, presses)
    }
}
