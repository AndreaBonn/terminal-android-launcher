package com.github.terminallauncher.core

/** Where the candidates of a [ArgNode.Dynamic] argument come from; the platform fills them at completion time. */
enum class ValueSource {
    WIDGET_PROVIDERS,
    WIDGET_SLOTS,
    WIDGET_SIZES,
    APPS,
    CONTACTS,
    THEMES,
    SETTINGS_PAGES,
    COMMANDS,
    NOTIFICATIONS,
}

/** One step of a command's argument grammar; [next] is what may follow it, null when the line can end there. */
sealed interface ArgNode {
    /** A literal subcommand such as `aggiungi`. */
    data class Word(val word: String, val next: ArgNode? = null) : ArgNode

    /** One of a fixed set of literals, such as `su|giu|nord`. */
    data class Choice(val values: List<String>, val next: ArgNode? = null) : ArgNode

    /** A value read at run time from [source], such as an installed app. */
    data class Dynamic(val source: ValueSource, val next: ArgNode? = null) : ArgNode

    /** A positive whole number. */
    data object Number : ArgNode

    /** Free text; [placeholder] is how the usage line shows it. */
    data class FreeText(val placeholder: String) : ArgNode
}

/** One row of the command table: the single source for parser, completion, menus and help. */
data class CommandSpec(
    val name: String,
    val synonyms: List<String>,
    val args: List<ArgNode>,
    val help: String,
)
