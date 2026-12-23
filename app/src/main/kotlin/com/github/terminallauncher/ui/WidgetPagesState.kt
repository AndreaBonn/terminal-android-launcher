package com.github.terminallauncher.ui

/**
 * Which page of the pager the user is on, apart from the terminal: [page] is null on the terminal and the
 * number of the widget page otherwise (1 today, the only one). Pure, so the transitions are testable on the JVM.
 */
data class WidgetPagesState(val page: Int? = null) {
    /** What the screen and the existing callers read: any widget page counts as the widget panel. */
    val widgetsVisible: Boolean get() = page != null

    /** The pager settled on the widget page or on the terminal (a swipe or a request from the ViewModel). */
    fun settled(widgets: Boolean): WidgetPagesState = if (widgets) shown() else home()

    /** `widget`, or an added widget: the panel is shown (the first widget page). */
    fun shown(): WidgetPagesState = if (page == null) WidgetPagesState(FIRST_WIDGET_PAGE) else this

    /** Back and Home: the terminal. */
    fun home(): WidgetPagesState = if (page == null) this else WidgetPagesState(null)

    /** A reply that added a widget shows the panel, so it is not left behind a hidden one (assets/plan.md). */
    fun afterReply(widgetAdded: Boolean): WidgetPagesState = if (widgetAdded) shown() else this

    companion object {
        const val FIRST_WIDGET_PAGE = 1
    }
}
