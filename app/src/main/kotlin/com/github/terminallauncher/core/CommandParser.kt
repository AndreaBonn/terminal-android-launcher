package com.github.terminallauncher.core

/** Turns an input line into a [Command]. A first word that is not a command opens the app named by the line. */
object CommandParser {
    private const val QUOTE = '"'
    private const val SINGLE_QUOTE = "'"
    private const val ALIAS_SEPARATOR = '='

    private val table: Map<String, (List<String>) -> Command?> = mapOf(
        CommandNames.CALC to { args -> restOf(args)?.let(Command::Calculate) ?: Command.Open(CommandNames.CALC) },
        CommandNames.SYSINFO to { args -> Command.SysInfo.takeIf { args.isEmpty() } },
        CommandNames.OPEN to { args -> restOf(args)?.let(Command::Open) },
        CommandNames.APPS to { args -> Command.ListApps(restOf(args)) },
        CommandNames.HELP to { args -> Command.Help(restOf(args)?.lowercase()) },
        CommandNames.CLEAR to { Command.Clear },
        CommandNames.HISTORY to { args -> parseHistory(restOf(args)?.lowercase(), setOf(CommandNames.HISTORY_CLEAR)) },
        CommandNames.FAVORITES to { args -> Command.Favorites.takeIf { args.isEmpty() } },
        CommandNames.INFO to { args -> restOf(args)?.let(Command::Info) },
        CommandNames.UNINSTALL to { args -> restOf(args)?.let(Command::Uninstall) },
        CommandNames.SETTINGS to { args -> Command.Settings(restOf(args)?.lowercase()) },
        CommandNames.PROFILE to ::parseProfile,
        CommandNames.PRIVATE to ::parsePrivate,
        CommandNames.THEME to { args -> Command.Theme(restOf(args)?.lowercase()) },
        CommandNames.PROMPT to { args -> Command.Prompt(restOf(args)) },
        CommandNames.USER to { args -> Command.User(restOf(args)) },
        CommandNames.BOOT to { args -> parseBoot(restOf(args)?.lowercase()) },
        CommandNames.ALIAS to { args -> parseAlias(restOf(args)) },
        CommandNames.UNALIAS to { args -> restOf(args)?.let(Command::Unalias) },
        CommandNames.SHORTCUT to { args -> Command.Shortcut(args) },
        CommandNames.VPN to { args -> parseVpn(restOf(args)?.lowercase())?.let(Command::Vpn) },
        CommandNames.SEARCH to { args -> Command.Search(restOf(args)) },
        CommandNames.NAVIGATE to { args -> Command.Navigate(restOf(args)) },
        CommandNames.TIMER to { args -> Command.Timer(restOf(args)) },
        CommandNames.ALARM to { args -> Command.Alarm(restOf(args)) },
        CommandNames.VOICE to { args -> Command.Voice.takeIf { args.isEmpty() } },
        CommandNames.AGENDA to { args -> Command.Agenda.takeIf { args.isEmpty() } },
        CommandNames.WALLPAPER to ::parseWallpaper,
        CommandNames.NOTIFICATIONS to { args -> parseNotifications(args)?.let(Command::Notifications) },
        CommandNames.REMOVE to { args -> Command.Remove(parseAlert(args)) },
    ) + ContactKind.entries.associate { kind -> kind.word to { args: List<String> -> Command.Reach(kind, restOf(args)) } }

    /** Each synonym acts as its target; `history` also takes the English `clear`, `cronologia clear` stays unknown. */
    private val entries: Map<String, (List<String>) -> Command?> = buildMap {
        putAll(table)
        // The words of the command table parse through it, not through the map above
        CommandTable.specs.forEach { spec -> put(spec.name) { args -> parseTable(spec, args) } }
        CommandNames.SYNONYMS.forEach { (synonym, name) -> put(synonym, getValue(name)) }
        put(CommandNames.SYNONYM_HISTORY) { args ->
            parseHistory(restOf(args)?.lowercase(), setOf(CommandNames.HISTORY_CLEAR, CommandNames.SYNONYM_CLEAR))
        }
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

    private fun parseProfile(args: List<String>): Command? {
        if (args.isEmpty()) return Command.Profile(null)
        if (args.size != 2 || args[0].lowercase() != CommandNames.PROFILE_WORK) return null
        return when (args[1].lowercase()) {
            CommandNames.PAUSE -> Command.Profile(ProfileAction.PAUSE)
            CommandNames.RESUME -> Command.Profile(ProfileAction.RESUME)
            else -> null
        }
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

    private fun parseVpn(word: String?): VpnAction? = when (word) {
        null -> VpnAction.OPEN
        CommandNames.VPN_UP -> VpnAction.UP
        CommandNames.VPN_DOWN, CommandNames.VPN_DOWN_ACCENTED -> VpnAction.DOWN
        CommandNames.VPN_NORD -> VpnAction.NORD
        else -> null
    }

    private fun parseTable(spec: CommandSpec, args: List<String>): Command? = when (spec.name) {
        CommandNames.WIDGET -> parseWidget(spec, args)?.let(Command::Widget)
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

    private fun parseNotifications(args: List<String>): NotificationAction? = when {
        args.isEmpty() -> NotificationAction.List
        args.size != 1 -> null
        args[0].lowercase() == CommandNames.NOTIFICATIONS_ACCESS -> NotificationAction.Access
        else -> args[0].toIntOrNull()?.takeIf { it > 0 }?.let(NotificationAction::Open)
    }

    private fun parseWallpaper(args: List<String>): Command? = when {
        args.isEmpty() -> Command.Wallpaper(null)
        args.size == 2 && args.map { it.lowercase() } == listOf(CommandNames.WALLPAPER_LOCK, CommandNames.WALLPAPER_CONFIRM) ->
            Command.Wallpaper(WallpaperAction.LOCK_CONFIRMED)
        args.size != 1 -> null
        args[0].lowercase() == CommandNames.WALLPAPER_LOCK -> Command.Wallpaper(WallpaperAction.LOCK)
        args[0].lowercase() == CommandNames.WALLPAPER_RESTORE -> Command.Wallpaper(WallpaperAction.RESTORE)
        else -> null
    }

    private fun parseAlert(args: List<String>): AlertAction? {
        if (args.firstOrNull()?.lowercase() != CommandNames.REMOVE_ALERT) return null
        val rest = args.drop(1)
        return when {
            rest.isEmpty() -> AlertAction.List
            rest.size != 1 -> null
            rest[0].lowercase() == CommandNames.REMOVE_ALL -> AlertAction.All
            else -> rest[0].toIntOrNull()?.takeIf { it > 0 }?.let(AlertAction::One)
        }
    }

    private fun parseHistory(word: String?, clearWords: Set<String>): Command? = when {
        word == null -> Command.History
        word in clearWords -> Command.ClearHistory
        else -> null
    }

    private fun parseBoot(word: String?): Command? = when (word) {
        null -> Command.Boot(null)
        CommandNames.YES, CommandNames.YES_ACCENTED -> Command.Boot(true)
        CommandNames.NO -> Command.Boot(false)
        else -> null
    }

    private fun parsePrivate(args: List<String>): Command? = when {
        args.isEmpty() -> Command.Private(null)
        args.size != 1 -> null
        args[0].lowercase() == CommandNames.PRIVATE_OPEN -> Command.Private(PrivateAction.OPEN)
        args[0].lowercase() == CommandNames.PRIVATE_CLOSE -> Command.Private(PrivateAction.CLOSE)
        else -> null
    }
}
