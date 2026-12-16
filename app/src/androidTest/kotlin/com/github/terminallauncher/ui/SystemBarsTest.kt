package com.github.terminallauncher.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.platform.shell
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The terminal is always dark, so system bar icons must be light even when the system theme is light. */
class SystemBarsTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun lightSystemTheme() {
        shell("cmd uimode night no")
    }

    @After
    fun restoreTheme() {
        shell("cmd uimode night no")
    }

    @Test
    fun systemBars_useLightIcons() {
        compose.waitForIdle()
        compose.runOnUiThread {
            val window = compose.activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            assertFalse("dark status bar icons", controller.isAppearanceLightStatusBars)
            assertFalse("dark navigation bar icons", controller.isAppearanceLightNavigationBars)
        }
    }
}
