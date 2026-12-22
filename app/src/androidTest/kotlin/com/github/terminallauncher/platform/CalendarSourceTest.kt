package com.github.terminallauncher.platform

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.CalendarState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Reads the real calendar provider of the emulator, through a calendar this test creates and removes. */
class CalendarSourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val calendar = CalendarFixture()
    private val hour = Duration.ofHours(1).toMillis()
    private val soon = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES)

    @Before
    fun grantAndCreate() {
        shell("pm grant ${context.packageName} ${Manifest.permission.READ_CALENDAR}")
        calendar.create()
    }

    @After
    fun removeCalendar() = calendar.remove()

    private fun loaded(base: Context = context): CalendarSource {
        val source = CalendarSource(base)
        val latch = CountDownLatch(1)
        source.refresh { latch.countDown() }
        assertTrue("the cache must load", latch.await(TIMEOUT_MS, TimeUnit.MILLISECONDS))
        return source
    }

    @Test
    fun events_beforeTheFirstRefresh_isEmptyAndNotLoaded() {
        val source = CalendarSource(context)
        assertTrue(source.events().isEmpty())
        assertFalse(source.isLoaded())
    }

    @Test
    fun events_insertedWithTheShell_comesBackWithTitleAndLocalTimes() {
        calendar.addEvent("Dentista", soon.toEpochMilli(), soon.toEpochMilli() + hour)
        val source = loaded()
        assertEquals(CalendarState.GRANTED, source.state())
        val event = source.events().single { it.title == "Dentista" }
        assertEquals(LocalDateTime.ofInstant(soon, ZoneId.systemDefault()), event.start)
        assertEquals(event.start.plusHours(1), event.end)
        assertFalse(event.allDay)
    }

    @Test
    fun events_allDay_keepsItsCalendarDateWhateverTheZone() {
        val day = LocalDateTime.now(ZoneOffset.UTC).toLocalDate().plusDays(1)
        val begin = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        calendar.addEvent("Ferie", begin, begin + 24 * hour, allDay = true)
        val event = loaded().events().single { it.title == "Ferie" }
        assertTrue(event.allDay)
        assertEquals(day.atStartOfDay(), event.start)
        assertEquals(day.plusDays(1).atStartOfDay(), event.end)
    }

    @Test
    fun events_beyondTheWindow_areNotLoaded_andOneInsideIs() {
        val far = soon.plus(5, ChronoUnit.DAYS).toEpochMilli()
        calendar.addEvent("Lontano", far, far + hour)
        calendar.addEvent("Vicino", soon.toEpochMilli(), soon.toEpochMilli() + hour)
        assertEquals(listOf("Vicino"), loaded().events().map { it.title }.filter { it == "Vicino" || it == "Lontano" })
    }

    @Test
    fun events_ofACalendarTheUserHides_areNotLoaded() {
        calendar.create(visible = false)
        calendar.addEvent("Nascosto", soon.toEpochMilli(), soon.toEpochMilli() + hour)
        assertTrue(loaded().events().none { it.title == "Nascosto" })
    }

    @Test
    fun events_addedAfterTheLoad_arriveThroughTheObserver() {
        val source = loaded()
        assertTrue(source.events().none { it.title == "Nuovo" })
        calendar.addEvent("Nuovo", soon.toEpochMilli(), soon.toEpochMilli() + hour)
        assertTrue("the observer must reload the cache", waitFor(TIMEOUT_MS) { source.events().any { it.title == "Nuovo" } })
    }

    @Test
    fun events_theUserDeclined_areNotLoaded_whileAcceptedAndUnansweredOnesAre() {
        val at = soon.toEpochMilli()
        calendar.addEvent("Rifiutato", at, at + hour, selfStatus = DECLINED)
        calendar.addEvent("Accettato", at, at + hour, selfStatus = ACCEPTED)
        calendar.addEvent("Senzarisposta", at, at + hour)
        val titles = loaded().events().map { it.title }
        assertTrue("Rifiutato" !in titles)
        assertTrue("Accettato" in titles && "Senzarisposta" in titles)
    }

    @Test
    fun events_afterATimeZoneChange_showTheirTimesInTheNewZone() {
        calendar.addEvent("Dentista", soon.toEpochMilli(), soon.toEpochMilli() + hour)
        val source = loaded()
        val original = ZoneId.systemDefault().id
        try {
            shell("service call alarm 3 s16 $OTHER_ZONE")
            val expected = LocalDateTime.ofInstant(soon, ZoneId.of(OTHER_ZONE))
            assertTrue("the cache must follow the zone", waitFor(TIMEOUT_MS) {
                source.events().singleOrNull { it.title == "Dentista" }?.start == expected
            })
        } finally {
            shell("service call alarm 3 s16 $original")
        }
    }

    /** `pm revoke` kills the process the test runs in (see ContactSourceTest), so a context answering DENIED stands in. */
    @Test
    fun events_revoked_isDeniedAndEmpty_whileTheSameDataIsReadableWithThePermission() {
        calendar.addEvent("Dentista", soon.toEpochMilli(), soon.toEpochMilli() + hour)
        val revoked = object : ContextWrapper(context) {
            override fun checkPermission(permission: String, pid: Int, uid: Int) = PackageManager.PERMISSION_DENIED
        }
        val source = loaded(revoked)
        assertEquals(CalendarState.DENIED, source.state())
        assertTrue(source.events().isEmpty())
        assertTrue(loaded().events().any { it.title == "Dentista" })
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val DECLINED = 2
        const val ACCEPTED = 1
        const val OTHER_ZONE = "Pacific/Auckland"
    }
}
