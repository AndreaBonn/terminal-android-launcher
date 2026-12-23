package com.github.terminallauncher.core

import java.time.LocalDateTime

/** Opens an app and returns the line to print (implemented by platform/AppLauncher). */
fun interface AppOpener {
    fun open(app: AppEntry): TerminalLine
}

/** Everything the dispatcher acts through, grouped so its constructor stays small. */
data class Services(
    val opener: AppOpener,
    val profiles: ProfileControl,
    val system: SystemActions,
    val settings: SettingsControl,
    val aliases: AliasStore,
    val shortcuts: ShortcutSource,
    val widgets: WidgetController,
    val vpn: VpnControl,
    val voice: VoiceProbe = VoiceProbe { null },
    val systemInfo: SystemInfoSource? = null,
    val contacts: ContactDirectory = ContactDirectory.None,
    val contactActions: ContactActions = ContactActions.None,
    val notifications: NotificationAccess = NotificationAccess.None,
    val notificationList: NotificationList = NotificationList(),
    val usage: UsageBook = UsageBook(),
    val calendar: CalendarDirectory = CalendarDirectory.None,
    val lockWallpaper: LockWallpaperControl = LockWallpaperControl.None,
    val clock: () -> LocalDateTime = LocalDateTime::now,
)

/**
 * Runs a line: parse, then either a command or an app by name. An app is picked only on an exact match or when
 * a single candidate is left; several candidates are listed, so a fuzzy match never acts on the wrong app.
 */
class Dispatcher(private val apps: () -> List<AppEntry>, private val services: Services) : CommandHandler {
    private val opener get() = services.opener
    private val system get() = services.system

    override fun handle(line: String, history: List<String>): Reply {
        val reply = dispatch(line, history)
        // Same rule as CommandMemory.settle: a reply that opens with an error failed, and a failed line is no favorite
        if (reply.lines.firstOrNull()?.kind != LineKind.ERROR) services.usage.record(line)
        return reply
    }

    /** The widget names, read only when a `widget aggiungi <x> LxA` line needs to know whether the size is the name's. */
    private fun widgetNames(): List<String> = services.widgets.catalog().entries.map { it.name }

    private fun dispatch(line: String, history: List<String>): Reply = when (val command = CommandParser.parse(line, widgetNames = ::widgetNames)) {
        is Command.Calculate -> when (val result = Calculator.calculate(command.expression)) {
            is CalcResult.Value -> Reply.text("= ${result.formatted()}")
            is CalcResult.Error -> Reply.error(result.message)
        }
        Command.Empty -> Reply()
        Command.Clear -> Reply(clearScreen = true)
        is Command.ListApps -> listApps(command.filter)
        Command.History -> historyReply(history)
        // The screen prints the outcome: only it knows whether history.json could be emptied
        Command.ClearHistory -> Reply(effect = UiEffect.ClearHistory)
        Command.Favorites -> favoritesReply()
        is Command.Help -> helpReply(command.topic)
        is Command.Open -> openByNumber(line, command.query) ?: openAliasOrApp(command.query)
        is Command.Unknown -> CommandMenu.bareFreeArgument(command.line)?.let { Reply(it) } ?: Reply.error(Messages.commandNotFound(command.line))
        is Command.ToolCommand -> handleTool(command)
    }

    /** The commands that act on the phone or the launcher's own settings, as opposed to the terminal's screen. */
    private fun handleTool(command: Command.ToolCommand): Reply = when (command) {
        is Command.Info -> withApp(command.app) { SystemCommands.info(it, system) }
        is Command.Uninstall -> withApp(command.app, MatchRank.WORD_PREFIX) { SystemCommands.uninstall(it, system) }
        is Command.Settings -> SystemCommands.settings(command.page, system)
        is Command.Profile, is Command.Private -> ProfileCommands.reply(command, services.profiles)
        is Command.Theme -> if (command.name == null) {
            Reply(ThemeMenu.lines(services.settings.current.theme))
        } else {
            SettingsCommands.reply(command, services.settings)
        }
        is Command.Prompt, is Command.User, is Command.Boot -> SettingsCommands.reply(command, services.settings)
        is Command.Alias, is Command.Unalias -> AliasCommands.reply(command, services.aliases)
        is Command.Shortcut -> ShortcutCommands.reply(command, apps(), services.shortcuts)
        is Command.Widget -> WidgetCommands.reply(command.action, services.widgets)
        is Command.Vpn -> VpnCommands.reply(command, apps(), opener, services.vpn)
        is Command.Search -> WebSearch.reply(command.query, system)
        is Command.Navigate -> Navigate.reply(command.place, system)
        is Command.Timer -> AlarmCommands.timer(command.length, system)
        is Command.Alarm -> AlarmCommands.alarm(command.time, system)
        is Command.Reach -> ContactCommands.reply(command, ContactEnv(services.contacts, services.contactActions, apps, opener))
        is Command.Notifications -> NotificationCommands.reply(command.action, services.notifications, services.notificationList)
        is Command.Remove -> NotificationCommands.remove(command.action, services.notifications, services.notificationList)
        Command.Voice -> VoiceCommands.reply(services.voice)
        Command.Agenda -> AgendaCommands.reply(services.calendar, services.clock)
        is Command.Wallpaper -> WallpaperCommands.reply(command.action, services.lockWallpaper)
        Command.SysInfo -> services.systemInfo?.let { Reply.text(*formatSystemFacts(it.read()).toTypedArray()) }
            ?: Reply.error("informazioni di sistema non disponibili")
    }

    /** `apri <n>` opens app n of the full `ls` list, unless an alias or an app is named exactly that (D11). */
    private fun openByNumber(line: String, query: String): Reply? {
        val number = AppList.numberOf(line) ?: return null
        if (services.aliases.book.entries.containsKey(query.trim().lowercase())) return null
        if (AppMatcher.match(query, apps()).any { it.rank == MatchRank.EXACT }) return null
        val app = AppList.byNumber(apps(), number) ?: return Reply.error(AppList.outOfRange(apps()))
        return Reply(listOf(opener.open(app)))
    }

    /** Commands are matched first by the parser; then an alias with this exact name; then an app. */
    private fun openAliasOrApp(query: String): Reply {
        val target = services.aliases.book.entries[query.trim().lowercase()]
            ?: return withApp(query) { Reply(listOf(opener.open(it))) }
        return when (target) {
            is AliasTarget.Link -> openLink(target)
            is AliasTarget.App -> openAliasApp(query.trim(), target.query)
        }
    }

    /** Only strong matches (exact, prefix, word prefix) count; one strong match opens even beside weak ones. */
    private fun openAliasApp(alias: String, appQuery: String): Reply {
        val strong = AppMatcher.match(appQuery, apps()).filter { it.rank <= MatchRank.WORD_PREFIX }
        val target = strong.filter { it.rank == MatchRank.EXACT }.singleOrNull() ?: strong.singleOrNull()
        return when {
            target != null -> Reply(listOf(opener.open(target.entry)))
            strong.isEmpty() -> Reply.error(Messages.aliasAppMissing(alias))
            else -> Reply.text(Messages.closeMatches(appQuery), *strong.map { "  ${it.entry.label}" }.toTypedArray())
        }
    }

    private fun openLink(link: AliasTarget.Link): Reply =
        if (system.view(LinkIntent.of(link))) Reply.text(Messages.linkOpened(link.uri)) else Reply.error(Messages.noAppForLink(link.uri))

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
            matches.isEmpty() -> notFound(query)
            else -> Reply.text(Messages.closeMatches(query), *matches.map { "  ${it.entry.label}" }.toTypedArray())
        }
    }

    /** Several words that match nothing read as a command; a single name is an app, with the closest ones. */
    private fun notFound(query: String): Reply {
        val words = query.trim().split(WHITESPACE)
        if (words.size > 1) return Reply.error(Messages.commandNotFound(words.first()))
        val closest = AppMatcher.closest(query, apps(), MAX_SUGGESTIONS).map { it.label }
        val lines = listOf(TerminalLine(Messages.appNotFound(query), LineKind.ERROR)) +
            listOfNotNull(closest.takeIf { it.isNotEmpty() }?.let { TerminalLine(Messages.suggestions(it)) })
        return Reply(lines)
    }

    private fun listApps(filter: String?): Reply {
        val matches = AppFilter.filter(apps(), filter)
        if (matches.isEmpty()) return if (filter != null) Reply.text(Messages.noAppContains(filter)) else Reply()
        return Reply(AppList.rows(apps(), filter))
    }

    private fun historyReply(history: List<String>): Reply {
        if (history.isEmpty()) return Reply.text(Messages.NO_HISTORY)
        val first = (history.size - HISTORY_SHOWN).coerceAtLeast(0)
        return Reply(HistoryRows.rows(firstNumber = first + 1, lines = history.drop(first)))
    }

    /** `1  whatsapp kasia  (23)`: lines padded to the longest, counts right-aligned; the chips run them again. */
    private fun favoritesReply(): Reply {
        val top = services.usage.top(FAVORITES_SHOWN)
        if (top.isEmpty()) return Reply.text(Messages.NO_FAVORITES)
        val width = top.maxOf { it.line.length }
        val counts = top.map { "(${it.count})" }
        val countWidth = counts.maxOf { it.length }
        val texts = top.mapIndexed { index, entry -> "${entry.line.padEnd(width)}  ${counts[index].padStart(countWidth)}" }
        return Reply(HistoryRows.rows(firstNumber = 1, lines = top.map { it.line }, texts = texts), chips = top.map { Chip(it.line) })
    }

    private fun helpReply(topic: String?): Reply {
        val page = HelpTexts.page(topic)
            ?: return Reply.error(Messages.noHelp(topic.orEmpty())).let { it.copy(lines = it.lines + HelpTexts.GENERAL.map(::TerminalLine)) }
        return Reply.text(*page.toTypedArray())
    }

    private companion object {
        const val MAX_SUGGESTIONS = 3
        const val HISTORY_SHOWN = 30
        const val FAVORITES_SHOWN = 5
        val WHITESPACE = Regex("\\s+")
    }
}
