package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class CalendarCacheTest {
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "calendar-worker") }
    private var granted = true
    private var failing = false
    private var events = listOf(event("Dentista"))
    private val readThreads = mutableListOf<String>()
    private var loaded = 0
    private val cache = CalendarCache(
        granted = { granted },
        read = {
            readThreads.add(Thread.currentThread().name)
            if (failing) error("provider refused")
            events
        },
        background = worker,
        onMain = { it.run() },
        onLoaded = { loaded++ },
    )

    private fun event(title: String) = LocalDateTime.of(2026, 12, 22, 15, 0).let { CalendarEvent(title, it, it.plusHours(1), false) }

    private fun refreshAndWait() {
        val latch = CountDownLatch(1)
        cache.refresh { latch.countDown() }
        assertTrue(latch.await(5, TimeUnit.SECONDS))
    }

    @Test fun events_neverReadOnTheCallingThread_andEmptyUntilLoaded() {
        assertTrue(cache.events().isEmpty())
        assertFalse(cache.isLoaded())
        assertTrue(readThreads.isEmpty())
        refreshAndWait()
        assertEquals(listOf("calendar-worker"), readThreads)
        assertNotEquals(Thread.currentThread().name, readThreads.single())
        assertEquals(listOf("Dentista"), cache.events().map { it.title })
        assertTrue(cache.isLoaded())
        assertEquals(1, loaded)
        cache.events(); cache.events()
        assertEquals(1, readThreads.size)
    }

    @Test fun refresh_afterAChange_replacesTheCache() {
        refreshAndWait()
        events = listOf(event("Palestra"))
        refreshAndWait()
        assertEquals(listOf("Palestra"), cache.events().map { it.title })
    }

    @Test fun refresh_withoutThePermission_readsNothing_andIsDenied() {
        granted = false
        refreshAndWait()
        assertEquals(CalendarState.DENIED, cache.state())
        assertTrue(cache.events().isEmpty())
        assertTrue(readThreads.isEmpty())
    }

    @Test fun events_whenPermissionIsTakenAway_isEmptyAtOnce() {
        refreshAndWait()
        granted = false
        assertTrue(cache.events().isEmpty())
        assertEquals(CalendarState.DENIED, cache.state())
    }

    @Test fun refresh_whenTheProviderFails_keepsWhatItHad_andStillCallsDone() {
        refreshAndWait()
        failing = true
        refreshAndWait()
        assertEquals(listOf("Dentista"), cache.events().map { it.title })
        failing = false
        events = listOf(event("Palestra"))
        refreshAndWait()
        assertEquals(listOf("Palestra"), cache.events().map { it.title })
    }

    @Test fun refresh_firstLoadFails_isUnreadableNotJustLoading_andTheNextRefreshRecovers() {
        failing = true
        refreshAndWait()
        assertFalse(cache.isLoaded())
        assertTrue(cache.isUnreadable())
        failing = false
        refreshAndWait()
        assertTrue(cache.isLoaded())
        assertFalse(cache.isUnreadable())
        assertEquals(listOf("Dentista"), cache.events().map { it.title })
    }

    @Test fun refresh_failureAfterASuccessfulLoad_isNotUnreadable() {
        refreshAndWait()
        failing = true
        refreshAndWait()
        assertFalse(cache.isUnreadable())
    }
}
