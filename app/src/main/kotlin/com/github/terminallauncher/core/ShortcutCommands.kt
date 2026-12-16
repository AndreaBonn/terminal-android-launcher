package com.github.terminallauncher.core

/**
 * `sc`: `sc <app>` lists the app's shortcuts numbered, `sc <app> <numero|nome>` opens one. The app is the
 * longest leading run of words that names exactly one app, so both "sc google maps 2" and
 * "sc whatsapp kasia" work.
 */
object ShortcutCommands {
    fun reply(command: Command.Shortcut, apps: List<AppEntry>, source: ShortcutSource): Reply {
        if (!source.isHome()) return Reply.error(Messages.SHORTCUTS_NEED_HOME)
        if (command.args.isEmpty()) return Reply.text(*Messages.SHORTCUTS_USAGE.toTypedArray())
        for (split in command.args.size downTo 1) {
            val app = appNamed(command.args.take(split).joinToString(" "), apps) ?: continue
            val selector = command.args.drop(split).joinToString(" ")
            return if (selector.isEmpty()) list(app, source) else open(app, selector, source)
        }
        return ambiguityOrNotFound(command.args, apps)
    }

    private fun strongMatches(name: String, apps: List<AppEntry>): List<AppMatch> =
        AppMatcher.match(name, apps).filter { it.rank <= MatchRank.WORD_PREFIX }

    private fun appNamed(name: String, apps: List<AppEntry>): AppEntry? {
        val matches = strongMatches(name, apps)
        return (matches.filter { it.rank == MatchRank.EXACT }.singleOrNull() ?: matches.singleOrNull())?.entry
    }

    /** No leading run names one app: list the apps of the longest run several match, so the user can pick. */
    private fun ambiguityOrNotFound(args: List<String>, apps: List<AppEntry>): Reply {
        for (split in args.size downTo 1) {
            val name = args.take(split).joinToString(" ")
            val matches = strongMatches(name, apps)
            if (matches.size > 1) return Reply.text(Messages.closeMatches(name), *matches.map { "  ${it.entry.label}" }.toTypedArray())
        }
        return Reply.error(Messages.appNotFound(args.joinToString(" ")))
    }

    private fun list(app: AppEntry, source: ShortcutSource): Reply {
        val shortcuts = Shortcuts.numbered(source.shortcutsOf(app))
        if (shortcuts.isEmpty()) return Reply.text(Messages.noShortcuts(app.label))
        val lines = shortcuts.mapIndexed { index, shortcut -> "  ${index + 1}  ${describe(shortcut)}" }
        return Reply.text(Messages.shortcutsOf(app.label), *lines.toTypedArray())
    }

    private fun open(app: AppEntry, selector: String, source: ShortcutSource): Reply =
        when (val selection = Shortcuts.select(source.shortcutsOf(app), selector)) {
            is ShortcutSelection.One -> Reply(listOf(source.start(selection.shortcut)))
            is ShortcutSelection.Disabled -> Reply.error(
                Messages.shortcutDisabled(selection.shortcut.label, selection.shortcut.disabledReason),
            )
            is ShortcutSelection.Many -> Reply.text(
                Messages.closeMatches(selector),
                *selection.shortcuts.map { "  ${it.label}" }.toTypedArray(),
            )
            ShortcutSelection.None -> list(app, source)
        }

    private fun describe(shortcut: ShortcutEntry): String =
        if (shortcut.enabled) shortcut.label else Messages.shortcutDisabled(shortcut.label, shortcut.disabledReason)
}
