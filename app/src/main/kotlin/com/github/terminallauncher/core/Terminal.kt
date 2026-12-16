package com.github.terminallauncher.core

enum class LineKind { ECHO, OUTPUT, ERROR }

/** One line of the scrollback. ECHO is the prompt plus what the user typed. */
data class TerminalLine(val text: String, val kind: LineKind = LineKind.OUTPUT)

/** What a submitted line produces: lines to print, and whether to clear the screen first. */
data class Reply(val lines: List<TerminalLine> = emptyList(), val clearScreen: Boolean = false) {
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
