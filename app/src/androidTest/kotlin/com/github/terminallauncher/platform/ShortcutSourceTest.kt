package com.github.terminallauncher.platform

import android.content.pm.LauncherApps
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.ProfileKind
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutSourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val catalog = AppCatalog(context).also { it.refresh() }
    private val source = LauncherShortcutSource(context.getSystemService(LauncherApps::class.java), catalog::resolve)

    @After
    fun restoreHomeRole() {
        shell("cmd role add-role-holder android.app.role.HOME $PACKAGE 0")
    }

    @Test
    fun asHome_chromeOrSettingsPublishShortcuts() {
        shell("cmd role add-role-holder android.app.role.HOME $PACKAGE 0")
        assertTrue(waitFor(TIMEOUT_MS) { source.isHome() })
        val apps = catalog.apps.value.filter {
            it.profile == ProfileKind.MAIN && it.packageName in setOf("com.android.chrome", "com.android.settings")
        }
        val found = apps.flatMap(source::shortcutsOf)
        assertTrue("no shortcuts in ${apps.map { it.label }}", found.isNotEmpty())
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
