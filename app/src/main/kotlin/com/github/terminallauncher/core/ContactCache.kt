package com.github.terminallauncher.core

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.logging.Level
import java.util.logging.Logger

/**
 * The contacts held in memory. [contacts] only reads the cache, so a command typed on the main thread never waits
 * for the provider: the query ([read]) runs on [background] when [refresh] asks for it.
 */
class ContactCache(
    private val granted: () -> Boolean,
    private val read: () -> List<RawContactRow>,
    private val background: Executor,
    private val onMain: (Runnable) -> Unit,
    private val onLoaded: () -> Unit = {},
) : ContactDirectory {
    @Volatile private var cache: List<Contact> = emptyList()
    @Volatile private var loaded = false
    private val queued = AtomicBoolean(false)

    override fun state() = if (granted()) ContactsState.GRANTED else ContactsState.DENIED

    override fun contacts(): List<Contact> = if (granted()) cache else emptyList()

    override fun isLoaded() = loaded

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

    /** Loads on the calling thread, which must not be the main one; a failure is logged, not thrown. */
    override fun loadNow() {
        try {
            load()
        } catch (error: Exception) {
            // A refused or broken provider must not end the worker thread: keep what we had, say only the type
            LOG.log(Level.WARNING, "contacts reload failed: ${error.javaClass.simpleName}")
        }
    }

    private fun load() {
        if (!granted()) {
            cache = emptyList()
            return
        }
        cache = Contacts.from(read())
        loaded = true
        onMain(Runnable(onLoaded))
    }

    private companion object {
        val LOG: Logger = Logger.getLogger("ContactCache")
    }
}
