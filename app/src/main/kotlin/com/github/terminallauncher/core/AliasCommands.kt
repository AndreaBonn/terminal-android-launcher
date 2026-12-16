package com.github.terminallauncher.core

/** `alias`, `alias nome=destinazione`, `togli-alias nome`. */
object AliasCommands {
    fun reply(command: Command, aliases: AliasStore): Reply = when (command) {
        is Command.Alias -> if (command.name == null || command.destination == null) {
            list(aliases.book)
        } else {
            define(command.name, command.destination, aliases)
        }
        is Command.Unalias -> remove(command.name, aliases)
        else -> Reply()
    }

    private fun list(book: AliasBook): Reply {
        if (book.entries.isEmpty()) return Reply.text(Messages.NO_ALIASES)
        return Reply.text(*book.entries.toSortedMap().map { (name, target) -> "$name = ${describe(target)}" }.toTypedArray())
    }

    private fun define(name: String, destination: String, aliases: AliasStore): Reply =
        when (val result = aliases.book.add(name, destination)) {
            is AliasResult.Rejected -> Reply.error(Messages.aliasRejected(result.reason))
            is AliasResult.Added -> SettingsCommands.saved(aliases.save(result.book), Messages.aliasAdded(name.lowercase(), destination))
        }

    private fun remove(name: String, aliases: AliasStore): Reply {
        val key = name.lowercase()
        if (key !in aliases.book.entries) return Reply.error(Messages.aliasUnknown(key))
        return SettingsCommands.saved(aliases.save(aliases.book.remove(key)), Messages.aliasRemoved(key))
    }

    fun describe(target: AliasTarget): String = when (target) {
        is AliasTarget.App -> target.query
        is AliasTarget.Link -> target.uri
    }
}
