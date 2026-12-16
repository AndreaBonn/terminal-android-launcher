package com.github.terminallauncher.platform

import android.content.pm.LauncherApps
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.ShortcutEntry
import com.github.terminallauncher.core.TerminalLine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LauncherShortcutSourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val catalog = AppCatalog(context).also { it.refresh() }
    private val source = LauncherShortcutSource(context.getSystemService(LauncherApps::class.java), catalog::resolve)
    private val settings = catalog.apps.value.first { it.packageName == "com.android.settings" }

    private var originalHome: String? = null

    @Before
    fun rememberHomeRole() {
        originalHome = homeHolder()
    }

    @After
    fun restoreHomeRole() {
        setHomeHolder(originalHome)
    }

    @Test
    fun start_unknownShortcutId_returnsErrorLine() {
        setHomeHolder(PACKAGE)
        assertTrue(waitFor(TIMEOUT_MS) { source.isHome() })
        val line = source.start(ShortcutEntry(settings, "no-such-shortcut", "Fantasma", true, null))
        assertEquals(TerminalLine("impossibile aprire Fantasma: l'app non è più disponibile", LineKind.ERROR), line)
    }

    @Test
    fun shortcutsOf_withoutHomeRole_returnsEmptyList() {
        setHomeHolder(null)
        assertTrue(waitFor(TIMEOUT_MS) { !source.isHome() })
        assertEquals(emptyList<ShortcutEntry>(), source.shortcutsOf(settings))
    }

    private companion object {
        const val PACKAGE = "com.github.terminallauncher"
        const val TIMEOUT_MS = 5_000L
    }
}
