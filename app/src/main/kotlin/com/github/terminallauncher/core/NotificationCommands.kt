package com.github.terminallauncher.core

/** What a tap on a notification did: [GONE] when it is no longer there or can no longer be opened. */
enum class OpenOutcome { OPENED, GONE, NO_ACCESS }

/** Sends the tap of one notification, found by its key. Implemented by platform/NotificationOpener (I6). */
fun interface NotificationOpening {
    fun open(key: String): OpenOutcome
}

/** Removes notifications by key; the platform implementation is the only place that cancels one (I6). */
fun interface NotificationDismissing {
    /** Cancels the notifications of [keys] that are still there; [Dismissal.NoAccess] when the listener is not bound. */
    fun dismiss(keys: List<String>): Dismissal
}

/** What a removal did: how many notifications it cancelled, or that nothing could be asked of the system. */
sealed interface Dismissal {
    data class Removed(val count: Int) : Dismissal
    data object NoAccess : Dismissal
}

/** What the `notifiche` command needs from the phone. */
interface NotificationAccess : NotificationOpening, NotificationDismissing {
    fun isGranted(): Boolean

    /** The rows of the band as of now. */
    fun rows(): List<NotificationRow>

    /** Every row the band stands for, the ones folded into `+N altre` included: what `rm alert tutto` removes. */
    fun allRows(): List<NotificationRow>

    /** Opens the system page where the user turns the access on or off; false when no page answers. */
    fun openAccessSettings(): Boolean

    object None : NotificationAccess {
        override fun isGranted() = false
        override fun rows(): List<NotificationRow> = emptyList()
        override fun allRows(): List<NotificationRow> = emptyList()
        override fun open(key: String) = OpenOutcome.GONE
        override fun dismiss(keys: List<String>): Dismissal = Dismissal.NoAccess
        override fun openAccessSettings() = false
    }
}

/** `notifiche`, `notifiche <n>` and `notifiche accesso` (assets/plan.md, fase 15). Nothing here reads message text (I7). */
/** The rows `notifiche` printed last: `notifiche <n>` counts on this list, not on whatever the band shows by then. */
class NotificationList {
    var rows: List<NotificationRow> = emptyList()
}

object NotificationCommands {
    const val NOT_GRANTED = "accesso alle notifiche non attivo: notifiche accesso"
    const val GONE = "notifica non più disponibile"
    const val OUT_OF_LIST = "numero fuori elenco"
    private const val GRANTED = "accesso alle notifiche attivo"
    private const val NONE = "nessuna notifica"
    private const val OPENING_SETTINGS = "apro le impostazioni dell'accesso alle notifiche"
    private const val UNAVAILABLE = "questa azione non è disponibile su questo telefono"
    private const val OPEN_GUIDE = "tocca una riga per aprirla"
    private const val REMOVE_GUIDE = "tocca una riga per toglierla, poi premi Invio"

    /** The line for a tap that opened nothing; null when it opened. */
    fun failure(outcome: OpenOutcome): String? = when (outcome) {
        OpenOutcome.OPENED -> null
        OpenOutcome.GONE -> GONE
        OpenOutcome.NO_ACCESS -> NOT_GRANTED
    }

    fun reply(action: NotificationAction, access: NotificationAccess, memory: NotificationList = NotificationList()): Reply = when (action) {
        NotificationAction.Access ->
            if (access.openAccessSettings()) Reply.text(OPENING_SETTINGS) else Reply.error(UNAVAILABLE)
        NotificationAction.List -> if (access.isGranted()) list(access.rows(), memory) else Reply.error(NOT_GRANTED)
        is NotificationAction.Open -> if (access.isGranted()) open(action.number, access, memory) else Reply.error(NOT_GRANTED)
    }

    /** Prints the rows and remembers them: the numbers on screen are the numbers `notifiche <n>` will count on. */
    private fun list(rows: List<NotificationRow>, memory: NotificationList): Reply {
        memory.rows = rows.filter { it.keys.isNotEmpty() }
        if (rows.isEmpty()) return Reply.text(GRANTED, NONE)
        val lines = numberedLines(rows, OPEN_GUIDE, "apri notifica") { "notifiche $it" }
        return Reply(listOf(TerminalLine(GRANTED)) + lines)
    }

    /**
     * The rows that stand for notifications, numbered like [NotificationList]; the `+N altre` line stays a plain line
     * after them. Each numbered row carries [command] of its number, run or waiting as [TapRun] says.
     */
    private fun numberedLines(rows: List<NotificationRow>, guide: String, verb: String, command: (Int) -> String): List<TerminalLine> {
        val listed = rows.filter { it.keys.isNotEmpty() }
        val items = listed.mapIndexed { index, row ->
            val text = command(index + 1)
            NumberedRows.Item(row.text, LineAction(text, TapRun.runsAtOnce(text), "$verb ${row.description}"))
        }
        val remainder = rows.filter { it.keys.isEmpty() }.map { TerminalLine(it.text) }
        return NumberedRows.format(listOf(NumberedRows.Group(null, items)), guide.takeIf { items.isNotEmpty() }) + remainder
    }

    /**
     * The number refers to the last printed list. A row stands for one or more notifications: the newest still
     * there opens; when none is, the row is gone, and no other notification is opened in its place.
     */
    private fun open(number: Int, access: NotificationAccess, memory: NotificationList): Reply {
        val row = memory.rows.getOrNull(number - 1) ?: return Reply.error(OUT_OF_LIST)
        for (key in row.keys) {
            when (access.open(key)) {
                OpenOutcome.OPENED -> return Reply.text("apro ${row.text}")
                OpenOutcome.NO_ACCESS -> return Reply.error(NOT_GRANTED)
                OpenOutcome.GONE -> Unit
            }
        }
        return Reply.error(GONE)
    }

    /** `rm alert [n|tutto]`: the number counts on the last printed list, like `notifiche <n>` (plan, fase 15). */
    fun remove(action: AlertAction?, access: NotificationAccess, memory: NotificationList): Reply = when {
        action == null -> Reply.error(REMOVE_USAGE)
        !access.isGranted() -> Reply.error(NOT_GRANTED)
        else -> when (action) {
            AlertAction.List -> listToRemove(access.rows(), memory)
            is AlertAction.One -> removeOne(action.number, access, memory)
            AlertAction.All -> removeAll(access)
        }
    }

    /** Same numbering as `notifiche`, plus one chip per row: a tap fills `rm alert <n>` and waits for Enter (Q17). */
    private fun listToRemove(rows: List<NotificationRow>, memory: NotificationList): Reply {
        memory.rows = rows.filter { it.keys.isNotEmpty() }
        if (memory.rows.isEmpty()) return Reply.text(NONE)
        val lines = numberedLines(rows, REMOVE_GUIDE, "togli notifica") { "rm alert $it" }
        val chips = memory.rows.mapIndexed { index, row -> Chip("${index + 1} ${row.text}", "rm alert ${index + 1}") }
        return Reply(lines, chips = chips + Chip("tutto", "rm alert tutto"))
    }

    /** The row is the one printed at that number, found again by its keys: what sits there now does not matter. */
    private fun removeOne(number: Int, access: NotificationAccess, memory: NotificationList): Reply {
        val row = memory.rows.getOrNull(number - 1) ?: return Reply.error(OUT_OF_LIST)
        return when (val result = access.dismiss(row.keys)) {
            Dismissal.NoAccess -> Reply.error(NOT_GRANTED)
            is Dismissal.Removed -> if (result.count > 0) Reply.text("tolta ${row.text}") else Reply.error(ALREADY_GONE)
        }
    }

    /** Every row the band stands for, the folded ones included; the other notifications of the shade stay (Q12, Q16). */
    private fun removeAll(access: NotificationAccess): Reply {
        val result = access.dismiss(access.allRows().flatMap { it.keys })
        return when {
            result == Dismissal.NoAccess -> Reply.error(NOT_GRANTED)
            result == Dismissal.Removed(0) -> Reply.text(NONE)
            result == Dismissal.Removed(1) -> Reply.text("tolta 1 notifica")
            else -> Reply.text("tolte ${(result as Dismissal.Removed).count} notifiche")
        }
    }

    const val REMOVE_USAGE = "uso: rm alert [n|tutto]"
    const val ALREADY_GONE = "notifica già sparita"
}
