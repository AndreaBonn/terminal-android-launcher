package com.github.terminallauncher.platform

import android.content.pm.LauncherApps
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.ProfileKind
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class ShortcutSourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val catalog = AppCatalog(context).also { it.refresh() }
    private val source = LauncherShortcutSource(context.getSystemService(LauncherApps::class.java), catalog::resolve)

    private val originalHome = homeHolder()

    @After
    fun restoreHomeRole() {
        setHomeHolder(originalHome)
    }

    /**
     * After a cold boot of the AVD the shortcut service holds no record of Chrome's manifest shortcuts for user 0
     * (`dumpsys shortcut` lists no `com.android.chrome` package there) until the package changes; a disable/enable
     * round trip makes it publish them, as on a device whose shortcut state was built over time.
     */
    private fun publishChromeShortcuts() {
        if ("com.android.chrome" !in shell("pm list packages com.android.chrome")) return
        // Re-enabled in finally: a run that dies between the two must not leave Chrome disabled on the emulator
        try {
            shell("pm disable-user --user 0 com.android.chrome")
        } finally {
            shell("pm enable --user 0 com.android.chrome")
        }
        waitFor(TIMEOUT_MS) { shell("cmd shortcut get-shortcuts --user 0 --flags 15 com.android.chrome").contains("ShortcutInfo") }
    }

    @Test
    fun asHome_chromeOrSettingsPublishShortcuts() {
        publishChromeShortcuts()
        catalog.refresh()
        shell("cmd role add-role-holder android.app.role.HOME $PACKAGE 0")
        assertTrue(waitFor(TIMEOUT_MS) { source.isHome() })
        val apps = catalog.apps.value.filter {
            it.profile == ProfileKind.MAIN && it.packageName in setOf("com.android.chrome", "com.android.settings")
        }
        assumeTrue("neither Chrome nor Settings installed", apps.isNotEmpty())
        val found = apps.flatMap(source::shortcutsOf)
        assertTrue("no shortcuts in ${apps.map { it.label }}", found.isNotEmpty())
        assertTrue("all labels blank: $found", found.all { it.label.isNotBlank() })
        assertTrue("no enabled shortcut: $found", found.any { it.enabled })
        assertTrue("shortcut of a foreign package: $found", found.all { it.app in apps })
        assertTrue("blank shortcut id: $found", found.all { it.id.isNotBlank() })
    }

    @Test
    fun notHome_hasNoShortcutAccess() {
        shell("cmd role remove-role-holder android.app.role.HOME $PACKAGE 0")
        assertTrue(waitFor(TIMEOUT_MS) { !source.isHome() })
        assertFalse(source.isHome())
    }

    private companion object {
        const val PACKAGE = "com.github.terminallauncher"
        const val TIMEOUT_MS = 5_000L
    }
}
