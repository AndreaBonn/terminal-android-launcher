package com.github.terminallauncher.core

/** Turns an input line into a [Command]. A first word that is not a command opens the app named by the line. */
object CommandParser {
    private const val QUOTE = '"'
    private const val SINGLE_QUOTE = "'"
    private const val ALIAS_SEPARATOR = '='
    private val CELL_SPAN = Regex("(\\d+)[xX](\\d+)")

    private val table: Map<String, (List<String>) -> Command?> = mapOf<String, (List<String>) -> Command?>(
        CommandNames.CALC to { args -> restOf(args)?.let(Command::Calculate) ?: Command.Open(CommandNames.CALC) },
        CommandNames.SYSINFO to { args -> Command.SysInfo.takeIf { args.isEmpty() } },
        CommandNames.APPS to { args -> Command.ListApps(restOf(args)) },
        CommandNames.CLEAR to { Command.Clear },
        CommandNames.FAVORITES to { args -> Command.Favorites.takeIf { args.isEmpty() } },
        CommandNames.PROMPT to { args -> Command.Prompt(restOf(args)) },
        CommandNames.USER to { args -> Command.User(restOf(args)) },
        CommandNames.ALIAS to { args -> parseAlias(restOf(args)) },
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

    /** [widgetNames] are the catalog names, read only for a `widget aggiungi <x> LxA` line (see [withCatalogNames]). */
    fun parse(line: String, widgetNames: () -> Collection<String> = { emptyList() }): Command {
        val tokens = tokenize(line)
        if (tokens.isEmpty()) return Command.Empty
        val handler = entries[tokens.first().lowercase()] ?: return Command.Open(tokens.joinToString(" "))
        return handler(tokens.drop(1))?.let { withCatalogNames(it, widgetNames) } ?: Command.Unknown(line.trim())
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
        CommandNames.OPEN -> restOf(args)?.let(Command::Open)
        CommandNames.HELP -> Command.Help(restOf(args)?.lowercase())
        CommandNames.INFO -> restOf(args)?.let(Command::Info)
        CommandNames.UNINSTALL -> restOf(args)?.let(Command::Uninstall)
        CommandNames.SETTINGS -> Command.Settings(restOf(args)?.lowercase())
        CommandNames.UNALIAS -> restOf(args)?.let(Command::Unalias)
        CommandNames.SHORTCUT -> Command.Shortcut(args)
        else -> null
    }

    private fun parseWidget(spec: CommandSpec, args: List<String>): WidgetAction? {
        if (args.isEmpty()) return WidgetAction.Toggle
        val rest = args.drop(1)
        val text = rest.joinToString(" ").ifEmpty { null }
        return when (CommandTable.subcommand(spec, args.first())?.word) {
            CommandNames.WIDGET_ADD -> parseWidgetAdd(rest)
            CommandNames.WIDGET_RESIZE -> parseWidgetResize(rest)
            CommandNames.WIDGET_MOVE -> parseWidgetMove(rest)
            CommandNames.WIDGET_REMOVE -> if (text == null) WidgetAction.Remove(null) else text.toIntOrNull()?.let(WidgetAction::Remove)
            CommandTable.WIDGET_PURGE -> WidgetAction.Purge.takeIf { text == null }
            CommandTable.WIDGET_STATUS -> WidgetAction.Status.takeIf { text == null }
            else -> null
        }
    }

    /** A trailing `LxA` is a size only when something else names the widget (R24); `widget aggiungi 4x1` is a name. */
    private fun parseWidgetAdd(rest: List<String>): WidgetAction {
        val size = rest.lastOrNull()?.takeIf { rest.size >= 2 }?.let(::parseCellSpan)
        val name = (if (size == null) rest else rest.dropLast(1)).joinToString(" ").ifEmpty { null }
        return WidgetAction.Add(name, size)
    }

    private fun parseWidgetResize(rest: List<String>): WidgetAction? {
        if (rest.isEmpty()) return WidgetAction.Resize(null, null)
        val number = rest.first().toIntOrNull() ?: return null
        return when (rest.size) {
            1 -> WidgetAction.Resize(number, null)
            2 -> parseCellSpan(rest[1])?.let { WidgetAction.Resize(number, it) }
            else -> null
        }
    }

    private fun parseWidgetMove(rest: List<String>): WidgetAction? {
        if (rest.size != 2) return null
        val number = rest[0].toIntOrNull() ?: return null
        return rest[1].toIntOrNull()?.let { WidgetAction.Move(number, it) }
    }

    /** `2x2` or `2X2` as cells; anything else, or a number too large for an Int, is not a size. */
    private fun parseCellSpan(token: String): CellSpan? {
        val match = CELL_SPAN.matchEntire(token) ?: return null
        val (w, h) = match.destructured
        return CellSpan(w.toIntOrNull() ?: return null, h.toIntOrNull() ?: return null)
    }

    /**
     * `widget aggiungi ricerca 4x1` is read as the widget called `ricerca 4x1` when the catalog has one so named
     * ([widgetNames], asked only then): the size is part of the name of two widgets of one app that share a label.
     */
    private fun withCatalogNames(command: Command, widgetNames: () -> Collection<String>): Command {
        val add = (command as? Command.Widget)?.action as? WidgetAction.Add ?: return command
        val size = add.size ?: return command
        val sized = "${add.name} ${size.w}x${size.h}"
        val named = widgetNames().any { AppNames.normalize(it) == AppNames.normalize(sized) }
        return if (named) Command.Widget(WidgetAction.Add(sized)) else command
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
        return if (value in choice.values) Command.Boot(value == CommandTable.YES) else null
    }

    private fun parsePrivate(spec: CommandSpec, args: List<String>): Command? {
        if (args.isEmpty()) return Command.Private(null)
        return when (CommandTable.spell(spec, args)?.takeIf { it.option == null }?.word) {
            CommandTable.PRIVATE_OPEN -> Command.Private(PrivateAction.OPEN)
            CommandTable.PRIVATE_CLOSE -> Command.Private(PrivateAction.CLOSE)
            else -> null
        }
    }

    private fun parseVpn(spec: CommandSpec, args: List<String>): VpnAction? {
        if (args.isEmpty()) return VpnAction.OPEN
        return when (CommandTable.spell(spec, args)?.takeIf { it.option == null }?.word) {
            CommandTable.VPN_UP -> VpnAction.UP
            CommandTable.VPN_DOWN -> VpnAction.DOWN
            CommandTable.VPN_NORD -> VpnAction.NORD
            else -> null
        }
    }

    /** `profilo` alone is the status; the only subcommand is `lavoro`, and it needs `pausa` or `riprendi`. */
    private fun parseProfile(spec: CommandSpec, args: List<String>): Command? {
        if (args.isEmpty()) return Command.Profile(null)
        return when (CommandTable.spell(spec, args)?.option) {
            CommandTable.PAUSE -> Command.Profile(ProfileAction.PAUSE)
            CommandTable.RESUME -> Command.Profile(ProfileAction.RESUME)
            else -> null
        }
    }

    private fun parseWallpaper(spec: CommandSpec, args: List<String>): Command? {
        if (args.isEmpty()) return Command.Wallpaper(null)
        val spelled = CommandTable.spell(spec, args) ?: return null
        return when {
            spelled.word == CommandTable.WALLPAPER_RESTORE -> Command.Wallpaper(WallpaperAction.RESTORE)
            spelled.option == null -> Command.Wallpaper(WallpaperAction.LOCK)
            else -> Command.Wallpaper(WallpaperAction.LOCK_CONFIRMED)
        }
    }
}
