package com.github.terminallauncher.core

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.logging.Level
import java.util.logging.Logger

/**
 * The calendar events held in memory. [events] only reads the cache, so a command typed on the main thread never
 * waits for the provider: the query ([read]) runs on [background] when [refresh] asks for it.
 */
class CalendarCache(
    private val granted: () -> Boolean,
    private val read: () -> List<CalendarEvent>,
    private val background: Executor,
    private val onMain: (Runnable) -> Unit,
    private val onLoaded: () -> Unit = {},
) : CalendarDirectory {
    @Volatile private var cache: List<CalendarEvent> = emptyList()
    @Volatile private var loaded = false
    @Volatile private var unreadable = false
    private val queued = AtomicBoolean(false)

    override fun state() = if (granted()) CalendarState.GRANTED else CalendarState.DENIED

    override fun events(): List<CalendarEvent> = if (granted()) cache else emptyList()

    override fun isLoaded() = loaded

    override fun isUnreadable() = unreadable

    /**
     * Reloads on [background]; [done] runs through [onMain] once the cache is up to date. Many calls without a
     * [done] (a burst of provider changes) share one pending reload.
     */
    fun refresh(done: Runnable? = null) {
        if (done == null && !queued.compareAndSet(false, true)) return
        background.execute {
            queued.set(false)
            try {
                loadNow()
            } finally {
                done?.let(onMain)
            }
        }
    }

    /** Loads on the calling thread, which must not be the main one; a failure is kept in [isUnreadable], not thrown. */
    override fun loadNow() {
        try {
            load()
        } catch (error: Exception) {
            // A refused or broken provider must not end the worker thread: keep what we had, say only the type
            unreadable = !loaded
            LOG.log(Level.WARNING, "calendar reload failed: ${error.javaClass.simpleName}")
        }
    }

    private fun load() {
        if (!granted()) {
            cache = emptyList()
            return
        }
        cache = read()
        loaded = true
        unreadable = false
        onMain(Runnable(onLoaded))
    }

    private companion object {
        val LOG: Logger = Logger.getLogger("CalendarCache")
    }
}
