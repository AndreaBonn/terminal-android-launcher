package com.github.terminallauncher.platform

import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.ProfileKind
import org.junit.Assert.assertTrue
import org.junit.Test

/** One catalog for the whole app: two Activities may start and stop it in any interleaving. */
class SharedCatalogTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun interleavedStartStop_neverThrows_andKeepsListeningWhileOneUserIsLeft() {
        val catalog = AppCatalog(context)
        // Never stopped: sees the same system event as [catalog], so it tells how late the system delivers it
        val control = AppCatalog(context)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            control.start()
            catalog.start()
            catalog.start()
            catalog.stop()
        }
        // A test run just before may have reinstalled VICTIM: start from catalogs that already list it
        val listed = waitFor(TIMEOUT_MS) { control.lists(VICTIM) && catalog.lists(VICTIM) }
        assertTrue("$VICTIM not listed before the uninstall", listed)
        shell("pm uninstall -k --user 0 $VICTIM")
        // Delivery latency grows with the load of the device, so no fixed budget can say "the event never came":
        // wait for the control, then give the catalog under test a grace that is independent of that latency
        val delivered = waitFor(SYSTEM_EVENT_TIMEOUT_MS) { !control.lists(VICTIM) }
        val followed = delivered && waitFor(GRACE_MS) { !catalog.lists(VICTIM) }
        shell("pm install-existing --user 0 $VICTIM")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            catalog.stop()
            control.stop()
        }
        assertTrue("system never delivered the uninstall to the control catalog", delivered)
        assertTrue("catalog stopped listening while still in use", followed)
    }

    private fun AppCatalog.lists(packageName: String): Boolean =
        apps.value.any { it.packageName == packageName && it.profile == ProfileKind.MAIN }

    private companion object {
        const val VICTIM = "com.google.android.apps.youtube.music"
        const val TIMEOUT_MS = 5_000L
        const val SYSTEM_EVENT_TIMEOUT_MS = 60_000L
        const val GRACE_MS = 3_000L
    }
}
