package com.github.terminallauncher.core

/**
 * Decides whether a tapped row runs at once or only fills the prompt (decision D8). Wider than [QuickRun], which the
 * mic keeps: a tap is deliberate, a misheard word is not. Adds `widget aggiungi <x>` and `chiama|sms <nome> <n>`;
 * and `notifiche <n>` (it opens what the notification opens); anything that changes or deletes still waits for
 * Enter, and so does a new command, by default.
 */
object TapRun {
    fun runsAtOnce(line: String): Boolean {
        if (QuickRun.runsAtOnce(line)) return true
        return when (val command = CommandParser.parse(line)) {
            is Command.Widget -> command.action is WidgetAction.Add
            is Command.Reach -> command.kind in CALL_KINDS && endsWithNumber(command.argument)
            is Command.Notifications -> command.action is NotificationAction.Open
            else -> false
        }
    }

    private val CALL_KINDS = setOf(ContactKind.CALL, ContactKind.SMS)

    /** A name followed by the number of the match: `mario 2`, never `2` alone or `mario`. */
    private fun endsWithNumber(argument: String?): Boolean {
        val words = argument?.trim()?.split(Regex("\\s+")).orEmpty()
        return words.size >= 2 && words.last().all(Char::isDigit)
    }
}
