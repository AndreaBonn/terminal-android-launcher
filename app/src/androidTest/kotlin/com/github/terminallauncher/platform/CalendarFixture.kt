package com.github.terminallauncher.platform

import java.time.ZoneId

/**
 * A local calendar on the emulator, written with the shell's own WRITE_CALENDAR through `content insert`, so neither
 * the launcher nor this APK ever declares the write permission (docs/adr/011-agenda.md has the commands).
 */
class CalendarFixture {
    private val uri = "content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=$ACCOUNT&account_type=LOCAL"
    var calendarId = -1L
        private set

    fun create(visible: Boolean = true): CalendarFixture {
        remove()
        shell(
            "content insert --uri $uri --bind account_name:s:$ACCOUNT --bind account_type:s:LOCAL --bind name:s:$ACCOUNT " +
                "--bind calendar_displayName:s:$ACCOUNT --bind calendar_color:i:-16776961 --bind calendar_access_level:i:700 " +
                "--bind visible:i:${if (visible) 1 else 0} --bind sync_events:i:1 --bind ownerAccount:s:$ACCOUNT",
        )
        calendarId = idOf()
        check(calendarId >= 0) { "the test calendar was not created" }
        return this
    }

    /** One word titles: `content` splits its arguments on spaces. */
    fun addEvent(title: String, startMs: Long, endMs: Long, allDay: Boolean = false, selfStatus: Int? = null) {
        val zone = if (allDay) "UTC" else ZoneId.systemDefault().id
        shell(
            "content insert --uri content://com.android.calendar/events --bind calendar_id:l:$calendarId --bind title:s:$title " +
                "--bind dtstart:l:$startMs --bind dtend:l:$endMs --bind eventTimezone:s:$zone --bind allDay:i:${if (allDay) 1 else 0}" +
                (selfStatus?.let { " --bind selfAttendeeStatus:i:$it" } ?: ""),
        )
    }

    fun remove() {
        val id = idOf()
        if (id >= 0) shell("content delete --uri $uri --where _id=$id")
        calendarId = -1L
    }

    private fun idOf(): Long {
        val rows = shell("content query --uri content://com.android.calendar/calendars --projection _id:account_name")
        return rows.lineSequence().firstOrNull { it.contains("account_name=$ACCOUNT") }
            ?.let { Regex("_id=(\\d+)").find(it)?.groupValues?.get(1)?.toLong() } ?: -1L
    }

    private companion object {
        const val ACCOUNT = "terminal-test"
    }
}
