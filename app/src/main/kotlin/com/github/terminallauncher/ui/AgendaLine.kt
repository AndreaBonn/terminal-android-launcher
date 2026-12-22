package com.github.terminallauncher.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.terminallauncher.core.Agenda
import com.github.terminallauncher.core.CalendarEvent
import java.time.LocalDateTime

const val AGENDA_TAG = "terminal-agenda"

/** The calendar as the screen needs it to draw the next-event line: the events held in memory and the minute shown. */
data class AgendaView(val events: List<CalendarEvent>, val now: LocalDateTime)

/** `ev 15:30 Dentista` under the status line and the notification band; nothing, not even a gap, when no event is near. */
@Composable
fun AgendaLine(view: AgendaView) {
    val measurer = rememberTextMeasurer()
    val style = inputStyle()
    val charWidth = remember(measurer, style) { measurer.measure("M", style).size.width.coerceAtLeast(1) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = constraints.maxWidth / charWidth
        val text = Agenda.nextLine(view.events, view.now, columns) ?: return@BoxWithConstraints
        val spoken = Agenda.describe(view.events, view.now).orEmpty()
        Text(
            text,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            // TalkBack reads the title and the time, not the `ev` abbreviation drawn on screen
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).semantics { contentDescription = spoken }.testTag(AGENDA_TAG),
        )
    }
}
