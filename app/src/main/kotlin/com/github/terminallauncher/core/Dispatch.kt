package com.github.terminallauncher.core

/** Opens an app and returns the line to print (implemented by platform/AppLauncher). */
fun interface AppOpener {
    fun open(app: AppEntry): TerminalLine
}

/**
 * Runs a line: parse, then either a command or an app by name. An app is picked only on an exact match or when
 * a single candidate is left; several candidates are listed, so a fuzzy match never acts on the wrong app.
 */
class Dispatcher(
    private val apps: () -> List<AppEntry>,
    private val opener: AppOpener,
    private val profiles: ProfileControl,
    private val system: SystemActions,
    private val settings: SettingsControl,
) : CommandHandler {

    override fun handle(line: String, history: List<String>): Reply = when (val command = CommandParser.parse(line)) {
        Command.Empty -> Reply()
        Command.Clear -> Reply(clearScreen = true)
        Command.ListApps -> Reply.text(*apps().map { it.label }.sortedBy { it.lowercase() }.toTypedArray())
        Command.History -> historyReply(history)
        is Command.Help -> helpReply(command.topic)
        is Command.Open -> withApp(command.query) { Reply(listOf(opener.open(it))) }
        is Command.Info -> withApp(command.app) { SystemCommands.info(it, system) }
        is Command.Uninstall -> withApp(command.app, MatchRank.WORD_PREFIX) { SystemCommands.uninstall(it, system) }
        is Command.Settings -> SystemCommands.settings(command.page, system)
        is Command.Profile, is Command.Private -> ProfileCommands.reply(command, profiles)
        is Command.Theme, is Command.Prompt, is Command.Boot -> SettingsCommands.reply(command, settings)
        is Command.Unknown -> Reply.error(Messages.commandNotFound(command.line))
    }

    /**
     * Acts on the single exact match, or on the only candidate if its rank is at least [weakest]; otherwise
     * lists the candidates. Uninstall asks for WORD_PREFIX so a typo never targets another app.
     */
    private fun withApp(query: String, weakest: MatchRank = MatchRank.FUZZY, action: (AppEntry) -> Reply): Reply {
        val matches = AppMatcher.match(query, apps())
        val exact = matches.filter { it.rank == MatchRank.EXACT }
        val target = exact.singleOrNull() ?: matches.singleOrNull()?.takeIf { it.rank <= weakest }
        return when {
            target != null -> action(target.entry)
            matches.isEmpty() -> Reply.error(Messages.appNotFound(query))
            else -> Reply.text(Messages.closeMatches(query), *matches.map { "  ${it.entry.label}" }.toTypedArray())
        }
    }

    private fun historyReply(history: List<String>): Reply {
        if (history.isEmpty()) return Reply.text(Messages.NO_HISTORY)
        return Reply.text(*history.mapIndexed { index, line -> "${index + 1}  $line" }.toTypedArray())
    }

    private fun helpReply(topic: String?): Reply {
        val page = HelpTexts.page(topic) ?: return Reply.error(Messages.noHelp(topic.orEmpty()))
        return Reply.text(*page.toTypedArray())
    }
}
