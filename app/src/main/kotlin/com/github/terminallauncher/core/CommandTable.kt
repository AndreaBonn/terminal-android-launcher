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

    val theme = CommandSpec(
        name = CommandNames.THEME,
        synonyms = emptyList(),
        args = listOf(ArgNode.Dynamic(ValueSource.THEMES)),
        help = "cambia i colori del terminale",
    )

    val boot = CommandSpec(
        name = CommandNames.BOOT,
        synonyms = emptyList(),
        args = listOf(ArgNode.Choice(listOf(CommandNames.YES, CommandNames.NO))),
        help = "l'effetto all'accensione",
    )

    val private = CommandSpec(
        name = CommandNames.PRIVATE,
        synonyms = emptyList(),
        args = listOf(ArgNode.Word(CommandNames.PRIVATE_OPEN), ArgNode.Word(CommandNames.PRIVATE_CLOSE)),
        help = "spazio privato",
    )

    val vpn = CommandSpec(
        name = CommandNames.VPN,
        synonyms = emptyList(),
        args = listOf(ArgNode.Word(CommandNames.VPN_UP), ArgNode.Word(CommandNames.VPN_DOWN), ArgNode.Word(CommandNames.VPN_NORD)),
        help = "da solo apre Tailscale",
    )

    val profile = CommandSpec(
        name = CommandNames.PROFILE,
        synonyms = emptyList(),
        args = listOf(ArgNode.Word(CommandNames.PROFILE_WORK, next = ArgNode.Choice(listOf(CommandNames.PAUSE, CommandNames.RESUME)))),
        help = "stato del profilo di lavoro",
    )

    val wallpaper = CommandSpec(
        name = CommandNames.WALLPAPER,
        synonyms = emptyList(),
        args = listOf(
            ArgNode.Word(CommandNames.WALLPAPER_LOCK, next = ArgNode.Choice(listOf(CommandNames.WALLPAPER_CONFIRM))),
            ArgNode.Word(CommandNames.WALLPAPER_RESTORE),
        ),
        help = "sfondo del blocco schermo",
    )

    val specs: List<CommandSpec> = listOf(widget, theme, boot, private, vpn, profile, wallpaper)

    /** The accented spellings that mean the plain word of the table. */
    private val ACCENTS = mapOf(CommandNames.YES_ACCENTED to CommandNames.YES, CommandNames.VPN_DOWN_ACCENTED to CommandNames.VPN_DOWN)

    /** A typed token as the table spells it: lower case, and `sì` or `giù` as `si` or `giu`. */
    fun fold(token: String): String = token.lowercase().let { ACCENTS[it] ?: it }

    /** The nodes that may follow [tokens] typed after the command: the first level when none was typed yet. */
    fun levelAfter(spec: CommandSpec, tokens: List<String>): List<ArgNode> =
        tokens.fold(spec.args) { level, token -> level.flatMap { next(it, token) } }

    private fun next(node: ArgNode, token: String): List<ArgNode> = when (node) {
        is ArgNode.Word -> if (node.word == fold(token)) listOfNotNull(node.next) else emptyList()
        is ArgNode.Choice -> if (fold(token) in node.values) listOfNotNull(node.next) else emptyList()
        is ArgNode.Dynamic -> listOfNotNull(node.next)
        else -> emptyList()
    }

    /** A subcommand of [spec] and the value of its choice, when [args] spell exactly that. */
    data class Spelled(val word: String, val option: String?)

    fun spell(spec: CommandSpec, args: List<String>): Spelled? {
        val word = subcommand(spec, args.firstOrNull() ?: return null) ?: return null
        val rest = args.drop(1)
        if (rest.isEmpty()) return Spelled(word.word, null)
        val choice = word.next as? ArgNode.Choice ?: return null
        val option = rest.singleOrNull()?.let(::fold)?.takeIf { it in choice.values } ?: return null
        return Spelled(word.word, option)
    }

    /** The entry whose name or synonym is [word], case-insensitively; null for a command not migrated yet. */
    fun spec(word: String): CommandSpec? {
        val lower = word.lowercase()
        return specs.firstOrNull { lower == it.name || lower in it.synonyms }
    }

    /** The literal subcommands of [spec], in table order. */
    fun words(spec: CommandSpec): List<ArgNode.Word> = spec.args.filterIsInstance<ArgNode.Word>()

    /** The subcommand of [spec] that [token] spells, case-insensitively. */
    fun subcommand(spec: CommandSpec, token: String): ArgNode.Word? =
        words(spec).firstOrNull { it.word == fold(token) }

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
