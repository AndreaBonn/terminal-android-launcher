package com.github.terminallauncher.platform

import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.ProfileKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        val found = packages()
        assertTrue(found.toString(), "com.android.settings" in found)
        assertTrue(found.toString(), found.any { it.contains("dialer") })
        assertTrue(found.toString(), found.any { it.contains("camera") })
    }

    @Test
    fun apps_nonSyntheticCount_equalsLauncherActivitiesOfPackageManager() {
        val header = shell(
            "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER",
        ).lineSequence().first()
        val expected = Regex("^(\\d+) activities found").find(header)!!.groupValues[1].toInt()
        assertEquals(expected, catalog.apps.value.count { !it.isSynthetic && it.profile == ProfileKind.MAIN })
    }

    @Test
    fun apps_packageAddedBack_appearsWithinTwoSeconds() {
        shell("pm uninstall -k --user 0 $VICTIM")
        assertTrue("still listed after uninstall", waitFor(TIMEOUT_MS) { VICTIM !in packages() })
        shell("pm install-existing --user 0 $VICTIM")
        assertTrue("not listed 2 s after install", waitFor(TIMEOUT_MS) { VICTIM in packages() })
    }

    private companion object {
        const val VICTIM = "com.google.android.apps.youtube.music"
        const val TIMEOUT_MS = 2_000L
    }
}
