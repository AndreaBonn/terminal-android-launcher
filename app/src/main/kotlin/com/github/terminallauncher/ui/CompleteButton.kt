package com.github.terminallauncher.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp

const val COMPLETE_TAG = "terminal-complete"
const val COMPLETE_LABEL = "[→]"
private val COMPLETE_MIN_SIZE = 48.dp

/** The rest of the name the completion would write, and how to draw it after the typed text. */
data class GhostText(val layout: TextLayoutResult?, val text: String, val style: TextStyle, val measurer: TextMeasurer)

/** Draws [ghost] dimmed from the caret on, as zsh draws an autosuggestion; it is not part of the input. */
fun Modifier.ghostText(ghost: GhostText) = drawWithContent {
    drawContent()
    val layout = ghost.layout ?: return@drawWithContent
    if (ghost.text.isEmpty()) return@drawWithContent
    val caret = layout.getCursorRect(layout.layoutInput.text.length)
    drawText(ghost.measurer, ghost.text, topLeft = Offset(caret.left, caret.top), style = ghost.style)
}

/**
 * Accepts the dimmed completion, the touch twin of zsh's right arrow and of Tab on a hardware keyboard. It stays
 * in place when there is nothing to complete, dimmed and disabled, so the prompt never moves while typing.
 */
@Composable
fun CompleteButton(typed: String, ghost: String, onComplete: () -> Unit) {
    val colors = TerminalPalette.current
    val enabled = ghost.isNotEmpty()
    val color = if (enabled) colors.text else colors.hint
    Box(
        Modifier.padding(start = 4.dp).sizeIn(minWidth = COMPLETE_MIN_SIZE, minHeight = COMPLETE_MIN_SIZE)
            .border(1.dp, color)
            .testTag(COMPLETE_TAG)
            .clickable(enabled = enabled, onClick = onComplete)
            .clearAndSetSemantics {
                role = Role.Button
                // The ghost is only drawn: TalkBack hears what the button would write instead
                contentDescription = if (enabled) "completa in ${typed + ghost}" else "completa"
                if (enabled) onClick(label = "completa il nome") { onComplete(); true } else disabled()
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(COMPLETE_LABEL, style = inputStyle().copy(color = color)) }
}
