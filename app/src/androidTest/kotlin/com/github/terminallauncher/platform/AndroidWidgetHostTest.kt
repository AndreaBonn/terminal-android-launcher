package com.github.terminallauncher.platform

import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.WidgetSlot
import org.junit.After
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
}
