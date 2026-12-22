package com.github.terminallauncher.ui

import com.github.terminallauncher.core.CommandParser
import com.github.terminallauncher.core.NameQuestion
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.core.SettingsControl

/** The first-start question as the ViewModel lives it: open until the first line, which is a name or a command. */
class NameQuestionController(
    private val control: SettingsControl?,
    private val aliasNames: () -> List<String>,
    asked: Boolean,
) {
    /** Open only when settings can be saved and the question was never answered. */
    var open: Boolean = control != null && !asked
        private set

    /** The reply when [line] is the answer; null when the question is closed or a command came instead of a name. */
    fun answer(line: String): Reply? {
        val settings = control?.takeIf { open } ?: return null
        open = false
        val words = CommandParser.commandWords + aliasNames().map { it.lowercase() }
        if (NameQuestion.takes(line, words)) return NameQuestion.answer(line, settings)
        NameQuestion.close(settings)
        return null
    }

    /** A command ran without being typed at the prompt (the mic): the question ends, no name is saved. */
    fun closeForCommand() {
        if (open) control?.let(NameQuestion::close)
        open = false
    }
}
