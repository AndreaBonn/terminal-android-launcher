package com.github.terminallauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

const val SUGGESTIONS_TAG = "terminal-suggestions"
private val CHIP_MIN_HEIGHT = 44.dp

/** Up to five candidates above the prompt: tap completes, double tap on the only one opens it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SuggestionRow(candidates: List<String>, onPick: (String) -> Unit, onOpen: (String) -> Unit) {
    if (candidates.isEmpty()) return
    val colors = TerminalPalette.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag(SUGGESTIONS_TAG),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        candidates.forEach { candidate ->
            Row(
                Modifier.heightIn(min = CHIP_MIN_HEIGHT)
                    .border(1.dp, colors.accent)
                    .combinedClickable(onClick = { onPick(candidate) }, onDoubleClick = { onOpen(candidate) })
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Text(candidate, style = inputStyle()) }
        }
    }
}

/** Hardware keyboard: Enter runs, Tab completes, Up and Down walk the history. */
fun terminalKeys(viewModel: TerminalViewModel): (KeyEvent) -> Boolean = { event ->
    if (event.type != KeyEventType.KeyDown) {
        false
    } else {
        when (event.key) {
            Key.Enter, Key.NumPadEnter -> true.also { viewModel.submit() }
            Key.Tab -> true.also { viewModel.complete() }
            Key.DirectionUp -> true.also { viewModel.historyUp() }
            Key.DirectionDown -> true.also { viewModel.historyDown() }
            else -> false
        }
    }
}
