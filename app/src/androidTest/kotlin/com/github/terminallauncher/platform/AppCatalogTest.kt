package com.github.terminallauncher.platform

import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.ProfileKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class AppCatalogTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var catalog: AppCatalog

    @Before
    fun setUp() {
        catalog = AppCatalog(context)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { catalog.start() }
    }

    @After
    fun tearDown() {
        shell("pm install-existing --user 0 $VICTIM")
        InstrumentationRegistry.getInstrumentation().runOnMainSync { catalog.stop() }
    }

    private fun packages() = catalog.apps.value.filter { it.profile == ProfileKind.MAIN }.map { it.packageName }.toSet()

    @Test
    fun apps_containSystemSettingsDialerAndCamera() {
        assertTrue(packages().toString(), waitFor(TIMEOUT_MS) { "com.android.settings" in packages() })
        val installed = shell("pm list packages --user 0")
        assumeTrue("no dialer on this device", installed.contains("dialer"))
        assumeTrue("no camera on this device", installed.contains("camera"))
        val found = packages()
        assertTrue(found.toString(), found.any { it.contains("dialer") })
        assertTrue(found.toString(), found.any { it.contains("camera") })
    }

    @Test
    fun apps_nonSyntheticCount_equalsLauncherActivitiesOfOtherPackages() {
        val output = shell(
            "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER",
        )
        val all = Regex("^(\\d+) activities found").find(output.lineSequence().first())!!.groupValues[1].toInt()
        // The launcher's own LAUNCHER activity is in PackageManager's count but deliberately not in the catalog
        val own = output.lines().count { it.trim().startsWith("${context.packageName}/") }
        assertEquals(1, own)
        assertEquals(all - own, catalog.apps.value.count { !it.isSynthetic && it.profile == ProfileKind.MAIN })
    }

    @Test
    fun apps_doNotListTheLauncherItself() {
        assertTrue(waitFor(TIMEOUT_MS) { "com.android.settings" in packages() })
        assertTrue(packages().toString(), context.packageName !in packages())
    }

    @Test
    fun apps_packageAddedBack_appearsWithinTimeout() {
        assumeTrue("$VICTIM not installed", shell("pm list packages --user 0 $VICTIM").contains(VICTIM))
        assertTrue("$VICTIM not listed at start", waitFor(TIMEOUT_MS) { VICTIM in packages() })
        shell("pm uninstall -k --user 0 $VICTIM")
        assertTrue("still listed after uninstall", waitFor(TIMEOUT_MS) { VICTIM !in packages() })
        shell("pm install-existing --user 0 $VICTIM")
        assertTrue("not listed 5 s after install", waitFor(TIMEOUT_MS) { VICTIM in packages() })
    }

    private companion object {
        const val VICTIM = "com.google.android.apps.youtube.music"
        const val TIMEOUT_MS = 5_000L
    }
}
