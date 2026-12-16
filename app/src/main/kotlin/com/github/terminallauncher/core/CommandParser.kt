package com.github.terminallauncher.core

/** Turns an input line into a [Command]. A first word that is not a command opens the app named by the line. */
object CommandParser {
    private const val QUOTE = '"'
    private const val SINGLE_QUOTE = "'"
    private const val ALIAS_SEPARATOR = '='

    fun parse(line: String): Command {
        val tokens = tokenize(line)
        if (tokens.isEmpty()) return Command.Empty
        val name = tokens.first().lowercase()
        val args = tokens.drop(1)
        val rest = args.joinToString(" ").ifEmpty { null }
        val unknown = Command.Unknown(line.trim())
        return when (name) {
            CommandNames.OPEN -> rest?.let(Command::Open) ?: unknown
            CommandNames.APPS -> Command.ListApps
            CommandNames.HELP -> Command.Help(rest?.lowercase())
            CommandNames.CLEAR -> Command.Clear
            CommandNames.HISTORY -> parseHistory(rest?.lowercase()) ?: unknown
            CommandNames.INFO -> rest?.let(Command::Info) ?: unknown
            CommandNames.UNINSTALL -> rest?.let(Command::Uninstall) ?: unknown
            CommandNames.SETTINGS -> Command.Settings(rest?.lowercase())
            CommandNames.PROFILE -> parseProfile(args) ?: unknown
            CommandNames.PRIVATE -> parsePrivate(args) ?: unknown
            CommandNames.THEME -> Command.Theme(rest?.lowercase())
            CommandNames.PROMPT -> Command.Prompt(rest)
            CommandNames.BOOT -> parseBoot(rest?.lowercase()) ?: unknown
            CommandNames.ALIAS -> parseAlias(rest) ?: unknown
            CommandNames.UNALIAS -> rest?.let(Command::Unalias) ?: unknown
            CommandNames.SHORTCUT -> Command.Shortcut(args)
            CommandNames.WIDGET -> parseWidget(args)?.let(Command::Widget) ?: unknown
            CommandNames.VPN -> parseVpn(rest?.lowercase())?.let(Command::Vpn) ?: unknown
            CommandNames.VOICE -> Command.Voice.takeIf { rest == null } ?: unknown
            else -> Command.Open(tokens.joinToString(" "))
        }
    }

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

    private fun parseWidget(args: List<String>): WidgetAction? {
        if (args.isEmpty()) return WidgetAction.Toggle
        val rest = args.drop(1).joinToString(" ").ifEmpty { null }
        return when (args.first().lowercase()) {
            CommandNames.WIDGET_ADD -> WidgetAction.Add(rest)
            CommandNames.WIDGET_REMOVE -> rest?.toIntOrNull()?.let(WidgetAction::Remove)
            CommandNames.WIDGET_PURGE -> WidgetAction.Purge.takeIf { rest == null }
            else -> null
        }
    }

    private fun parseHistory(word: String?): Command? = when (word) {
        null -> Command.History
        CommandNames.HISTORY_CLEAR -> Command.ClearHistory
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
