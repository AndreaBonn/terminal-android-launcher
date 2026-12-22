package com.github.terminallauncher.core

/**
 * Last [MAX_ENTRIES] submitted lines, oldest first, without consecutive duplicates, plus an Up/Down cursor.
 * Immutable: every operation returns a new History. `current` is the line to show, null when not navigating.
 */
data class History(val entries: List<String> = emptyList(), private val cursor: Int? = null) {

    val current: String?
        get() = cursor?.let { entries.getOrNull(it) ?: "" }

    fun add(line: String): History {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return copy(cursor = null)
        val appended = if (entries.lastOrNull() == trimmed) entries else entries + trimmed
        return History(appended.takeLast(MAX_ENTRIES), cursor = null)
    }

    fun up(): History {
        if (entries.isEmpty()) return this
        val position = cursor ?: entries.size
        return copy(cursor = (position - 1).coerceAtLeast(0))
    }

    fun down(): History {
        val position = cursor ?: return this
        return copy(cursor = (position + 1).coerceAtMost(entries.size))
    }

    companion object {
        const val MAX_ENTRIES = 50
    }
}

/** The rows of `cronologia` and `fav`: each line is a tap target that runs or fills the prompt as [TapRun] decides (R5). */
object HistoryRows {
    const val GUIDE = "tocca una riga: i comandi che aprono o mostrano partono subito, gli altri si scrivono qui sotto e li confermi con Invio"

    fun action(line: String) = LineAction(command = line, runsAtOnce = TapRun.runsAtOnce(line), label = line)

    /** [firstNumber] is the real position of the first of [lines]; [texts] is what is drawn for each, the line itself by default. */
    fun rows(firstNumber: Int, lines: List<String>, texts: List<String> = lines): List<TerminalLine> {
        val items = lines.mapIndexed { index, line ->
            NumberedRows.Item(texts[index], action(line), number = firstNumber + index)
        }
        return NumberedRows.format(listOf(NumberedRows.Group(null, items)), GUIDE)
    }
}
