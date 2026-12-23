package com.github.terminallauncher.ui

import android.Manifest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.platform.CalendarFixture
import com.github.terminallauncher.platform.shell
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** The real Activity on the emulator with READ_CALENDAR granted and one event written through the shell. */
class AgendaScreenTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val calendar = CalendarFixture()
    private val start = Instant.now().plus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES)
    private val startText = LocalDateTime.ofInstant(start, ZoneId.systemDefault())

    private val prepare = object : ExternalResource() {
        override fun before() {
            shell("pm grant ${context.packageName} ${Manifest.permission.READ_CALENDAR}")
            calendar.create().addEvent("Dentista", start.toEpochMilli(), start.toEpochMilli() + HOUR_MS)
        }
    }
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(prepare).around(NameAsked.before(compose))

    @After
    fun removeCalendar() = calendar.remove()

    private fun agendaText(): String? = compose.onAllNodesWithTag(AGENDA_TAG).fetchSemanticsNodes().firstOrNull()
        ?.config?.get(SemanticsProperties.Text)?.joinToString { it.text }

    @Test
    fun theNextEventLine_showsTheEvent_andAgendaListsIt() {
        // Three hours ahead falls on tomorrow after 21:00, and the line names the day then
        val day = if (startText.toLocalDate() == LocalDate.now()) "" else "domani "
        val expected = "ev $day${startText.format(DateTimeFormatter.ofPattern("HH:mm"))} Dentista"
        compose.waitUntil(TIMEOUT_MS) { agendaText() == expected }
        assertEquals(expected, agendaText())
        val input = compose.onNodeWithTag(INPUT_TAG)
        input.performTextClearance()
        input.performTextInput("agenda")
        input.performImeAction()
        // Since T155 each row carries its number in front (`  1  HH:mm  Dentista`), which depends on the other events
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasText("  ${startText.format(DateTimeFormatter.ofPattern("HH:mm"))}  Dentista", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun theLine_followsTheCalendar_whenTheEventIsRemoved() {
        compose.waitUntil(TIMEOUT_MS) { agendaText() != null }
        calendar.remove()
        compose.waitUntil(TIMEOUT_MS) { agendaText() == null }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val HOUR_MS = 3_600_000L
    }
}
