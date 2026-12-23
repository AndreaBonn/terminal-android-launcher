package com.github.terminallauncher.core

/** The commands migrated to the table so far: parser, completion and help read their subcommands from here. */
internal object CommandTable {
    /** The words the table owns: subcommands and the values of their choices. */
    const val WIDGET_PURGE = "pulisci"
    const val WIDGET_STATUS = "stato"
    const val VPN_UP = "su"
    const val VPN_DOWN = "giu"
    const val VPN_DOWN_ACCENTED = "giù"
    const val VPN_NORD = "nord"
    const val WALLPAPER_LOCK = "blocco"
    const val WALLPAPER_RESTORE = "ripristina"
    const val WALLPAPER_CONFIRM = "conferma"
    const val NOTIFICATIONS_ACCESS = "accesso"
    const val REMOVE_ALERT = "alert"
    const val REMOVE_ALL = "tutto"
    const val YES = "si"
    const val YES_ACCENTED = "sì"
    const val NO = "no"
    const val PROFILE_WORK = "lavoro"
    const val PAUSE = "pausa"
    const val RESUME = "riprendi"
    const val PRIVATE_OPEN = "apri"
    const val PRIVATE_CLOSE = "chiudi"
    const val HISTORY_CLEAR = "pulisci"

    val widget = CommandSpec(
        name = CommandNames.WIDGET,
        synonyms = emptyList(),
        args = listOf(
            ArgNode.Word(CommandNames.WIDGET_ADD, next = ArgNode.FreeText("[nome|n] [LxA]")),
            ArgNode.Word(CommandNames.WIDGET_RESIZE, next = ArgNode.FreeText("<n> [LxA]")),
            ArgNode.Word(CommandNames.WIDGET_MOVE, next = ArgNode.FreeText("<n> <pagina>")),
            ArgNode.Word(CommandNames.WIDGET_REMOVE, next = ArgNode.Number),
            ArgNode.Word(WIDGET_PURGE),
            ArgNode.Word(WIDGET_STATUS),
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
        args = listOf(ArgNode.Choice(listOf(YES, NO))),
        help = "l'effetto all'accensione",
    )

    val private = CommandSpec(
        name = CommandNames.PRIVATE,
        synonyms = emptyList(),
        args = listOf(ArgNode.Word(PRIVATE_OPEN), ArgNode.Word(PRIVATE_CLOSE)),
        help = "spazio privato",
    )

    val vpn = CommandSpec(
        name = CommandNames.VPN,
        synonyms = emptyList(),
        args = listOf(ArgNode.Word(VPN_UP), ArgNode.Word(VPN_DOWN), ArgNode.Word(VPN_NORD)),
        help = "da solo apre Tailscale",
    )

    val profile = CommandSpec(
        name = CommandNames.PROFILE,
        synonyms = emptyList(),
        args = listOf(ArgNode.Word(PROFILE_WORK, next = ArgNode.Choice(listOf(PAUSE, RESUME)))),
        help = "stato del profilo di lavoro",
    )

    val wallpaper = CommandSpec(
        name = CommandNames.WALLPAPER,
        synonyms = emptyList(),
        args = listOf(
            ArgNode.Word(WALLPAPER_LOCK, next = ArgNode.Choice(listOf(WALLPAPER_CONFIRM))),
            ArgNode.Word(WALLPAPER_RESTORE),
        ),
        help = "sfondo del blocco schermo",
    )

    /** `history` is the English name of the same command; its one subcommand also reads `clear` (see [spellings]). */
    val history = CommandSpec(
        name = CommandNames.HISTORY,
        synonyms = listOf(CommandNames.SYNONYM_HISTORY),
        args = listOf(ArgNode.Word(HISTORY_CLEAR)),
        help = "gli ultimi comandi",
    )

    val remove = CommandSpec(
        name = CommandNames.REMOVE,
        synonyms = emptyList(),
        args = listOf(ArgNode.Word(REMOVE_ALERT, next = ArgNode.Choice(listOf(REMOVE_ALL)))),
        help = "toglie notifiche",
    )

    /** The notification numbers are not known to the table: a positive number is read by the parser. */
    val notifications = CommandSpec(
        name = CommandNames.NOTIFICATIONS,
        synonyms = emptyList(),
        args = listOf(ArgNode.Word(NOTIFICATIONS_ACCESS), ArgNode.Dynamic(ValueSource.NOTIFICATIONS)),
        help = "le notifiche",
    )

    /** `help` is the English name of the same command; the topics are the command names and two pages of their own. */
    val help = CommandSpec(
        name = CommandNames.HELP,
        synonyms = listOf(CommandNames.SYNONYM_HELP),
        args = listOf(ArgNode.Dynamic(ValueSource.COMMANDS)),
        help = "questa guida",
    )

    val settings = CommandSpec(
        name = CommandNames.SETTINGS,
        synonyms = emptyList(),
        args = listOf(ArgNode.Dynamic(ValueSource.SETTINGS_PAGES)),
        help = "pagine di sistema",
    )

    val open = appCommand(CommandNames.OPEN, "apre un'app")
    val info = appCommand(CommandNames.INFO, "informazioni dell'app")
    val uninstall = appCommand(CommandNames.UNINSTALL, "toglie un'app")
    val shortcut = appCommand(CommandNames.SHORTCUT, "scorciatoie dell'app")

    /** The argument is an alias name typed freely: `alias` lists them, nothing completes it. */
    val unalias = CommandSpec(
        name = CommandNames.UNALIAS,
        synonyms = emptyList(),
        args = listOf(ArgNode.FreeText("<alias>")),
        help = "toglie un alias",
    )

    private fun appCommand(name: String, help: String) =
        CommandSpec(name = name, synonyms = emptyList(), args = listOf(ArgNode.Dynamic(ValueSource.APPS)), help = help)

    val specs: List<CommandSpec> =
        listOf(widget, theme, boot, private, vpn, profile, wallpaper, history, remove, notifications, help, settings, open, info, uninstall, shortcut, unalias)

    /** The topics of `aiuto` besides the commands: the system page and the licences. */
    val EXTRA_HELP_TOPICS: List<String> = listOf("sistema", "licenze")

    /** A command whose argument is the name of an installed app. */
    fun takesApp(spec: CommandSpec): Boolean = spec.args.any { it is ArgNode.Dynamic && it.source == ValueSource.APPS }

    /** Subcommands whose argument is chosen among values read at run time, and where the values come from. */
    private val ARGUMENT_SOURCES = mapOf(
        (CommandNames.WIDGET to CommandNames.WIDGET_ADD) to ValueSource.WIDGET_PROVIDERS,
        (CommandNames.WIDGET to CommandNames.WIDGET_REMOVE) to ValueSource.WIDGET_SLOTS,
        (CommandNames.WIDGET to CommandNames.WIDGET_RESIZE) to ValueSource.WIDGET_SLOTS,
        (CommandNames.WIDGET to CommandNames.WIDGET_MOVE) to ValueSource.WIDGET_SLOTS,
    )

    /** Subcommands that take a size after the widget number, and where the sizes come from. */
    private val SIZE_SOURCES = mapOf(
        (CommandNames.WIDGET to CommandNames.WIDGET_ADD) to ValueSource.WIDGET_SIZES,
        (CommandNames.WIDGET to CommandNames.WIDGET_RESIZE) to ValueSource.WIDGET_SIZES,
    )

    /** [ValueSource.WIDGET_SIZES] when the subcommand [word] of [spec] takes a size after a number, else null. */
    fun sizeSource(spec: CommandSpec, word: String): ValueSource? = SIZE_SOURCES[spec.name to word]

    /** Where the argument of the subcommand [word] of [spec] comes from, null when it is typed freely. */
    fun argumentSource(spec: CommandSpec, word: String): ValueSource? = ARGUMENT_SOURCES[spec.name to word]

    /** The words typed as [word] under [head]: `clear` is also read after `history`, never after `cronologia`. */
    fun spellings(head: String, word: String): List<String> =
        if (head.lowercase() == CommandNames.SYNONYM_HISTORY && word == HISTORY_CLEAR) listOf(word, CommandNames.SYNONYM_CLEAR) else listOf(word)

    /** The accented spellings that mean the plain word of the table. */
    private val ACCENTS = mapOf(YES_ACCENTED to YES, VPN_DOWN_ACCENTED to VPN_DOWN)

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
