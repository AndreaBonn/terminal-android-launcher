package com.github.terminallauncher.core

/** One row of the help table: what a command does, how it is written, and examples the parser accepts. */
data class CommandHelp(
    val name: String,
    val usage: List<String>,
    val examples: List<String>,
    val notes: List<String> = emptyList(),
)
