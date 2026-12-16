package com.github.terminallauncher.core

/** A shortcut an app publishes (dynamic, manifest or pinned), described without Android types. */
data class ShortcutEntry(
    val app: AppEntry,
    val id: String,
    val label: String,
    val enabled: Boolean,
    val disabledReason: String?,
)

sealed interface ShortcutSelection {
    data class One(val shortcut: ShortcutEntry) : ShortcutSelection
    data class Many(val shortcuts: List<ShortcutEntry>) : ShortcutSelection
    data class Disabled(val shortcut: ShortcutEntry) : ShortcutSelection
    data object None : ShortcutSelection
}

/** Numbering and choice of shortcuts inside one app. */
object Shortcuts {
    /** Stable order, so `sc chrome 2` means the same shortcut every time: by label, then id. */
    fun numbered(shortcuts: List<ShortcutEntry>): List<ShortcutEntry> =
        shortcuts.sortedWith(compareBy({ it.label.lowercase() }, { it.id }))

    /** [selector] is a 1-based number or a name matched like app names (exact, prefix, fuzzy). */
    fun select(shortcuts: List<ShortcutEntry>, selector: String): ShortcutSelection {
        val ordered = numbered(shortcuts)
        selector.toIntOrNull()?.let { number -> return ordered.getOrNull(number - 1)?.let(::chosen) ?: ShortcutSelection.None }
        val asApps = ordered.map { AppEntry(it.label, it.id, it.id, it.app.userSerial) }
        val matches = AppMatcher.match(selector, asApps)
        val exact = matches.filter { it.rank == MatchRank.EXACT }
        // A shortcut can act ("Esci", "Cancella"): a lone fuzzy match is listed, never started
        val single = exact.singleOrNull() ?: matches.singleOrNull()?.takeIf { it.rank <= MatchRank.WORD_PREFIX }
        return when {
            single != null -> chosen(ordered[asApps.indexOf(single.entry)])
            matches.isEmpty() -> ShortcutSelection.None
            else -> ShortcutSelection.Many(matches.map { ordered[asApps.indexOf(it.entry)] })
        }
    }

    private fun chosen(shortcut: ShortcutEntry) =
        if (shortcut.enabled) ShortcutSelection.One(shortcut) else ShortcutSelection.Disabled(shortcut)
}

/** Shortcuts of installed apps (platform/LauncherShortcutSource); readable only by the default Home app. */
interface ShortcutSource {
    /** False when this launcher is not the Home app: Android then hides every shortcut. */
    fun isHome(): Boolean

    fun shortcutsOf(app: AppEntry): List<ShortcutEntry>

    /** Opens [shortcut] and returns the line to print. */
    fun start(shortcut: ShortcutEntry): TerminalLine
}
