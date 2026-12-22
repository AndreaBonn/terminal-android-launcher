package com.github.terminallauncher.core

enum class LineKind { ECHO, OUTPUT, ERROR }

/** Which app a line names, without Android types: `platform/` turns it back into an activity and a profile. */
data class AppRef(val packageName: String, val activityName: String, val userSerial: Long)

/**
 * What a tap on a line does: [command] is the text for the prompt, [runsAtOnce] says whether it is also submitted
 * (decided in `core/` by [TapRun]), [label] is what a screen reader says for the tap.
 */
data class LineAction(val command: String, val runsAtOnce: Boolean, val label: String)

/**
 * One line of the scrollback. ECHO is the prompt plus what the user typed; [app] is set on the lines of the app list;
 * [action] makes the line tappable.
 */
data class TerminalLine(
    val text: String,
    val kind: LineKind = LineKind.OUTPUT,
    val app: AppRef? = null,
    val action: LineAction? = null,
)

/** A system screen the Activity must open for a command to go on (widget bind permission, configuration). */
sealed interface SystemScreen {
    data class WidgetBind(val appWidgetId: Int, val provider: String) : SystemScreen
    data class WidgetConfigure(val appWidgetId: Int) : SystemScreen

    /** The runtime permission dialog for READ_CONTACTS, asked at the first command that uses a name. */
    data object ContactsPermission : SystemScreen

    /** The runtime permission dialog for READ_CALENDAR, asked at the first `agenda`. */
    data object CalendarPermission : SystemScreen
}

/** Something a reply asks the screen to do besides printing. */
sealed interface UiEffect {
    data object ShowWidgetPage : UiEffect

    /** Forget the history: in memory, in the chips and in history.json. */
    data object ClearHistory : UiEffect

    /** Slow work (drawing, writing a wallpaper): [work] runs off the main thread and its reply is printed when it ends. */
    data class Background(val work: () -> Reply) : UiEffect

    /** Open [screen]; [onResult] continues the command with whether the user accepted. */
    data class SystemRequest(val screen: SystemScreen, val onResult: (Boolean) -> Reply) : UiEffect
}

/** A tappable suggestion: [label] is drawn, [text] is what goes in the prompt. */
data class Chip(val label: String, val text: String = label)

/** What a submitted line produces: lines to print, whether to clear the screen first, and an optional effect. */
data class Reply(
    val lines: List<TerminalLine> = emptyList(),
    val clearScreen: Boolean = false,
    val effect: UiEffect? = null,
    /** Chips that replace the suggestions until the next key press. */
    val chips: List<Chip> = emptyList(),
) {
    companion object {
        fun text(vararg lines: String) = Reply(lines.map { TerminalLine(it) })
        fun error(line: String) = Reply(listOf(TerminalLine(line, LineKind.ERROR)))
    }
}

/** Runs a submitted line; [history] is every line submitted so far, this one included, oldest first. */
fun interface CommandHandler {
    fun handle(line: String, history: List<String>): Reply
}

/** The scrollback keeps the newest [MAX_LINES] lines. */
object Scrollback {
    const val MAX_LINES = 500

    fun append(current: List<TerminalLine>, added: List<TerminalLine>): List<TerminalLine> =
        (current + added).takeLast(MAX_LINES)
}
