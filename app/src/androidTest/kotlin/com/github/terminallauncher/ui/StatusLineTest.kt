package com.github.terminallauncher.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsProperties
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.waitFor
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class StatusLineTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun statusText(): String = compose.onNodeWithTag(STATUS_TAG).fetchSemanticsNode()
        .config[SemanticsProperties.Text].joinToString { it.text }

    @Before
    fun fixBatteryLevel() {
        shell("dumpsys battery set level $LEVEL")
    }

    @After
    fun resetBattery() {
        shell("dumpsys battery reset")
    }

    @Test
    fun statusLine_showsFixedBatteryLevelAndCurrentHour() {
        val shown = waitFor(TIMEOUT_MS) { statusText().contains("$LEVEL%") }
        assertTrue(diagnosis(), shown)
        // The clock is not injectable through MainActivity: accept the hour read just before and just after
        val before = LocalTime.now().format(HOUR)
        val text = statusText()
        val after = LocalTime.now().format(HOUR)
        assertTrue(text, text.startsWith(before) || text.startsWith(after))
        assertTrue(text, Regex("^\\d{2}:\\d{2}  .+  $LEVEL%\\+?$").matches(text))
    }

    /** What the status line, the activity and the battery service looked like when the level did not show. */
    private fun diagnosis(): String {
        val state = compose.activityRule.scenario.state
        val top = shell("dumpsys activity activities").lines().firstOrNull { "topResumedActivity" in it }?.trim()
        val level = shell("dumpsys battery").lines().firstOrNull { it.trim().startsWith("level:") }?.trim()
        return "status='${statusText()}' activity=$state top=$top battery=$level"
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val LEVEL = 37
        val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:")
    }
}
