package com.github.terminallauncher.ui

import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.waitFor
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The terminal is always dark, so system bar icons must be light even when the system theme is light. */
class SystemBarsTest {
    private var originalMode = ""
    private var scenario: ActivityScenario<MainActivity>? = null

    private fun nightMode() = shell("cmd uimode night").substringAfter("Night mode:").trim()

    @Before
    fun lightSystemTheme() {
        originalMode = nightMode()
        // Before the launch: the activity must be created already under the light theme
        shell("cmd uimode night no")
        assertTrue("night mode not applied", waitFor(TIMEOUT_MS) { nightMode() == "no" })
    }

    @After
    fun restoreTheme() {
        scenario?.close()
        if (originalMode.isNotEmpty()) shell("cmd uimode night $originalMode")
    }

    @Test
    fun systemBars_useLightIcons() {
        val launched = ActivityScenario.launch(MainActivity::class.java).also { scenario = it }
        var lightStatus = true
        var lightNavigation = true
        launched.onActivity { activity ->
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            lightStatus = controller.isAppearanceLightStatusBars
            lightNavigation = controller.isAppearanceLightNavigationBars
        }
        assertFalse("dark status bar icons", lightStatus)
        assertFalse("dark navigation bar icons", lightNavigation)
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
