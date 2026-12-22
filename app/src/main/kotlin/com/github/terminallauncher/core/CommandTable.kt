package com.github.terminallauncher.core

/** The commands migrated to the table so far: parser, completion and help read their subcommands from here. */
internal object CommandTable {
    val widget = CommandSpec(
        name = CommandNames.WIDGET,
        synonyms = emptyList(),
        args = listOf(
            ArgNode.Word(CommandNames.WIDGET_ADD, next = ArgNode.FreeText("[nome|n]")),
            ArgNode.Word(CommandNames.WIDGET_REMOVE, next = ArgNode.Number),
            ArgNode.Word(CommandNames.WIDGET_PURGE),
        ),
        help = "mostra o nasconde il pannello",
    )

    val specs: List<CommandSpec> = listOf(widget)

    /** The entry whose name or synonym is [word], case-insensitively; null for a command not migrated yet. */
    fun spec(word: String): CommandSpec? {
        val lower = word.lowercase()
        return specs.firstOrNull { lower == it.name || lower in it.synonyms }
    }

    /** The literal subcommands of [spec], in table order. */
    fun words(spec: CommandSpec): List<ArgNode.Word> = spec.args.filterIsInstance<ArgNode.Word>()

    /** The subcommand of [spec] that [token] spells, case-insensitively. */
    fun subcommand(spec: CommandSpec, token: String): ArgNode.Word? =
        words(spec).firstOrNull { it.word == token.lowercase() }

    /** The usage line of each subcommand, such as `widget aggiungi [nome|n]`; the help page shows them verbatim. */
    fun synopsis(spec: CommandSpec): List<String> = words(spec).map { word -> "${spec.name} ${usage(word)}" }

    /** The subcommand with its argument placeholder, such as `aggiungi [nome|n]`. */
    fun usage(word: ArgNode.Word): String = listOfNotNull(word.word, placeholder(word.next)).joinToString(" ")

    private fun placeholder(node: ArgNode?): String? = when (node) {
        is ArgNode.FreeText -> node.placeholder
        ArgNode.Number -> "<n>"
        is ArgNode.Word -> node.word
        is ArgNode.Choice -> node.values.joinToString("|", "[", "]")
        is ArgNode.Dynamic -> null
        null -> null
    }
}
