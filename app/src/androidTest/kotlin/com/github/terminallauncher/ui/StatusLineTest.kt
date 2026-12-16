package com.github.terminallauncher.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsProperties
import com.github.terminallauncher.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class StatusLineTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun statusText(): String = compose.onNodeWithTag(STATUS_TAG).fetchSemanticsNode()
        .config[SemanticsProperties.Text].joinToString { it.text }

    @Test
    fun statusLine_showsBatteryPercentAndCurrentHour() {
        compose.waitUntil(TIMEOUT_MS) { statusText().contains("%") }
        val hour = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:"))
        assertTrue(statusText(), statusText().startsWith(hour))
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
