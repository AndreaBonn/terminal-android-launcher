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
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            catalog.start()
            catalog.start()
            catalog.stop()
        }
        // A test run just before may have reinstalled VICTIM: start from a catalog that already lists it
        val listed = waitFor(TIMEOUT_MS) {
            catalog.apps.value.any { it.packageName == VICTIM && it.profile == ProfileKind.MAIN }
        }
        assertTrue("$VICTIM not listed before the uninstall", listed)
        shell("pm uninstall -k --user 0 $VICTIM")
        val followed = waitFor(TIMEOUT_MS) {
            catalog.apps.value.none { it.packageName == VICTIM && it.profile == ProfileKind.MAIN }
        }
        shell("pm install-existing --user 0 $VICTIM")
        InstrumentationRegistry.getInstrumentation().runOnMainSync { catalog.stop() }
        assertTrue("catalog stopped listening while still in use", followed)
    }

    private companion object {
        const val VICTIM = "com.google.android.apps.youtube.music"
        const val TIMEOUT_MS = 5_000L
    }
}
