package com.github.terminallauncher.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.github.terminallauncher.core.CalendarEvent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

class AgendaLineTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 22, 10, 0)
    private val dentist = LocalDateTime.of(2026, 12, 22, 15, 30).let { CalendarEvent("Dentista", it, it.plusHours(1), false) }

    @Test
    fun theLine_isDrawnShort_butReadByAScreenReaderInFull() {
        compose.setContent { AgendaLine(AgendaView(listOf(dentist), now)) }
        val config = compose.onNodeWithTag(AGENDA_TAG).fetchSemanticsNode().config
        assertEquals("ev 15:30 Dentista", config[SemanticsProperties.Text].joinToString { it.text })
        assertEquals(listOf("prossimo evento Dentista alle 15:30"), config[SemanticsProperties.ContentDescription])
    }
}
