package com.github.terminallauncher.platform

import android.os.Build
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.WidgetCells
import com.github.terminallauncher.core.WidgetSlot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidWidgetHostTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val system = SystemWidgetHost(context)
    private val host = AndroidWidgetHost(context, system)
    private val allocated = mutableListOf<Int>()

    @After
    fun freeIds() {
        allocated.forEach(host::delete)
    }

    private fun unboundId(): Int = host.allocate().also { allocated += it }

    @Test
    fun isGone_unboundIdAndUnknownProvider_isTrue() {
        val slot = WidgetSlot(unboundId(), "com.example.none/.W", 100)
        assertTrue(host.isGone(slot))
    }

    @Test
    fun isGone_unboundIdButProviderInstalled_isFalse() {
        val providers = system.providers()
        assertTrue("the AVD has no widget provider", providers.isNotEmpty())
        val installed = providers.first().provider.flattenToString()
        val slot = WidgetSlot(unboundId(), installed, 100)
        assertFalse(host.isGone(slot))
    }

    @Test
    fun bindIfAllowed_unparsableProvider_returnsFalse() {
        assertFalse(host.bindIfAllowed(unboundId(), "not-a-component"))
    }

    @Test
    fun providers_heightDpNeverBelowMinimum() {
        val providers = host.providers()
        assertTrue(providers.isNotEmpty() && providers.all { it.heightDp >= 48 })
    }

    @Test
    fun providers_haveAppLabelAndCellSize() {
        val providers = host.providers()
        assertTrue(providers.isNotEmpty())
        providers.forEach {
            assertTrue("empty appLabel for ${it.component}", it.appLabel.isNotBlank())
            assertTrue("cells '${it.cells}' for ${it.component}", Regex("""\d+x\d+""").matches(it.cells))
        }
    }

    @Test
    fun providers_defaultSpanMatchesCellsAndFitsTheGrid() {
        host.providers().forEach {
            assertEquals("cells vs defaultSpan for ${it.component}", WidgetCells.label(it.defaultSpan.w, it.defaultSpan.h), it.cells)
            assertTrue("defaultSpan ${it.defaultSpan} outside 4x5 for ${it.component}", it.defaultSpan.w in 1..4 && it.defaultSpan.h in 1..5)
        }
    }

    @Test
    fun digitalClock_defaultSpanEqualsItsCells() {
        val clock = host.providers().single { it.component == CLOCK }
        assertEquals(clock.cells, WidgetCells.label(clock.defaultSpan.w, clock.defaultSpan.h))
        assertEquals(clock.limits?.default, clock.defaultSpan)
    }

    /** T2305 measurement: one logcat line per installed provider, read into docs/adr/014-griglia-widget.md. */
    @Test
    fun measure_resizeLimitsOfInstalledProviders() {
        system.providers().forEach { info ->
            val max = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "${info.maxResizeWidth}x${info.maxResizeHeight}" else "n/a"
            val target = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "${info.targetCellWidth}x${info.targetCellHeight}" else "n/a"
            Log.i(MEASURE_TAG, "${info.provider.flattenToShortString()} min=${info.minWidth}x${info.minHeight} " +
                "minResize=${info.minResizeWidth}x${info.minResizeHeight} maxResize=$max target=$target " +
                "resizeMode=${info.resizeMode} density=${context.resources.displayMetrics.density}")
        }
    }

    private companion object {
        const val CLOCK = "com.google.android.deskclock/com.android.alarmclock.DigitalAppWidgetProvider"
        const val MEASURE_TAG = "WIDGET_MEASURE"
    }
}
