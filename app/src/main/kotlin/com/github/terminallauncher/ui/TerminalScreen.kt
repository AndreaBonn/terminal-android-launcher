package com.github.terminallauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.terminallauncher.core.TerminalLine
import com.github.terminallauncher.core.Themes

const val INPUT_TAG = "terminal-input"
const val SCROLLBACK_TAG = "terminal-scrollback"

@Composable
fun TerminalScreen(viewModel: TerminalViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val theme = Themes.byName(settings.theme) ?: Themes.DEFAULT
    // Read here so a `prompt` change recomposes the input line even when nothing else changed
    val prompt = viewModel.promptText()
    CompositionLocalProvider(TerminalPalette provides colorsOf(theme)) { TerminalContent(viewModel, prompt) }
}

@Composable
private fun TerminalContent(viewModel: TerminalViewModel, prompt: String) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val colors = TerminalPalette.current
    // Home screen: Back has nowhere to go, so it is consumed instead of closing the launcher
    BackHandler(enabled = true) {}
    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().padding(8.dp)) {
        Scrollback(ui.lines, ui.scrollRequest, Modifier.weight(1f))
        SuggestionRow(ui.suggestions, viewModel::pick, viewModel::pickAndSubmit)
        PromptInput(prompt, ui.input, ui.focusRequest, viewModel)
    }
}

@Composable
private fun Scrollback(lines: List<TerminalLine>, scrollRequest: Int, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(scrollRequest, lines.size) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }
    LazyColumn(modifier.fillMaxWidth().testTag(SCROLLBACK_TAG), state = listState) {
        itemsIndexed(lines) { _, line -> Text(line.text, style = lineStyle(line.kind)) }
    }
}

@Composable
private fun PromptInput(prompt: String, text: String, focusRequest: Int, viewModel: TerminalViewModel) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = TerminalPalette.current
    LaunchedEffect(focusRequest) {
        focus.requestFocus()
        keyboard?.show()
    }
    Row(Modifier.fillMaxWidth()) {
        Text("$prompt ", style = promptStyle())
        BasicTextField(
            value = text,
            onValueChange = viewModel::onInputChange,
            singleLine = true,
            textStyle = inputStyle(),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(onGo = { viewModel.submit() }),
            modifier = Modifier.weight(1f).focusRequester(focus).onPreviewKeyEvent(terminalKeys(viewModel))
                .testTag(INPUT_TAG),
        )
    }
}
