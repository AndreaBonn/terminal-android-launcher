package com.github.terminallauncher.platform

import android.Manifest
import android.content.ContentUris
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.github.terminallauncher.core.CalendarCache
import com.github.terminallauncher.core.CalendarDirectory
import com.github.terminallauncher.core.CalendarEvent
import com.github.terminallauncher.core.CalendarState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Reads the calendar (read-only: READ_CALENDAR, no write). One query on `Instances` with explicit columns and bound
 * arguments, only the calendars the user shows, run off the main thread by [refresh]; [events] only reads the cache.
 * The window is wider than the 48 hours shown, by a day each side: all-day events are stored as UTC midnights, so
 * which local day they fall on is decided by [toEvent], and the core then keeps only what is still to come.
 */
class CalendarSource(
    private val context: Context,
    background: Executor = Executors.newSingleThreadExecutor { Thread(it, "calendar").apply { isDaemon = true } },
    private val clock: () -> Instant = Instant::now,
) : CalendarDirectory {
    private val main = Handler(Looper.getMainLooper())
    private val loadCount = MutableStateFlow(0)
    private val cache = CalendarCache(::permitted, ::read, background, onMain = { main.post(it) }, onLoaded = { loadCount.value += 1 })
    private val reload = Runnable { cache.refresh() }
    private val observer = object : ContentObserver(main) {
        // A sync writes many rows and notifies for each: one reload after the burst, not one per notification
        override fun onChange(selfChange: Boolean) {
            main.removeCallbacks(reload)
            main.postDelayed(reload, RELOAD_DELAY_MS)
        }
    }

    // Times are converted to local when read, so a new zone means reading again
    private val zoneReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = cache.refresh()
    }

    /** Counts the loads that finished: the screen recomputes the next-event line when it changes. */
    val loads: StateFlow<Int> = loadCount.asStateFlow()
    private var observing = false

    override fun state(): CalendarState = cache.state()

    override fun events(): List<CalendarEvent> = cache.events()

    override fun isLoaded(): Boolean = cache.isLoaded()

    override fun isUnreadable(): Boolean = cache.isUnreadable()

    override fun loadNow() {
        if (permitted()) observe()
        cache.loadNow()
    }

    /** Loads or reloads the cache in the background; [done] runs on the main thread when it is up to date. */
    fun refresh(done: Runnable? = null) {
        if (permitted()) observe()
        cache.refresh(done)
    }

    private fun permitted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    @Synchronized
    private fun observe() {
        if (observing) return
        context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        ContextCompat.registerReceiver(context, zoneReceiver, IntentFilter(Intent.ACTION_TIMEZONE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        observing = true
    }

    private fun read(): List<CalendarEvent> {
        val now = clock()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .also { ContentUris.appendId(it, now.minus(MARGIN).toEpochMilli()) }
            .also { ContentUris.appendId(it, now.plus(WINDOW).plus(MARGIN).toEpochMilli()) }
            .build()
        val events = mutableListOf<CalendarEvent>()
        context.contentResolver.query(uri, COLUMNS, SELECTION, SELECTION_ARGS, SORT)?.use { cursor ->
            while (cursor.moveToNext()) {
                events += toEvent(cursor.getLong(0), cursor.getLong(1), cursor.getString(2).orEmpty(), cursor.getInt(3) != 0)
            }
        }
        return events
    }

    internal companion object {
        private const val RELOAD_DELAY_MS = 500L
        private val WINDOW = Duration.ofHours(48)
        private val MARGIN = Duration.ofDays(1)
        // An event the user declined is not an appointment; one with no answer (no attendees) has no status at all
        private const val SELECTION = "${CalendarContract.Instances.VISIBLE} = ? AND " +
            "(${CalendarContract.Instances.SELF_ATTENDEE_STATUS} IS NULL OR ${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ?)"
        private val SELECTION_ARGS = arrayOf("1", CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED.toString())
        private const val SORT = "${CalendarContract.Instances.BEGIN} ASC"
        private val COLUMNS = arrayOf(
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.ALL_DAY,
        )

        /** An all-day event is a pair of UTC midnights: it is the same calendar day everywhere, so it keeps its date. */
        fun toEvent(begin: Long, end: Long, title: String, allDay: Boolean, zone: ZoneId = ZoneId.systemDefault()): CalendarEvent {
            val zoneOf = if (allDay) ZoneOffset.UTC else zone
            val start = LocalDateTime.ofInstant(Instant.ofEpochMilli(begin), zoneOf)
            val finish = LocalDateTime.ofInstant(Instant.ofEpochMilli(end), zoneOf)
            return CalendarEvent(title, start, finish, allDay)
        }
    }
}
