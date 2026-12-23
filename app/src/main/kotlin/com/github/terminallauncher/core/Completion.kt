package com.github.terminallauncher.core

/** Result of a Tab press: the rewritten input and up to [Completer.MAX_CANDIDATES] names to show as chips. */
data class Completion(val text: String, val candidates: List<String>)

/** What completion draws its candidates from, so a new kind of value is a field here and not another parameter. */
data class CompletionSources(
    val apps: List<AppEntry> = emptyList(),
    val aliases: List<String> = emptyList(),
    val contacts: List<Contact> = emptyList(),
    val themes: List<String> = Themes.ALL.map { it.name },
    val widgetProviders: List<WidgetProvider> = emptyList(),
    val widgetSlots: List<WidgetSlot> = emptyList(),
)

/** Completes the first word against commands and apps, or the argument of a command that takes an app. */
object Completer {
    const val MAX_CANDIDATES = 5
    private val SIZE_WORD = Regex("\\d+x\\d+")

    /** Kept so the callers that pass the pieces one by one still compile; the sources are the one real entry. */
    fun complete(line: String, apps: List<AppEntry>, aliasNames: List<String> = emptyList(), contacts: List<Contact> = emptyList()): Completion =
        complete(line, CompletionSources(apps, aliasNames, contacts))

    fun complete(line: String, sources: CompletionSources): Completion {
        val (apps, aliasNames, contacts) = sources
        // The parser ignores leading spaces, so completion does too
        val input = line.trimStart()
        val firstSpace = input.indexOf(' ')
        if (firstSpace < 0) return completeWord(input, CommandNames.ALL + aliasNames.sorted(), apps)
        val head = input.substring(0, firstSpace)
        // Not a command at all: the whole line is an app name with spaces ("google ma")
        if (head.lowercase() !in CommandNames.ALL) return completeWord(input, emptyList(), apps)
        val typed = input.substring(firstSpace + 1).trimStart()
        val spec = CommandTable.spec(head)
        if (spec != null && !CommandTable.takesApp(spec)) return completeArguments(head, typed, spec, sources)
        ContactKind.entries.firstOrNull { it.word == head.lowercase() }?.let { return completeName(head, typed, it, contacts) }
        if (spec == null) return Completion(input, emptyList())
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
        CommandTable.spec(head)?.let { spec ->
            if (CommandTable.takesApp(spec)) return "$head $candidate"
            // Only the last word is replaced: `profilo lavoro pa` keeps `lavoro`
            val typed = line.substring(firstSpace + 1).trimStart().split(' ')
            // A size chip goes after the widget number already typed: `widget dimensione 1 4` + `4x2`
            if (typed.size >= 3 && typed[1].toIntOrNull() != null && SIZE_WORD.matches(candidate)) return "$head ${typed[0]} ${typed[1]} $candidate"
            // A subcommand taking widgets owns everything after it: the name being typed may be several words
            val source = typed.takeIf { it.size > 1 }?.let { CommandTable.subcommand(spec, it[0]) }?.let { CommandTable.argumentSource(spec, it.word) }
            if (source != null) return "$head ${typed[0]} ${WidgetChips.textOf(source, candidate)}"
            val done = typed.dropLast(1)
            return (listOf(head) + done + candidate).joinToString(" ") + continuation(spec, done, candidate)
        }
        return if (ContactKind.entries.any { it.word == head.lowercase() }) "$head $candidate" else candidate
    }

    /** The next word after a command of the table, at the level reached by the words already typed. */
    private fun completeArguments(head: String, typed: String, spec: CommandSpec, sources: CompletionSources): Completion {
        val tokens = typed.split(' ')
        val done = tokens.dropLast(1)
        val partial = CommandTable.fold(tokens.last())
        sizeArgument(tokens, spec, sources)?.let { (word, sizes) -> return completeSizes(head, word, tokens, sizes) }
        sourcedArgument(tokens, spec)?.let { (word, source) -> return completeSourced(head, word, tokens.drop(1).joinToString(" "), source, sources) }
        val values = CommandTable.levelAfter(spec, done).flatMap { valuesOf(head, it, sources) }.filter { it.startsWith(partial) }
        if (values.isEmpty()) return Completion("$head $typed", emptyList())
        return Completion((listOf(head) + done + longestCommonPrefix(values)).joinToString(" "), values.take(MAX_CANDIDATES))
    }

    /** The subcommand typed first and where its argument comes from, once the user is past it (`widget aggiungi `). */
    private fun sourcedArgument(tokens: List<String>, spec: CommandSpec): Pair<String, ValueSource>? {
        if (tokens.size < 2) return null
        val word = CommandTable.subcommand(spec, tokens[0]) ?: return null
        return CommandTable.argumentSource(spec, word.word)?.let { word.word to it }
    }

    /** The subcommand and the sizes of the widget numbered `n` in `widget aggiungi n ` / `widget dimensione n `, null otherwise. */
    private fun sizeArgument(tokens: List<String>, spec: CommandSpec, sources: CompletionSources): Pair<String, List<String>>? {
        if (tokens.size < 3) return null
        val word = CommandTable.subcommand(spec, tokens[0])?.word ?: return null
        if (CommandTable.sizeSource(spec, word) != ValueSource.WIDGET_SIZES) return null
        val number = tokens[1].toIntOrNull() ?: return null
        val spans = if (word == CommandNames.WIDGET_ADD) catalogSizes(number, sources) else slotSizes(number, sources)
        return spans?.let { word to it.map { span -> "${span.w}x${span.h}" } }
    }

    private fun catalogSizes(number: Int, sources: CompletionSources): List<CellSpan>? =
        WidgetCatalog(sources.widgetProviders).byNumber(number)?.provider?.allowedSizes()

    private fun slotSizes(number: Int, sources: CompletionSources): List<CellSpan>? {
        val slot = sources.widgetSlots.getOrNull(number - 1) ?: return null
        return sources.widgetProviders.firstOrNull { it.component == slot.provider }?.allowedSizes() ?: listOf(slot.span)
    }

    /** The sizes starting with the word being typed; the line is kept unless one size is the whole answer. */
    private fun completeSizes(head: String, word: String, tokens: List<String>, sizes: List<String>): Completion {
        val partial = tokens.drop(2).joinToString(" ").lowercase()
        val chips = sizes.filter { it.startsWith(partial) }
        val line = "$head $word ${tokens[1]} ${tokens.drop(2).joinToString(" ")}"
        val text = chips.singleOrNull()?.let { "$head $word ${tokens[1]} $it" } ?: line
        return Completion(text, chips.take(MAX_CANDIDATES))
    }

    /** Chips for the widgets to add, or the panel slots to remove; the line is kept unless one chip is the whole answer. */
    private fun completeSourced(head: String, word: String, query: String, source: ValueSource, sources: CompletionSources): Completion {
        val chips = WidgetChips.chips(source, query, sources)
        val line = "$head $word $query"
        if (chips.isEmpty()) return Completion(line, emptyList())
        val only = chips.singleOrNull()?.takeIf { source == ValueSource.WIDGET_SLOTS || !WidgetChips.isNumbered(it) }
        return Completion(if (only != null) "$head $word ${WidgetChips.textOf(source, only)}" else line, chips.take(MAX_CANDIDATES))
    }

    private fun valuesOf(head: String, node: ArgNode, sources: CompletionSources): List<String> = when (node) {
        is ArgNode.Word -> CommandTable.spellings(head, node.word)
        is ArgNode.Choice -> node.values
        is ArgNode.Dynamic -> when (node.source) {
            ValueSource.THEMES -> sources.themes
            ValueSource.COMMANDS -> HELP_TABLE.map { it.name } + CommandTable.EXTRA_HELP_TOPICS
            ValueSource.SETTINGS_PAGES -> SettingsPage.WORDS
            else -> emptyList()
        }
        else -> emptyList()
    }

    /** A space after a subcommand that takes an argument, so the next word starts right away. */
    private fun continuation(spec: CommandSpec, done: List<String>, candidate: String): String {
        val word = CommandTable.levelAfter(spec, done).filterIsInstance<ArgNode.Word>().firstOrNull { it.word == candidate }
        return if (word?.next != null) " " else ""
    }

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
