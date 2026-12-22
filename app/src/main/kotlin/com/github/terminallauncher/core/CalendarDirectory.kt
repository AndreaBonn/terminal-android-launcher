package com.github.terminallauncher.core

enum class CalendarState { GRANTED, DENIED }

/** The calendar events the launcher may read; [state] is read live, so a permission given or taken away shows at once. */
interface CalendarDirectory {
    fun state(): CalendarState

    /** Empty unless [state] is GRANTED. */
    fun events(): List<CalendarEvent>

    /** False while the first load is still running: an empty [events] then means "not yet", not "nothing planned". */
    fun isLoaded(): Boolean = true

    /** True when the last load failed and none has succeeded yet: "not yet" would be a lie, it may never come. */
    fun isUnreadable(): Boolean = false

    /** Loads the events now, on the calling thread (never the main one); a no-op where there is nothing to load. */
    fun loadNow() {}

    object None : CalendarDirectory {
        override fun state() = CalendarState.GRANTED
        override fun events(): List<CalendarEvent> = emptyList()
    }
}
