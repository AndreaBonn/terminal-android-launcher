package com.github.terminallauncher.core

/** The `app <x>` / `ls <x>` filter: apps whose normalized label or package name contains the normalized text. */
object AppFilter {
    /** Matches in alphabetical order, as the full list is shown; profile marks stay in the labels. */
    fun filter(apps: List<AppEntry>, text: String?): List<AppEntry> {
        val needle = text?.let(AppNames::normalize)
        val matching = if (needle == null) apps else apps.filter { contains(it, needle) }
        return matching.sortedBy { it.label.lowercase() }
    }

    // A filter of only separators normalizes to "" and would match every app: it matches none
    private fun contains(app: AppEntry, needle: String): Boolean =
        needle.isNotEmpty() && (needle in AppNames.normalize(app.label) || needle in AppNames.normalize(app.packageName))
}
