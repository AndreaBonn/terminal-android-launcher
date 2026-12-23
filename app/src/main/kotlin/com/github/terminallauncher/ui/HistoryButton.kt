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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp

const val HISTORY_TAG = "terminal-history"
const val HISTORY_LABEL = "[↑]"
private val HISTORY_MIN_SIZE = 48.dp

/**
 * Touch twin of the up arrow of a hardware keyboard: each tap puts the previous command in the prompt, down to the
 * oldest, where it stays. With an empty history the tap does nothing.
 */
@Composable
fun HistoryButton(onPrevious: () -> Unit) {
    val colors = TerminalPalette.current
    Box(
        Modifier.padding(start = 4.dp).sizeIn(minWidth = HISTORY_MIN_SIZE, minHeight = HISTORY_MIN_SIZE)
            .border(1.dp, colors.text)
            .testTag(HISTORY_TAG)
            .clickable(onClick = onPrevious)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = "comando precedente"
                onClick(label = "mostra il comando precedente") { onPrevious(); true }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(HISTORY_LABEL, style = inputStyle().copy(color = colors.text)) }
}
