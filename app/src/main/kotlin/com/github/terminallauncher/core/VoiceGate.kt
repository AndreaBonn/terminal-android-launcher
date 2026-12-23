package com.github.terminallauncher.core

/** What to do with a line the mic heard. */
sealed interface VoiceAction {
    /** Submit it as if typed and sent. */
    data class Run(val line: String) : VoiceAction

    /** Put it in the prompt; the user reads it and presses Enter. */
    data class Fill(val line: String) : VoiceAction

    /** Nothing was heard. */
    data object Ignore : VoiceAction
}

/**
 * Decides whether a recognized line runs at once (answer Q2), by [QuickRun]: a misheard word must never
 * uninstall or remove something.
 */
object VoiceGate {
    private const val TRAILING_PUNCTUATION = ".,;:!?"

    fun decide(heard: String): VoiceAction {
        val line = heard.trim().trimEnd { it in TRAILING_PUNCTUATION }.trim()
        if (line.isEmpty()) return VoiceAction.Ignore
        return if (QuickRun.runsAtOnce(line)) VoiceAction.Run(line) else VoiceAction.Fill(line)
    }
}

/**
 * Lines that may run without Enter, from the mic or from a tapped chip: only commands that open or show
 * something. Anything that changes the phone or the launcher, or that the parser rejects, waits for Enter.
 * A closed list, so a new command waits by default.
 */
object QuickRun {
    fun runsAtOnce(line: String): Boolean = when (val command = CommandParser.parse(line)) {
        is Command.Open, is Command.Settings, is Command.Help, is Command.Info -> true
        is Command.ListApps, Command.History, Command.Favorites, Command.Voice -> true
        is Command.Widget -> command.action == WidgetAction.Toggle || command.action == WidgetAction.Status
        else -> false
    }
}
