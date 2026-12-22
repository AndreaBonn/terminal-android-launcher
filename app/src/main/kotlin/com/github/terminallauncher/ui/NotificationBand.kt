package com.github.terminallauncher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.terminallauncher.core.AppGlyphs
import com.github.terminallauncher.core.NotificationRow
import com.github.terminallauncher.core.NotificationRows
import com.github.terminallauncher.core.OpenOutcome

const val NOTIFICATION_BAND_TAG = "terminal-notifications"
private val ROW_MIN_HEIGHT = 44.dp
private const val OPEN_LABEL = "apri notifica"

/** [text] with each app glyph drawn by the icon font and everything else by the terminal font. */
internal fun withIcons(text: String): AnnotatedString = buildAnnotatedString {
    text.forEach { char ->
        if (AppGlyphs.isGlyph(char)) withStyle(SpanStyle(fontFamily = IconFont)) { append(char) } else append(char)
    }
}

/** One touchable line per conversation under the status line; nothing, not even a gap, when there are none. */
@Composable
fun NotificationBand(rows: List<NotificationRow>, onTap: (NotificationRow) -> Unit) {
    if (rows.isEmpty()) return
    Column(Modifier.fillMaxWidth().testTag(NOTIFICATION_BAND_TAG)) {
        rows.forEach { row ->
            // The `+N altre` line stands for no notification, so it is text, not a target
            val tappable = row.keys.isNotEmpty()
            val target = if (tappable) Modifier.clickable { onTap(row) } else Modifier
            Row(
                Modifier.fillMaxWidth().heightIn(min = ROW_MIN_HEIGHT).then(target)
                    // TalkBack reads the app's name, not the two-letter code drawn on screen
                    .clearAndSetSemantics {
                        contentDescription = row.description
                        if (tappable) {
                            role = Role.Button
                            onClick(label = OPEN_LABEL) { onTap(row); true }
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(remember(row.display) { withIcons(row.display) }, style = inputStyle(), maxLines = 1, overflow = TextOverflow.Clip)
            }
        }
    }
}

/** The band as the screen shows it: rows built for the width at hand, a tap reported back when it found nothing to open. */
@Composable
fun NotificationBandHost(controller: NotificationController, onFailed: (OpenOutcome) -> Unit) {
    val facts by controller.facts.collectAsStateWithLifecycle()
    val measurer = rememberTextMeasurer()
    val style = inputStyle()
    val charWidth = remember(measurer, style) { measurer.measure("M", style).size.width.coerceAtLeast(1) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = constraints.maxWidth / charWidth
        val rows = remember(facts, columns) { NotificationRows.build(facts, columns) }
        NotificationBand(rows) { row -> controller.tap(row)?.takeIf { it != OpenOutcome.OPENED }?.let(onFailed) }
    }
}
