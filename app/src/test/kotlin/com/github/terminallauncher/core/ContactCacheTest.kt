package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ContactCacheTest {
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "contacts-worker") }
    private var granted = true
    private var rows = listOf(RawContactRow(1, "Kasia", 10, Contacts.PHONE_MIMETYPE, "111"))
    private val readThreads = mutableListOf<String>()
    private val mainRuns = mutableListOf<Runnable>()
    private val cache = ContactCache(
        granted = { granted },
        read = { readThreads.add(Thread.currentThread().name); rows },
        background = worker,
        onMain = { it.run() },
    )

    private fun refreshAndWait() {
        val latch = CountDownLatch(1)
        cache.refresh { latch.countDown() }
        assertTrue(latch.await(5, TimeUnit.SECONDS))
    }

    @Test fun contacts_neverReadOnTheCallingThread_andIsEmptyUntilLoaded() {
        assertTrue(cache.contacts().isEmpty())
        assertTrue(readThreads.isEmpty())
        refreshAndWait()
        assertEquals(listOf("contacts-worker"), readThreads)
        assertNotEquals(Thread.currentThread().name, readThreads.single())
        assertEquals(listOf("Kasia"), cache.contacts().map { it.name })
        cache.contacts(); cache.contacts()
        assertEquals(1, readThreads.size)
    }

    @Test fun refresh_afterAChange_replacesTheCache() {
        refreshAndWait()
        rows = rows + RawContactRow(2, "Karim", 11, Contacts.PHONE_MIMETYPE, "222")
        refreshAndWait()
        assertEquals(listOf("Karim", "Kasia"), cache.contacts().map { it.name })
    }

    @Test fun refresh_withoutThePermission_readsNothingAndEmptiesTheCache() {
        refreshAndWait()
        granted = false
        refreshAndWait()
        assertEquals(ContactsState.DENIED, cache.state())
        assertTrue(cache.contacts().isEmpty())
        assertEquals(1, readThreads.size)
    }

    @Test fun contacts_whenPermissionIsTakenAway_isEmptyAtOnce() {
        refreshAndWait()
        granted = false
        assertTrue(cache.contacts().isEmpty())
    }

    @Test fun refresh_callbackRunsOnTheMainHandoff_afterTheCacheIsFilled() {
        var seen = emptyList<Contact>()
        val latch = CountDownLatch(1)
        val handoff = ContactCache({ true }, { rows }, worker, onMain = { synchronized(mainRuns) { mainRuns.add(it) } })
        handoff.refresh { seen = handoff.contacts(); latch.countDown() }
        // the callback is handed to onMain, not run on the worker
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (synchronized(mainRuns) { mainRuns.size < 2 } && System.nanoTime() < deadline) Thread.sleep(5)
        // the "loaded" notification and the caller's callback, both handed over, none run on the worker
        val handedOff = synchronized(mainRuns) { mainRuns.toList() }
        assertEquals(2, handedOff.size)
        assertEquals(1, latch.count)
        handedOff.forEach { it.run() }
        assertEquals(listOf("Kasia"), seen.map { it.name })
    }

    @Test fun refresh_whenReadThrows_keepsTheOldCache_callsDone_andTheWorkerSurvives() {
        refreshAndWait()
        val failing = ContactCache({ true }, { throw SecurityException("provider refused") }, worker, { it.run() })
        val first = CountDownLatch(1)
        failing.refresh { first.countDown() }
        assertTrue("done must run even when read fails", first.await(5, TimeUnit.SECONDS))
        assertTrue(failing.contacts().isEmpty())
        assertTrue(!failing.isLoaded())
        // the same single-thread worker still runs the next job
        rows = rows + RawContactRow(2, "Karim", 11, Contacts.PHONE_MIMETYPE, "222")
        refreshAndWait()
        assertEquals(2, cache.contacts().size)
    }

    @Test fun refresh_whenReadThrowsAfterALoad_keepsThePreviousContacts() {
        var fail = false
        val flaky = ContactCache({ true }, { if (fail) error("boom") else rows }, worker, { it.run() })
        val ok = CountDownLatch(1)
        flaky.refresh { ok.countDown() }
        assertTrue(ok.await(5, TimeUnit.SECONDS))
        fail = true
        val bad = CountDownLatch(1)
        flaky.refresh { bad.countDown() }
        assertTrue(bad.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("Kasia"), flaky.contacts().map { it.name })
        assertTrue(flaky.isLoaded())
    }

    @Test fun refresh_manyCallsWithoutDone_shareOnePendingReload() {
        val queue = mutableListOf<Runnable>()
        val reads = mutableListOf<Int>()
        val coalescing = ContactCache({ true }, { reads.add(1); rows }, { queue.add(it) }, { it.run() })
        repeat(3) { coalescing.refresh() }
        assertEquals(1, queue.size)
        queue.forEach { it.run() }
        assertEquals(1, reads.size)
        coalescing.refresh()
        assertEquals(2, queue.size)
    }

    @Test fun isLoaded_isFalseUntilTheFirstLoad_andOnLoadedFiresOncePerSuccessfulLoad() {
        var loadedEvents = 0
        val watched = ContactCache({ true }, { rows }, worker, { it.run() }, { loadedEvents++ })
        assertTrue(!watched.isLoaded())
        val done = CountDownLatch(1)
        watched.refresh { done.countDown() }
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertTrue(watched.isLoaded())
        assertEquals(1, loadedEvents)
    }
}
