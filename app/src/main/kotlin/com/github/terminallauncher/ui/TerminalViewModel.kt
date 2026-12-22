package com.github.terminallauncher.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.github.terminallauncher.core.AliasBook
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.BootSequence
import com.github.terminallauncher.core.Chip
import com.github.terminallauncher.core.CommandHandler
import com.github.terminallauncher.core.CommandMemory
import com.github.terminallauncher.core.Completer
import com.github.terminallauncher.core.Contact
import com.github.terminallauncher.core.HistoryStore
import com.github.terminallauncher.core.HostName
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.QuickRun
import com.github.terminallauncher.core.PromptFormat
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.Scrollback
import com.github.terminallauncher.core.SettingsControl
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
    /** Empty without the permission: names are only offered when the contacts may be read. */
    val contacts: () -> List<Contact> = { emptyList() },
    val widgetSlots: () -> List<WidgetSlot> = { emptyList() },
    /** Drops widgets whose app was uninstalled; returns a line for each one dropped. */
    val pruneWidgets: () -> List<String> = { emptyList() },
    val voice: VoiceDeps = VoiceDeps(),
    val history: HistoryStore = HistoryStore.None,
    val settingsControl: SettingsControl? = null,
    val deviceName: () -> String? = { null },
)

/**
 * `scrollRequest` grows each time the view must jump to the newest line; `focusRequest` each time the prompt
 * must take focus and open the keyboard again (Home pressed while the launcher is in front).
 */
data class TerminalUiState(
    val lines: List<TerminalLine> = emptyList(),
    val input: String = "",
    val suggestions: List<String> = emptyList(),
    /** Chips a reply asked for (`rm alert`): drawn instead of the suggestions until the next key press. */
    val chips: List<Chip> = emptyList(),
    val scrollRequest: Int = 0,
    val focusRequest: Int = 0,
    val booting: Boolean = false,
    val widgetsVisible: Boolean = false,
    val widgetSlots: List<WidgetSlot> = emptyList(),
    val systemScreen: SystemScreen? = null,
    /** The rest of the name the completion would write, drawn dimmed after the cursor (empty when none). */
    val ghost: String = "",
)

class TerminalViewModel(
    private val handler: CommandHandler,
    private val apps: () -> List<AppEntry>,
    val settings: StateFlow<LauncherSettings> = MutableStateFlow(LauncherSettings()),
    private val extras: TerminalExtras = TerminalExtras(),
) : ViewModel() {
    // Loaded before the first state, so the chips of the empty prompt show the saved history at once
    private val memory = CommandMemory(extras.history)
    private val state = MutableStateFlow(TerminalUiState(widgetSlots = extras.widgetSlots(), suggestions = suggestionsFor("")))
    val ui: StateFlow<TerminalUiState> = state.asStateFlow()
    /** The device name as the prompt draws it; read once, the name does not change while the launcher runs. */
    val host: String = HostName.normalize(extras.deviceName())
    private val nameQuestion = NameQuestionController(extras.settingsControl, extras.aliasNames, settings.value.userAsked)
    private var pendingRequest: UiEffect.SystemRequest? = null
    val voice = VoiceController(extras.voice, ::onVoiceStep)

    fun onInputChange(text: String) {
        if (state.value.booting) finishBoot()
        state.update { it.copy(input = text, suggestions = suggestionsFor(text), chips = emptyList(), ghost = ghostFor(text)) }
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
        // The answer to the first-start question is not a command: it skips history and the dispatcher
        val answered = nameQuestion.answer(line)
        if (answered == null) memory.add(line)
        val reply = answered ?: handler.handle(line, memory.entries)
        // A reply that opens with an error failed; a later error line is a warning on a command that worked.
        // `cronologia pulisci` is not settled: it would be written to the file it is about to empty
        if (answered == null && reply.effect != UiEffect.ClearHistory) memory.settle(line, hasFailed = reply.lines.firstOrNull()?.kind == LineKind.ERROR)
        state.update {
            val base = if (reply.clearScreen) emptyList() else Scrollback.append(it.lines, listOf(echo))
            it.copy(lines = base, input = "", suggestions = suggestionsFor(""), chips = emptyList(), ghost = "")
        }
        show(reply)
    }

    /** The user answered the system screen the last reply asked for. */
    fun onSystemResult(accepted: Boolean) {
        val request = pendingRequest ?: return
        pendingRequest = null
        show(request.onResult(accepted))
    }

    /** A line from outside the prompt, e.g. a tap on the notification band that found nothing to open. */
    fun report(reply: Reply) = show(reply)

    /** The Activity has opened the requested screen; it must not open it again on recomposition. */
    fun onSystemScreenOpened() = state.update { it.copy(systemScreen = null) }

    private fun show(reply: Reply) {
        if (reply.chips.isNotEmpty()) state.update { it.copy(chips = reply.chips) }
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
            UiEffect.ShowWidgetPage -> state.update { it.copy(widgetsVisible = true) }
            UiEffect.ClearHistory -> clearHistory()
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
        nameQuestion.closeForCommand()
        state.update { it.copy(input = line) }
        submit()
        if (typed.isNotBlank()) onInputChange(typed)
    }

    /** Decision N1: the spoken line waits in the prompt; what the user had typed is one Up away in the history. */
    private fun fillSpoken(line: String) {
        val typed = state.value.input
        if (typed.isNotBlank()) memory.add(typed).also { memory.settle(typed, hasFailed = false) }
        onInputChange(line)
        state.update { it.copy(focusRequest = it.focusRequest + 1) }
    }

    private fun clearHistory() {
        val cleared = memory.clear()
        state.update { it.copy(suggestions = suggestionsFor(it.input)) }
        show(if (cleared) Reply.text(Messages.HISTORY_CLEARED) else Reply.error(Messages.HISTORY_NOT_CLEARED))
    }

    override fun onCleared() = voice.close()

    /** The app catalog changed (install, uninstall, profile paused): the chips of the typed text follow it. */
    fun onAppsChanged() = state.update { it.copy(suggestions = suggestionsFor(it.input), ghost = ghostFor(it.input)) }

    fun complete() = onInputChange(Completer.complete(state.value.input, apps(), extras.aliasNames(), extras.contacts()).text)

    /** What [complete] would add to [text], when it only extends it: the zsh-style suggestion after the cursor. */
    private fun ghostFor(text: String): String {
        if (text.isBlank()) return ""
        val completed = Completer.complete(text, apps(), extras.aliasNames(), extras.contacts()).text
        val extends = completed.length > text.length && completed.startsWith(text, ignoreCase = true)
        return if (extends) completed.substring(text.length) else ""
    }

    /** Chip tapped: the candidate replaces the word being typed. */
    fun pick(candidate: String) = onInputChange(Completer.replaceWord(state.value.input, candidate))

    /** Chip tapped: the candidate replaces the word being typed, and the line runs if it only opens or shows. */
    fun tapChip(candidate: String) {
        pick(candidate)
        if (QuickRun.runsAtOnce(state.value.input)) submit()
    }

    fun historyUp() = memory.up()?.let(::onInputChange)

    fun historyDown() = memory.down()?.let(::onInputChange)

    init {
        reportGoneWidgets()
        reportShadowedAliases()
        askName()
    }

    /** First start after the update: the next line typed is the answer (Invio vuoto = salta), asked once. */
    private fun askName() {
        if (!nameQuestion.open) return
        show(Reply.text(Messages.ASK_NAME))
    }

    /** Once at start: an alias saved before its name became a command never runs, and the user is told how to fix it. */
    private fun reportShadowedAliases() {
        val shadowed = AliasBook.shadowedBy(extras.aliasNames())
        if (shadowed.isNotEmpty()) show(Reply.text(*shadowed.map(Messages::aliasShadowed).toTypedArray()))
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

    /** The prompt takes focus and opens the keyboard (asked by the terminal page once it is on screen again). */
    fun requestFocus() = state.update { it.copy(focusRequest = it.focusRequest + 1) }

    /** The pager settled on a page (a swipe or a request from here). */
    fun onPage(widgets: Boolean) = state.update {
        when {
            it.widgetsVisible == widgets -> it
            widgets -> it.copy(widgetsVisible = true)
            else -> it.copy(widgetsVisible = false)
        }
    }

    /** Back: from the widget page to the terminal; on the terminal there is nowhere to go. */
    fun showTerminal() = onPage(widgets = false)

    private fun homeState() = state.update {
        it.copy(
            widgetsVisible = false,
            input = "",
            suggestions = suggestionsFor(""),
            scrollRequest = it.scrollRequest + 1,
            // From the widget page the prompt is off screen: Pages asks for focus once the terminal has arrived
            focusRequest = if (it.widgetsVisible) it.focusRequest else it.focusRequest + 1,
        )
    }

    /** The prompt as drawn now: the `prompt` setting with {utente} and {ora} filled in. */
    fun promptText(): String = PromptFormat.render(settings.value.prompt, LocalTime.now(), settings.value.user, host)

    /** Empty input: the most recent distinct commands, newest first. Otherwise: completion candidates. */
    private fun suggestionsFor(text: String): List<String> =
        if (text.isBlank()) {
            memory.recent(Completer.MAX_CANDIDATES)
        } else {
            Completer.complete(text, apps(), extras.aliasNames(), extras.contacts()).candidates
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
