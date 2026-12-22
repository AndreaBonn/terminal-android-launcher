package com.github.terminallauncher.core

/** One candidate of a dynamic argument; [note] is shown after it, such as `(attuale)`. */
internal data class MenuValue(val text: String, val note: String? = null)

/** The O3 menu of a command typed alone: one numbered row per subcommand or value, generated from its table entry. */
internal object CommandMenu {
    /** A guide line on top, then a tappable row per action; a row follows [TapRun], one needing an argument waits. */
    fun lines(spec: CommandSpec, values: (ValueSource) -> List<MenuValue> = { emptyList() }): List<TerminalLine> {
        val items = spec.args.flatMap { rowsOf(spec, it, values) }
        val waits = items.none { it.action?.runsAtOnce == true }
        return NumberedRows.format(listOf(NumberedRows.Group(null, items)), Messages.menuGuide(spec.name, waits))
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

    private const val APP_HINT = "per l'elenco delle app scrivi ls"
    private const val ALIAS_HINT = "per vederli scrivi alias"

    /**
     * What a command that needs a free argument prints when typed alone: what to write and a way to find it.
     * Null for a line that is not exactly one such command, so the dispatcher keeps its own error.
     */
    fun bareFreeArgument(line: String): List<TerminalLine>? {
        val word = CommandParser.tokenize(line).singleOrNull() ?: return null
        val spec = CommandTable.spec(word) ?: return null
        val node = spec.args.singleOrNull() ?: return null
        val placeholder = when {
            node is ArgNode.Dynamic && node.source == ValueSource.APPS -> "<app>"
            node is ArgNode.FreeText -> node.placeholder
            else -> return null
        }
        val usage = "${spec.name} $placeholder: ${spec.help}"
        val lines = if (CommandTable.takesApp(spec)) {
            listOf(usage, "scrivi ${spec.name} e il nome dell'app, per esempio: ${spec.name} chrome", APP_HINT)
        } else {
            listOf(usage, "scrivi ${spec.name} e il nome dell'alias; $ALIAS_HINT")
        }
        return lines.map(::TerminalLine)
    }
}
