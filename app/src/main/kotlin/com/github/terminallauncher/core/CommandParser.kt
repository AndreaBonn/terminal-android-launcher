package com.github.terminallauncher.core

/** Turns an input line into a [Command]. A first word that is not a command opens the app named by the line. */
object CommandParser {
    private const val QUOTE = '"'
    private const val SINGLE_QUOTE = "'"
    private const val ALIAS_SEPARATOR = '='

    private val table: Map<String, (List<String>) -> Command?> = mapOf<String, (List<String>) -> Command?>(
        CommandNames.CALC to { args -> restOf(args)?.let(Command::Calculate) ?: Command.Open(CommandNames.CALC) },
        CommandNames.SYSINFO to { args -> Command.SysInfo.takeIf { args.isEmpty() } },
        CommandNames.OPEN to { args -> restOf(args)?.let(Command::Open) },
        CommandNames.APPS to { args -> Command.ListApps(restOf(args)) },
        CommandNames.HELP to { args -> Command.Help(restOf(args)?.lowercase()) },
        CommandNames.CLEAR to { Command.Clear },
        CommandNames.FAVORITES to { args -> Command.Favorites.takeIf { args.isEmpty() } },
        CommandNames.INFO to { args -> restOf(args)?.let(Command::Info) },
        CommandNames.UNINSTALL to { args -> restOf(args)?.let(Command::Uninstall) },
        CommandNames.SETTINGS to { args -> Command.Settings(restOf(args)?.lowercase()) },
        CommandNames.PROMPT to { args -> Command.Prompt(restOf(args)) },
        CommandNames.USER to { args -> Command.User(restOf(args)) },
        CommandNames.ALIAS to { args -> parseAlias(restOf(args)) },
        CommandNames.UNALIAS to { args -> restOf(args)?.let(Command::Unalias) },
        CommandNames.SHORTCUT to { args -> Command.Shortcut(args) },
        CommandNames.SEARCH to { args -> Command.Search(restOf(args)) },
        CommandNames.NAVIGATE to { args -> Command.Navigate(restOf(args)) },
        CommandNames.TIMER to { args -> Command.Timer(restOf(args)) },
        CommandNames.ALARM to { args -> Command.Alarm(restOf(args)) },
        CommandNames.VOICE to { args -> Command.Voice.takeIf { args.isEmpty() } },
        CommandNames.AGENDA to { args -> Command.Agenda.takeIf { args.isEmpty() } },
    ) + ContactKind.entries.associate { kind -> kind.word to { args: List<String> -> Command.Reach(kind, restOf(args)) } }

    /** Each synonym acts as its target; `history` also takes the English `clear`, `cronologia clear` stays unknown. */
    private val entries: Map<String, (List<String>) -> Command?> = buildMap {
        putAll(table)
        // The words of the command table parse through it, not through the map above
        CommandTable.specs.forEach { spec -> put(spec.name) { args -> parseTable(spec, args) } }
        CommandNames.SYNONYMS.forEach { (synonym, name) -> put(synonym, getValue(name)) }
        put(CommandNames.SYNONYM_HISTORY) { args -> parseHistory(CommandNames.SYNONYM_HISTORY, args) }
    }

    /** Every word the parser treats as a command. */
    internal val commandWords: Set<String> get() = entries.keys

    fun parse(line: String): Command {
        val tokens = tokenize(line)
        if (tokens.isEmpty()) return Command.Empty
        val handler = entries[tokens.first().lowercase()] ?: return Command.Open(tokens.joinToString(" "))
        return handler(tokens.drop(1)) ?: Command.Unknown(line.trim())
    }

    private fun restOf(args: List<String>): String? = args.joinToString(" ").ifEmpty { null }

    /** Splits on whitespace; a double-quoted run is one token, an unclosed quote runs to the end of the line. */
    fun tokenize(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        for (char in line) {
            when {
                char == QUOTE -> quoted = !quoted
                char.isWhitespace() && !quoted -> flush(current, tokens)
                else -> current.append(char)
            }
        }
        flush(current, tokens)
        return tokens
    }

    private fun flush(current: StringBuilder, tokens: MutableList<String>) {
        if (current.isNotEmpty()) tokens.add(current.toString())
        current.clear()
    }

    /** "nome=destinazione"; single quotes around the destination, as in a shell, are dropped. */
    private fun parseAlias(definition: String?): Command? {
        definition ?: return Command.Alias(null, null)
        val name = definition.substringBefore(ALIAS_SEPARATOR, missingDelimiterValue = "").trim()
        val destination = definition.substringAfter(ALIAS_SEPARATOR, missingDelimiterValue = "").trim()
            .removeSurrounding(SINGLE_QUOTE)
        if (name.isEmpty() || destination.isEmpty()) return null
        return Command.Alias(name, destination)
    }

    private fun parseTable(spec: CommandSpec, args: List<String>): Command? = when (spec.name) {
        CommandNames.WIDGET -> parseWidget(spec, args)?.let(Command::Widget)
        CommandNames.THEME -> Command.Theme(restOf(args)?.lowercase())
        CommandNames.BOOT -> parseBoot(spec, args)
        CommandNames.PRIVATE -> parsePrivate(spec, args)
        CommandNames.VPN -> parseVpn(spec, args)?.let(Command::Vpn)
        CommandNames.PROFILE -> parseProfile(spec, args)
        CommandNames.WALLPAPER -> parseWallpaper(spec, args)
        CommandNames.HISTORY -> parseHistory(spec.name, args)
        CommandNames.REMOVE -> Command.Remove(parseAlert(spec, args))
        CommandNames.NOTIFICATIONS -> parseNotifications(spec, args)?.let(Command::Notifications)
        else -> null
    }

    private fun parseWidget(spec: CommandSpec, args: List<String>): WidgetAction? {
        if (args.isEmpty()) return WidgetAction.Toggle
        val rest = args.drop(1).joinToString(" ").ifEmpty { null }
        return when (CommandTable.subcommand(spec, args.first())?.word) {
            CommandNames.WIDGET_ADD -> WidgetAction.Add(rest)
            CommandNames.WIDGET_REMOVE -> if (rest == null) WidgetAction.Remove(null) else rest.toIntOrNull()?.let(WidgetAction::Remove)
            CommandNames.WIDGET_PURGE -> WidgetAction.Purge.takeIf { rest == null }
            else -> null
        }
    }

    private fun parseNotifications(spec: CommandSpec, args: List<String>): NotificationAction? = when {
        args.isEmpty() -> NotificationAction.List
        args.size != 1 -> null
        CommandTable.subcommand(spec, args[0]) != null -> NotificationAction.Access
        else -> args[0].toIntOrNull()?.takeIf { it > 0 }?.let(NotificationAction::Open)
    }

    private fun parseAlert(spec: CommandSpec, args: List<String>): AlertAction? {
        val alert = args.firstOrNull()?.let { CommandTable.subcommand(spec, it) } ?: return null
        val rest = args.drop(1)
        return when {
            rest.isEmpty() -> AlertAction.List
            rest.size != 1 -> null
            CommandTable.fold(rest[0]) in (alert.next as ArgNode.Choice).values -> AlertAction.All
            else -> rest[0].toIntOrNull()?.takeIf { it > 0 }?.let(AlertAction::One)
        }
    }

    /** [head] is the word typed: `history clear` is read, `cronologia clear` stays unknown. */
    private fun parseHistory(head: String, args: List<String>): Command? {
        if (args.isEmpty()) return Command.History
        val word = args.singleOrNull()?.lowercase() ?: return null
        val clear = CommandTable.words(CommandTable.history).single().word
        return Command.ClearHistory.takeIf { word in CommandTable.spellings(head, clear) }
    }

    private fun parseBoot(spec: CommandSpec, args: List<String>): Command? {
        if (args.isEmpty()) return Command.Boot(null)
        val value = args.singleOrNull()?.let(CommandTable::fold) ?: return null
        val choice = spec.args.filterIsInstance<ArgNode.Choice>().first()
        return if (value in choice.values) Command.Boot(value == CommandNames.YES) else null
    }

    private fun parsePrivate(spec: CommandSpec, args: List<String>): Command? {
        if (args.isEmpty()) return Command.Private(null)
        return when (CommandTable.spell(spec, args)?.takeIf { it.option == null }?.word) {
            CommandNames.PRIVATE_OPEN -> Command.Private(PrivateAction.OPEN)
            CommandNames.PRIVATE_CLOSE -> Command.Private(PrivateAction.CLOSE)
            else -> null
        }
    }

    private fun parseVpn(spec: CommandSpec, args: List<String>): VpnAction? {
        if (args.isEmpty()) return VpnAction.OPEN
        return when (CommandTable.spell(spec, args)?.takeIf { it.option == null }?.word) {
            CommandNames.VPN_UP -> VpnAction.UP
            CommandNames.VPN_DOWN -> VpnAction.DOWN
            CommandNames.VPN_NORD -> VpnAction.NORD
            else -> null
        }
    }

    /** `profilo` alone is the status; the only subcommand is `lavoro`, and it needs `pausa` or `riprendi`. */
    private fun parseProfile(spec: CommandSpec, args: List<String>): Command? {
        if (args.isEmpty()) return Command.Profile(null)
        return when (CommandTable.spell(spec, args)?.option) {
            CommandNames.PAUSE -> Command.Profile(ProfileAction.PAUSE)
            CommandNames.RESUME -> Command.Profile(ProfileAction.RESUME)
            else -> null
        }
    }

    private fun parseWallpaper(spec: CommandSpec, args: List<String>): Command? {
        if (args.isEmpty()) return Command.Wallpaper(null)
        val spelled = CommandTable.spell(spec, args) ?: return null
        return when {
            spelled.word == CommandNames.WALLPAPER_RESTORE -> Command.Wallpaper(WallpaperAction.RESTORE)
            spelled.option == null -> Command.Wallpaper(WallpaperAction.LOCK)
            else -> Command.Wallpaper(WallpaperAction.LOCK_CONFIRMED)
        }
    }
}
