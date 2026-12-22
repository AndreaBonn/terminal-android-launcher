package com.github.terminallauncher.ui

import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.CommandMemory
import com.github.terminallauncher.core.Completer
import com.github.terminallauncher.core.CommandNames
import com.github.terminallauncher.core.Completion
import com.github.terminallauncher.core.CompletionSources
import com.github.terminallauncher.core.LineAction
import com.github.terminallauncher.core.QuickRun

/** The prompt line as the assist sees it: read it, replace it, send it. */
class InputLine(
    val read: () -> String,
    val write: (String) -> Unit,
    val submit: () -> Unit,
)

/** Chips, ghost text and completion of the prompt line; the ViewModel owns it and delegates to it. */
class InputAssist(
    private val memory: CommandMemory,
    private val apps: () -> List<AppEntry>,
    private val extras: TerminalExtras,
    private val line: InputLine,
) {
    /** Empty input: the most recent distinct commands, newest first. Otherwise: completion candidates. */
    fun suggestionsFor(text: String): List<String> =
        if (text.isBlank()) {
            memory.recent(Completer.MAX_CANDIDATES)
        } else {
            completion(text).candidates
        }

    /** What [complete] would add to [text], when it only extends it: the zsh-style suggestion after the cursor. */
    fun ghostFor(text: String): String {
        if (text.isBlank()) return ""
        val completed = completion(text).text
        val extends = completed.length > text.length && completed.startsWith(text, ignoreCase = true)
        return if (extends) completed.substring(text.length) else ""
    }

    fun complete() = line.write(completion(line.read()).text)

    /** Chip tapped: the candidate replaces the word being typed. */
    fun pick(candidate: String) = line.write(Completer.replaceWord(line.read(), candidate))

    /** Chip tapped: the candidate replaces the word being typed, and the line runs if it only opens or shows. */
    fun tapChip(candidate: String) {
        pick(candidate)
        if (QuickRun.runsAtOnce(line.read())) line.submit()
    }

    /** Row tapped: its command goes in the prompt, and runs at once when the row says so (decisions D4, D8). */
    fun tapRow(action: LineAction) {
        line.write(action.command)
        if (action.runsAtOnce) line.submit()
    }

    /** Widgets are read only for a `widget` line: listing providers asks the system, too slow for every key press. */
    private fun completion(text: String): Completion {
        val widgetLine = text.trimStart().startsWith(CommandNames.WIDGET, ignoreCase = true)
        val sources = CompletionSources(
            apps(), extras.aliasNames(), extras.contacts(),
            widgetSlots = if (widgetLine) extras.widgetSlots() else emptyList(),
            widgetProviders = if (widgetLine) extras.widgetProviders() else emptyList(),
        )
        return Completer.complete(text, sources)
    }
}
