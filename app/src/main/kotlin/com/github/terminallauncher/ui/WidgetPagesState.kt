package com.github.terminallauncher.ui

import com.github.terminallauncher.core.WidgetSlot

/**
 * Which page of the pager the user is on, apart from the terminal: [page] is null on the terminal and the
 * 1-based number of the widget page otherwise. Pure, so the transitions are testable on the JVM.
 */
data class WidgetPagesState(val page: Int? = null) {
    /** What the screen and the existing callers read: any widget page counts as the widget panel. */
    val widgetsVisible: Boolean get() = page != null

    /** The pager settled on [index] (0 is the terminal); a page that no longer exists falls back to the last one. */
    fun settledAt(index: Int, pageCount: Int): WidgetPagesState =
        if (index <= 0) home() else WidgetPagesState(index.coerceAtMost(pageCount))

    /** `widget`: the first widget page. */
    fun first(): WidgetPagesState = WidgetPagesState(FIRST_WIDGET_PAGE)

    /** Back and Home: the terminal. */
    fun home(): WidgetPagesState = if (page == null) this else WidgetPagesState(null)

    /**
     * After the slots changed: a widget that was not there shows its page (assets/plan.md R27); otherwise a page
     * that vanished while open leaves the user on the previous one, never on the terminal or past the last page.
     */
    fun after(previous: List<WidgetSlot>, slots: List<WidgetSlot>): WidgetPagesState {
        val known = previous.map { it.appWidgetId }.toSet()
        val added = slots.firstOrNull { it.appWidgetId !in known }
        return when {
            added != null -> WidgetPagesState(pageOf(slots, added))
            page != null -> WidgetPagesState(page.coerceAtMost(pageCount(slots)))
            else -> this
        }
    }

    companion object {
        const val FIRST_WIDGET_PAGE = 1

        /** Widget pages: one per distinct page of the slots, and always at least one, empty or not. */
        fun pageCount(slots: List<WidgetSlot>): Int = maxOf(1, slots.map { it.page }.distinct().size)

        private fun pageOf(slots: List<WidgetSlot>, slot: WidgetSlot): Int =
            FIRST_WIDGET_PAGE + slots.map { it.page }.distinct().sorted().indexOf(slot.page)
    }
}
