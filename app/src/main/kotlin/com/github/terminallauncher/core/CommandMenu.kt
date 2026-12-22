package com.github.terminallauncher.core

/** One candidate of a dynamic argument; [note] is shown after it, such as `(attuale)`. */
internal data class MenuValue(val text: String, val note: String? = null)

/** The O3 menu of a command typed alone: one numbered row per subcommand or value, generated from its table entry. */
internal object CommandMenu {
    /** A guide line on top, then a tappable row per action; a row follows [TapRun], one needing an argument waits. */
    fun lines(spec: CommandSpec, values: (ValueSource) -> List<MenuValue> = { emptyList() }): List<TerminalLine> {
        val items = spec.args.flatMap { rowsOf(spec, it, values) }
        return NumberedRows.format(listOf(NumberedRows.Group(null, items)), Messages.menuGuide(spec.name))
    }

    private fun rowsOf(spec: CommandSpec, node: ArgNode, values: (ValueSource) -> List<MenuValue>): List<NumberedRows.Item> = when (node) {
        is ArgNode.Word -> listOf(wordRow(spec, node))
        is ArgNode.Choice -> node.values.map { value -> row(text = value, command = "${spec.name} $value", label = value) }
        is ArgNode.Dynamic -> values(node.source).map { value ->
            row(text = listOfNotNull(value.text, value.note).joinToString(" "), command = "${spec.name} ${value.text}", label = value.text)
        }
        else -> emptyList()
    }

    private fun wordRow(spec: CommandSpec, word: ArgNode.Word): NumberedRows.Item {
        val usage = CommandTable.usage(word)
        val needsArgument = word.next != null
        val command = "${spec.name} ${word.word}" + if (needsArgument) " " else ""
        return row(text = usage, command = command, label = word.word)
    }

    private fun row(text: String, command: String, label: String) = NumberedRows.Item(
        text = text,
        action = LineAction(command = command, runsAtOnce = !command.endsWith(" ") && TapRun.runsAtOnce(command), label = label),
    )
}
