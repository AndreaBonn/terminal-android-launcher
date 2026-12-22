package com.github.terminallauncher.core

/**
 * The one format of every numbered list: numbers right-aligned to the widest, items indented under an optional
 * group header, an optional one-line guide on top. Each item row carries its own [LineAction].
 */
object NumberedRows {
    private const val INDENT = "  "
    private const val GAP = "  "

    /**
     * [number] is null for the next in sequence; give it when the list shows a slice of a longer numbering.
     * [app] keeps the icon of an app row.
     */
    data class Item(val text: String, val action: LineAction? = null, val number: Int? = null, val app: AppRef? = null)

    /** [header] null prints the items flush left; otherwise it is a line of its own and the items sit under it. */
    data class Group(val header: String?, val items: List<Item>)

    fun format(groups: List<Group>, guide: String? = null): List<TerminalLine> {
        val numbered = numberItems(groups)
        val width = numbered.maxOfOrNull { it.toString().length } ?: 0
        val lines = mutableListOf<TerminalLine>()
        guide?.let { lines += TerminalLine(it) }
        var index = 0
        for (group in groups) {
            if (group.items.isEmpty()) continue
            group.header?.let { lines += TerminalLine(it) }
            val indent = if (group.header == null) "" else INDENT
            for (item in group.items) {
                val number = numbered[index++].toString().padStart(width)
                lines += TerminalLine("$indent$number$GAP${item.text}", app = item.app, action = item.action)
            }
        }
        return lines
    }

    private fun numberItems(groups: List<Group>): List<Int> {
        var next = 1
        return groups.flatMap { it.items }.map { item ->
            val number = item.number ?: next
            next = number + 1
            number
        }
    }
}
