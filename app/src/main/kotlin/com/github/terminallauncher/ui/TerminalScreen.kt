package com.github.terminallauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.time.LocalTime
import com.github.terminallauncher.core.Chip
import com.github.terminallauncher.core.LineAction
import com.github.terminallauncher.core.NotificationCommands
import com.github.terminallauncher.core.PromptFormat
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.TerminalLine
import com.github.terminallauncher.core.Themes

const val INPUT_TAG = "terminal-input"
const val SCROLLBACK_TAG = "terminal-scrollback"

@Composable
fun TerminalScreen(
    viewModel: TerminalViewModel,
    animationsEnabled: Boolean = true,
    clock: () -> LocalTime = LocalTime::now,
    status: String? = null,
    notifications: NotificationController? = null,
    agenda: AgendaView? = null,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val theme = Themes.byName(settings.theme) ?: Themes.DEFAULT
    // A tick at each minute boundary keeps {ora} current while nothing else recomposes the screen
    val now by produceState(clock()) {
        while (true) {
            delay(millisToNextMinute(value))
            value = clock()
        }
    }
    val prompt = PromptFormat.render(settings.prompt, now, settings.user, viewModel.host)
    CompositionLocalProvider(TerminalPalette provides colorsOf(theme)) {
        TerminalContent(viewModel, prompt, animationsEnabled, status, notifications, agenda)
    }
}

@Composable
private fun TerminalContent(
    viewModel: TerminalViewModel,
    prompt: String,
    animationsEnabled: Boolean,
    status: String?,
    notifications: NotificationController?,
    agenda: AgendaView?,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val colors = TerminalPalette.current
    LaunchedEffect(Unit) {
        if (animationsEnabled && BootGate.claim()) viewModel.startBoot()
    }
    // Home screen: Back has nowhere to go from the terminal, so it is consumed instead of closing the launcher;
    // from the widget page it goes back to the terminal
    BackHandler(enabled = true, onBack = viewModel::showTerminal)
    Box(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().padding(8.dp)) {
        Pages(
            viewModel, PagesView(ui.widgetPage, WidgetPagesState.pageCount(ui.widgetSlots), animationsEnabled),
            terminal = { TerminalPage(viewModel, ui, TerminalLook(prompt, animationsEnabled, status, agenda), notifications) },
            widgets = { index -> WidgetPane(ui.widgetSlots, index, WidgetPaneActions(viewModel::addWidgetFromPage, viewModel::fillWidgetFromPage)) },
        )
    }
}

/** How the terminal page is dressed: the rendered prompt, whether the cursor may blink, the status line, the next event. */
private data class TerminalLook(val prompt: String, val animationsEnabled: Boolean, val status: String?, val agenda: AgendaView?)

@Composable
private fun TerminalPage(viewModel: TerminalViewModel, ui: TerminalUiState, look: TerminalLook, notifications: NotificationController?) {
    Column(Modifier.fillMaxSize()) {
        StatusLine(look.status)
        notifications?.let { NotificationBandHost(it) { outcome -> NotificationCommands.failure(outcome)?.let { viewModel.report(Reply.error(it)) } } }
        look.agenda?.let { AgendaLine(it) }
        if (ui.booting) BootTyping(viewModel::finishBoot)
        Scrollback(ui.lines, ui.scrollRequest, viewModel::tapRow, Modifier.weight(1f))
        SuggestionRow(ui.chips.ifEmpty { ui.suggestions.map { Chip(it) } }, viewModel::tapChip)
        PromptInput(PromptLine(look.prompt, ui.input, ui.ghost, ui.focusRequest, look.animationsEnabled), viewModel)
    }
}

@Composable
private fun Scrollback(lines: List<TerminalLine>, scrollRequest: Int, onTap: (LineAction) -> Unit, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(scrollRequest, lines.size) {
        // scrollToItem forces a remeasure of the list. This effect can be started while the pager is measuring (it
        // subcomposes the terminal page inside its measure pass) and, where the dispatcher resumes inline as the
        // instrumented-test one does, the remeasure then lands inside that measure: "performMeasureAndLayout called
        // during measure layout". Waiting for the frame moves the scroll out of any measure pass.
        withFrameNanos { }
        if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }
    KeepNewestInView(listState)
    // One measure for every icon: app lines all use the output style, so they share the height of a text line
    val iconPx = rememberTextMeasurer().measure("M", lineStyle(LineKind.OUTPUT)).size.height
    LazyColumn(modifier.fillMaxWidth().testTag(SCROLLBACK_TAG), state = listState) {
        itemsIndexed(lines) { _, line -> ScrollbackLine(line, iconPx, onTap) }
    }
}

/**
 * Space taken from below after the list scrolled (the keyboard opening again on the way back from another app,
 * the widget panel appearing or growing) would push the newest lines out of view: when the list was at its end,
 * it goes back there. A user reading older lines is left where they are.
 */
@Composable
private fun KeepNewestInView(listState: LazyListState) {
    LaunchedEffect(listState) {
        var height = 0
        var atEnd = true
        snapshotFlow { listState.layoutInfo.viewportSize.height to !listState.canScrollForward }.collect { (now, end) ->
            val count = listState.layoutInfo.totalItemsCount
            val follow = now < height && atEnd && count > 0
            if (follow) listState.scrollToItem(count - 1)
            height = now
            // The keyboard opens in several steps: the next one may come before the layout that shows the end
            atEnd = end || follow
        }
    }
}

/**
 * A command line, not prose: no capitals, no autocorrect, Enter runs it. Password is the only type that drops
 * Gboard's word bar (Ascii, Text and Uri kept it beside the chips, seen on the AVD), and the keyboard stops
 * learning what is typed. The text stays visible: no visualTransformation, and accessibility does not read the
 * field as a password.
 */
private val TERMINAL_KEYBOARD = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Password,
    imeAction = ImeAction.Go,
)

/** What the input line shows: prompt, typed text, dimmed completion, focus request counter, whether the cursor may blink. */
private data class PromptLine(val prompt: String, val text: String, val ghost: String, val focusRequest: Int, val blinking: Boolean)

/**
 * Prompt and field read like a terminal line: the field sits beside the prompt while it has room for
 * [INPUT_MIN_CHARS], under it otherwise, and a long command wraps instead of scrolling sideways.
 */
@Composable
private fun PromptInput(line: PromptLine, viewModel: TerminalViewModel) {
    val measurer = rememberTextMeasurer()
    val charWidth = measurer.measure("M", inputStyle()).size.width
    val prompt = "${line.prompt} "
    val promptWidth = measurer.measure(prompt, promptStyle()).size.width
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f).padding(end = INPUT_BUTTON_GAP)) {
            // Decided before layout, not by a flow layout: the field reports its text layout into state, and a
            // layout that measures it twice with different widths recomposes forever
            if (promptWidth + charWidth * INPUT_MIN_CHARS <= constraints.maxWidth) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(prompt, style = promptStyle())
                    InputField(line, viewModel, charWidth.toFloat(), Modifier.weight(1f))
                }
            } else {
                Column {
                    Text(prompt, style = promptStyle())
                    InputField(line, viewModel, charWidth.toFloat(), Modifier.fillMaxWidth())
                }
            }
        }
        HistoryButton(viewModel::historyUp)
        CompleteButton(line.text, line.ghost, viewModel::complete)
        MicButton(viewModel.voice)
    }
}

@Composable
private fun InputField(line: PromptLine, viewModel: TerminalViewModel, charWidth: Float, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = TerminalPalette.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val measurer = rememberTextMeasurer()
    val cursorVisible = rememberCursorVisible(line.blinking, restartKey = line.text)
    var edited by remember { mutableStateOf(TextFieldValue()) }
    val field = fieldFor(line.text, edited)
    LaunchedEffect(line.focusRequest) {
        focus.requestFocus()
        keyboard?.show()
    }
    BasicTextField(
        value = field,
        // Wrapping needs a multi-line field: a newline (Enter on a keyboard that inserts it, a pasted line) runs
        onValueChange = { value -> edited = value; onTyped(value.text, viewModel) },
        singleLine = false,
        textStyle = inputStyle(),
        // The thin system caret is hidden; blockCursor draws the terminal block instead
        cursorBrush = SolidColor(Color.Transparent),
        onTextLayout = { layout = it },
        keyboardOptions = TERMINAL_KEYBOARD,
        keyboardActions = KeyboardActions(onGo = { viewModel.submit() }),
        modifier = modifier.focusRequester(focus).onPreviewKeyEvent(terminalKeys(viewModel))
            // Clipped before both drawings: neither cursor nor ghost may paint over [↑], [→] and the mic button
            .clipToBounds()
            .blockCursor(BlockCursor(layout, field.selection.end, charWidth, colors.accent, cursorVisible))
            .ghostText(GhostText(layout, line.ghost, inputStyle().copy(color = colors.hint), measurer))
            .testTag(INPUT_TAG),
    )
}

/**
 * The field keeps the caret the user placed while the text is the one they typed. Text set from outside (a
 * recalled command, a completion, a tapped chip, the line cleared after Enter) starts with the caret at its end,
 * as in a shell.
 */
private fun fieldFor(text: String, edited: TextFieldValue): TextFieldValue =
    if (edited.text == text) edited else TextFieldValue(text, TextRange(text.length))

private fun onTyped(text: String, viewModel: TerminalViewModel) {
    if ('\n' !in text) return viewModel.onInputChange(text)
    // One line per Enter, as a shell would: what follows the first newline of a paste is dropped
    viewModel.onInputChange(text.substringBefore('\n'))
    viewModel.submit()
}

/** Characters the field keeps beside the prompt before moving under it. */
private const val INPUT_MIN_CHARS = 16
private val INPUT_BUTTON_GAP = 8.dp

private const val MILLIS_PER_MINUTE = 60_000L
private const val NANOS_PER_MILLI = 1_000_000L
private const val MILLIS_PER_SECOND = 1_000L

/** Milliseconds from [time] to the next minute boundary, at least 1. */
private fun millisToNextMinute(time: LocalTime): Long {
    val intoMinute = time.second * MILLIS_PER_SECOND + time.nano / NANOS_PER_MILLI
    return (MILLIS_PER_MINUTE - intoMinute).coerceAtLeast(1)
}
