package com.github.terminallauncher.ui

import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.waitFor
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/**
 * Real Home-key path: the launcher holds the Home role and is opened by KEYCODE_HOME, so the second press
 * reaches onNewIntent of the same instance. A compose rule would start the activity in the instrumentation's
 * task instead, where the Home key creates a fresh instance and the bug cannot show.
 */
class KeyboardOnHomeTest {
    private fun keyboardShown() = shell("dumpsys input_method").contains("mInputShown=true")

    private fun launcherInFront() =
        shell("dumpsys window").lineSequence().any { it.contains("mCurrentFocus") && it.contains(PACKAGE) }

    @Test
    fun home_afterKeyboardDismissed_reopensIt() {
        shell("input keyevent KEYCODE_HOME")
        assertTrue("launcher not in front", waitFor(TIMEOUT_MS) { launcherInFront() })
        assertTrue("keyboard not shown at start", waitFor(TIMEOUT_MS) { keyboardShown() })
        shell("input keyevent KEYCODE_BACK")
        assertTrue("keyboard still shown after Back", waitFor(TIMEOUT_MS) { !keyboardShown() })
        shell("input keyevent KEYCODE_HOME")
        assertTrue("Home did not reopen the keyboard", waitFor(TIMEOUT_MS) { keyboardShown() })
    }

    companion object {
        private const val TIMEOUT_MS = 5_000L
        private const val PACKAGE = "com.github.terminallauncher"

        @JvmStatic
        @BeforeClass
        fun holdHomeRole() {
            shell("cmd role add-role-holder android.app.role.HOME $PACKAGE 0")
        }
    }
}
