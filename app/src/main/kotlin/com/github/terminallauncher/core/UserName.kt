package com.github.terminallauncher.core

/** The user part of the prompt, typed by the person: letters, digits, `.`, `_`, `-`, at most 20, accents dropped. */
object UserName {
    private const val MAX_LENGTH = 20
    private val VALID = Regex("[A-Za-z0-9._-]{1,$MAX_LENGTH}")

    /** The accent-free name, or null when [raw] is empty, too long or has any other character. */
    fun parse(raw: String): String? = Accents.strip(raw.trim()).takeIf { VALID.matches(it) }
}

/** The one-time question of the first start; the first line typed is the answer unless it is a command. */
object NameQuestion {
    /** Whether [line] is the answer: empty (skip) or a valid name whose first word is not a command or alias. */
    fun takes(line: String, commandWords: Set<String>): Boolean {
        val typed = line.trim()
        if (typed.isEmpty()) return true
        val firstWord = typed.substringBefore(' ').lowercase()
        return UserName.parse(typed) != null && firstWord !in commandWords
    }

    /** The answer: a name is saved, an empty line skips; the question is over either way. */
    fun answer(line: String, settings: SettingsControl): Reply {
        val name = UserName.parse(line)
        val saved = settings.update(settings.current.copy(user = name ?: settings.current.user, userAsked = true))
        return if (name == null) Reply() else SettingsCommands.saved(saved, Messages.userSet(name))
    }

    /** The first line was a command: no name is saved and the question does not come back. */
    fun close(settings: SettingsControl) {
        settings.update(settings.current.copy(userAsked = true))
    }
}
