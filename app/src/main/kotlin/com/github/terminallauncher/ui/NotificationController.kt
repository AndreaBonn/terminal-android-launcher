package com.github.terminallauncher.ui

import com.github.terminallauncher.core.NotificationFact
import com.github.terminallauncher.core.NotificationOpening
import com.github.terminallauncher.core.NotificationRow
import com.github.terminallauncher.core.OpenOutcome
import kotlinx.coroutines.flow.StateFlow

/**
 * The band's own state, apart from the terminal's: the notifications the listener publishes and the way a tap
 * reaches them. The text of the rows follows the width the screen gives, so the rows are built where it is known.
 */
class NotificationController(val facts: StateFlow<List<NotificationFact>>, private val opening: NotificationOpening) {
    /** Opens the newest notification of [row]; null for a row that stands for none (`+N altre`). */
    fun tap(row: NotificationRow): OpenOutcome? = row.keys.firstOrNull()?.let(opening::open)
}
