package com.github.terminallauncher.core

/** Result of a Tab press: the rewritten input and up to [Completer.MAX_CANDIDATES] names to show as chips. */
data class Completion(val text: String, val candidates: List<String>)

/** Completes the first word against commands and apps, or the argument of a command that takes an app. */
object Completer {
    const val MAX_CANDIDATES = 5
    private val APP_ARGUMENT_COMMANDS =
        setOf(CommandNames.OPEN, CommandNames.INFO, CommandNames.UNINSTALL, CommandNames.SHORTCUT)

    fun complete(line: String, apps: List<AppEntry>, aliasNames: List<String> = emptyList(), contacts: List<Contact> = emptyList()): Completion {
        // The parser ignores leading spaces, so completion does too
        val input = line.trimStart()
        val firstSpace = input.indexOf(' ')
        if (firstSpace < 0) return completeWord(input, CommandNames.ALL + aliasNames.sorted(), apps)
        val head = input.substring(0, firstSpace)
        // Not a command at all: the whole line is an app name with spaces ("google ma")
        if (head.lowercase() !in CommandNames.ALL) return completeWord(input, emptyList(), apps)
        val typed = input.substring(firstSpace + 1).trimStart()
        CommandTable.spec(head)?.let { return completeSubcommand(head, typed, it) }
        ContactKind.entries.firstOrNull { it.word == head.lowercase() }?.let { return completeName(head, typed, it, contacts) }
        if (head.lowercase() !in APP_ARGUMENT_COMMANDS) return Completion(input, emptyList())
        val argument = completeWord(typed, emptyList(), apps)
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
        CommandTable.spec(head)?.let { return "$head $candidate" + continuation(it, candidate) }
        val takesArgument = head.lowercase() in APP_ARGUMENT_COMMANDS || ContactKind.entries.any { it.word == head.lowercase() }
        return if (takesArgument) "$head $candidate" else candidate
    }

    /** The first word after a command of the table: its subcommands filtered by what is typed. */
    private fun completeSubcommand(head: String, typed: String, spec: CommandSpec): Completion {
        val words = CommandTable.words(spec).map { it.word }.filter { it.startsWith(typed.lowercase()) }
        if (' ' in typed || words.isEmpty()) return Completion("$head $typed", emptyList())
        return Completion("$head ${longestCommonPrefix(words)}", words)
    }

    /** A space after a subcommand that takes an argument, so the next word starts right away. */
    private fun continuation(spec: CommandSpec, candidate: String): String =
        if (CommandTable.subcommand(spec, candidate)?.next != null) " " else ""

    /** Names after `chiama`, `sms`, `chi`, a chat app (only who has its row) or a mail app (only who has an address). */
    private fun completeName(head: String, typed: String, kind: ContactKind, contacts: List<Contact>): Completion {
        val line = "$head $typed"
        // The work apps open by name of the app, never of a person
        if (kind.work != null) return Completion(line, emptyList())
        val names = ContactMatcher.match(typed, contacts.filter { reachable(kind, it) }).map { it.name }
        val candidates = names.take(MAX_CANDIDATES)
        if (candidates.isEmpty()) return Completion(line, emptyList())
        // The shared prefix covers every match: a sixth one the chips do not show still has to agree with it
        val common = names.map(String::lowercase).reduce { prefix, name -> prefix.commonPrefixWith(name) }
        val text = when {
            candidates.size == 1 -> candidates.single()
            common.length > typed.length && common.startsWith(typed.lowercase()) -> common
            else -> typed
        }
        return Completion("$head $text", candidates)
    }

    private fun reachable(kind: ContactKind, contact: Contact): Boolean = when {
        kind.app != null -> kind.app in contact.messaging
        kind.mail != null -> contact.emails.isNotEmpty()
        else -> true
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
