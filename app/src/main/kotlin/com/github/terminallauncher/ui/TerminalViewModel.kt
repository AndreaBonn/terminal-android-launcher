package com.github.terminallauncher.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.BootSequence
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.Completer
import com.github.terminallauncher.core.History
import com.github.terminallauncher.core.HistoryStore
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.PromptFormat
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.Scrollback
import com.github.terminallauncher.core.SystemScreen
import com.github.terminallauncher.core.UiEffect
import com.github.terminallauncher.core.VoiceAction
import com.github.terminallauncher.core.VoiceStep
import com.github.terminallauncher.core.WidgetSlot
import com.github.terminallauncher.core.TerminalLine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalTime

/** Read-only sources the screen shows besides apps and settings: alias names for completion, panel widgets. */
data class TerminalExtras(
    val aliasNames: () -> List<String> = { emptyList() },
    val widgetSlots: () -> List<WidgetSlot> = { emptyList() },
    /** Drops widgets whose app was uninstalled; returns a line for each one dropped. */
    val pruneWidgets: () -> List<String> = { emptyList() },
    val voice: VoiceDeps = VoiceDeps(),
    val history: HistoryStore = HistoryStore.None,
)

/**
 * `scrollRequest` grows each time the view must jump to the newest line; `focusRequest` each time the prompt
 * must take focus and open the keyboard again (Home pressed while the launcher is in front).
 */
data class TerminalUiState(
    val lines: List<TerminalLine> = emptyList(),
    val input: String = "",
    val suggestions: List<String> = emptyList(),
    val scrollRequest: Int = 0,
    val focusRequest: Int = 0,
    val booting: Boolean = false,
    val widgetsVisible: Boolean = false,
    val widgetSlots: List<WidgetSlot> = emptyList(),
    val systemScreen: SystemScreen? = null,
)

class TerminalViewModel(
    private val handler: CommandHandler,
    private val apps: () -> List<AppEntry>,
    val settings: StateFlow<LauncherSettings> = MutableStateFlow(LauncherSettings()),
    private val extras: TerminalExtras = TerminalExtras(),
) : ViewModel() {
    // Loaded before the first state, so the chips of the empty prompt show the saved history at once
    private var history = History(extras.history.load())
    private val state = MutableStateFlow(TerminalUiState(widgetSlots = extras.widgetSlots(), suggestions = suggestionsFor("")))
    val ui: StateFlow<TerminalUiState> = state.asStateFlow()
    private var pendingRequest: UiEffect.SystemRequest? = null
    val voice = VoiceController(extras.voice, ::onVoiceStep)

    fun onInputChange(text: String) {
        if (state.value.booting) finishBoot()
        state.update { it.copy(input = text, suggestions = suggestionsFor(text)) }
    }

    /** Starts the boot effect if `avvio si`; the screen calls it once per process, with animations on. */
    fun startBoot() {
        if (settings.value.bootEffect) state.update { it.copy(booting = true) }
    }

    /** Boot effect over (or skipped by a key press): its lines stay in the scrollback. */
    fun finishBoot() {
        if (!state.value.booting) return
        val lines = BootSequence.LINES.map { TerminalLine(it) }
        state.update { it.copy(booting = false, lines = Scrollback.append(lines, it.lines)) }
    }

    fun submit() {
        // Enter during the boot effect ends it first, so its lines stay above the reply
        finishBoot()
        val line = state.value.input
        // The echo shows the prompt the user saw while typing, even if this line changes it
        val echo = TerminalLine("${promptText()} $line", LineKind.ECHO)
        remember(line)
        val reply = handler.handle(line, history.entries)
        state.update {
            val base = if (reply.clearScreen) emptyList() else Scrollback.append(it.lines, listOf(echo))
            it.copy(lines = base, input = "", suggestions = suggestionsFor(""))
        }
        show(reply)
    }

    /** The user answered the system screen the last reply asked for. */
    fun onSystemResult(accepted: Boolean) {
        val request = pendingRequest ?: return
        pendingRequest = null
        show(request.onResult(accepted))
    }

    /** The Activity has opened the requested screen; it must not open it again on recomposition. */
    fun onSystemScreenOpened() = state.update { it.copy(systemScreen = null) }

    private fun show(reply: Reply) {
        state.update {
            val slots = extras.widgetSlots()
            it.copy(
                lines = Scrollback.append(it.lines, reply.lines),
                scrollRequest = it.scrollRequest + 1,
                widgetSlots = slots,
                // assets/plan.md: an added widget is shown in the panel, not left behind a hidden one
                widgetsVisible = it.widgetsVisible || slots.size > it.widgetSlots.size,
            )
        }
        when (val effect = reply.effect) {
            UiEffect.ToggleWidgets -> state.update { it.copy(widgetsVisible = !it.widgetsVisible) }
            is UiEffect.SystemRequest -> {
                // A request still waiting for its screen is cancelled, so its widget id is freed, not leaked
                pendingRequest?.let { stale -> pendingRequest = null; show(stale.onResult(false)) }
                pendingRequest = effect
                state.update { it.copy(systemScreen = effect.screen) }
            }
            null -> Unit
        }
    }

    /** Answer Q2: a heard line runs as if typed and sent, or waits in the prompt with the keyboard up. */
    private fun onVoiceStep(step: VoiceStep) {
        if (step.lines.isNotEmpty()) show(Reply.text(*step.lines.toTypedArray()))
        when (val action = step.action) {
            is VoiceAction.Run -> runSpoken(action.line)
            is VoiceAction.Fill -> fillSpoken(action.line)
            VoiceAction.Ignore, null -> Unit
        }
    }

    /** Decision N1: the spoken line runs; what the user had typed goes back in the prompt. */
    private fun runSpoken(line: String) {
        val typed = state.value.input
        state.update { it.copy(input = line) }
        submit()
        if (typed.isNotBlank()) onInputChange(typed)
    }

    /** Decision N1: the spoken line waits in the prompt; what the user had typed is one Up away in the history. */
    private fun fillSpoken(line: String) {
        val typed = state.value.input
        if (typed.isNotBlank()) remember(typed)
        onInputChange(line)
        state.update { it.copy(focusRequest = it.focusRequest + 1) }
    }

    /** Adds [line] to the history and writes it out, so chips and arrows survive a restart of the launcher. */
    private fun remember(line: String) {
        val before = history.entries
        history = history.add(line)
        // An empty line or a repeat leaves the entries as they were: no need to rewrite the file on every Enter
        if (history.entries == before) return
        // A failed write is logged by FileStore; the history keeps working in memory, so nothing is printed
        extras.history.save(history.entries)
    }

    override fun onCleared() = voice.close()

    /** The app catalog changed (install, uninstall, profile paused): the chips of the typed text follow it. */
    fun onAppsChanged() = state.update { it.copy(suggestions = suggestionsFor(it.input)) }

    fun complete() = onInputChange(Completer.complete(state.value.input, apps(), extras.aliasNames()).text)

    /** Chip tapped: the candidate replaces the word being typed. */
    fun pick(candidate: String) = onInputChange(Completer.replaceWord(state.value.input, candidate))

    /** Chip double-tapped while it is the only match: pick it and run the line. */
    fun pickAndSubmit(candidate: String) {
        if (state.value.suggestions.size != 1) return pick(candidate)
        pick(candidate)
        submit()
    }

    fun historyUp() = showHistory(history.up())

    fun historyDown() = showHistory(history.down())

    init {
        reportGoneWidgets()
    }

    /** Home pressed while already home: empty prompt, newest line in view, keyboard open again. */
    fun onHome() {
        reportGoneWidgets()
        homeState()
    }

    private fun reportGoneWidgets() {
        val gone = extras.pruneWidgets()
        if (gone.isNotEmpty()) show(Reply.text(*gone.toTypedArray()))
    }

    private fun homeState() = state.update {
        it.copy(
            input = "",
            suggestions = suggestionsFor(""),
            scrollRequest = it.scrollRequest + 1,
            focusRequest = it.focusRequest + 1,
        )
    }

    /** The prompt as drawn now: the `prompt` setting with {utente} and {ora} filled in. */
    fun promptText(): String = PromptFormat.render(settings.value.prompt, LocalTime.now())

    private fun showHistory(moved: History) {
        history = moved
        moved.current?.let(::onInputChange)
    }

    /** Empty input: the most recent distinct commands, newest first. Otherwise: completion candidates. */
    private fun suggestionsFor(text: String): List<String> =
        if (text.isBlank()) {
            history.entries.asReversed().distinct().take(Completer.MAX_CANDIDATES)
        } else {
            Completer.complete(text, apps(), extras.aliasNames()).candidates
        }

    class Factory(
        private val handler: CommandHandler,
        private val apps: () -> List<AppEntry>,
        private val settings: StateFlow<LauncherSettings>,
        private val extras: TerminalExtras,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TerminalViewModel(handler, apps, settings, extras) as T
    }

}
