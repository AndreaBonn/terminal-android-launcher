package com.github.terminallauncher.core

/** Result of a Tab press: the rewritten input and up to [Completer.MAX_CANDIDATES] names to show as chips. */
data class Completion(val text: String, val candidates: List<String>)

/** Completes the first word against commands and apps, or the argument of a command that takes an app. */
object Completer {
    const val MAX_CANDIDATES = 5
    private val APP_ARGUMENT_COMMANDS =
        setOf(CommandNames.OPEN, CommandNames.INFO, CommandNames.UNINSTALL, CommandNames.SHORTCUT)

    fun complete(line: String, apps: List<AppEntry>, aliasNames: List<String> = emptyList()): Completion {
        // The parser ignores leading spaces, so completion does too
        val input = line.trimStart()
        val firstSpace = input.indexOf(' ')
        if (firstSpace < 0) return completeWord(input, CommandNames.ALL + aliasNames.sorted(), apps)
        val head = input.substring(0, firstSpace)
        // Not a command at all: the whole line is an app name with spaces ("google ma")
        if (head.lowercase() !in CommandNames.ALL) return completeWord(input, emptyList(), apps)
        if (head.lowercase() !in APP_ARGUMENT_COMMANDS) return Completion(input, emptyList())
        val argument = completeWord(input.substring(firstSpace + 1).trimStart(), emptyList(), apps)
        val text = if (argument.candidates.isEmpty()) input else "$head ${argument.text}"
        return Completion(text, argument.candidates)
    }

    /** Puts [candidate] in place of the word being completed: the argument of an app command, or the line. */
    fun replaceWord(input: String, candidate: String): String {
        // Same reading as complete(): leading spaces are not a word, or " info chr" would lose its command
        val line = input.trimStart()
        val firstSpace = line.indexOf(' ')
        if (firstSpace < 0) return candidate
        val head = line.substring(0, firstSpace)
        return if (head.lowercase() in APP_ARGUMENT_COMMANDS) "$head $candidate" else candidate
    }

    private fun completeWord(typed: String, commands: List<String>, apps: List<AppEntry>): Completion {
        if (typed.isBlank()) return Completion(typed, emptyList())
        val matchingCommands = commands.filter { it.startsWith(typed.lowercase()) }
        val matchingApps = AppMatcher.match(typed, apps).map { it.entry.label }
        val candidates = (matchingCommands + matchingApps).distinct().take(MAX_CANDIDATES)
        val literal = candidates.filter { it.lowercase().startsWith(typed.lowercase()) }
        val text = when (literal.size) {
            0 -> typed
            1 -> literal.single()
            else -> longestCommonPrefix(literal.map(String::lowercase))
        }
        return Completion(text, candidates)
    }

    private fun longestCommonPrefix(words: List<String>): String =
        words.reduce { prefix, word -> prefix.commonPrefixWith(word) }
}
