package com.github.terminallauncher.platform

import android.content.ComponentName
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.Messages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLauncherTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val catalog = AppCatalog(context).also { it.refresh() }

    private class RecordingGateway : LauncherGateway {
        val calls = mutableListOf<List<Any?>>()
        override fun startMain(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?) {
            calls += listOf("main", component, user, sourceBounds, opts)
        }
        override fun startDetails(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?) {
            calls += listOf("details", component, user, sourceBounds, opts)
        }
    }

    private fun settings(): AppEntry = catalog.apps.value.first { it.packageName == SETTINGS }

    @Test
    fun launch_settings_bringsSettingsToForeground() {
        val launcher = AppLauncher(SystemLauncherGateway(launcherApps), catalog::resolve)
        val line = launcher.open(settings()).text
        assertEquals(Messages.launched(settings().label), line)
        val resumed = waitFor(TIMEOUT_MS) {
            shell("dumpsys activity activities").lineSequence()
                .any { it.contains("topResumedActivity") && it.contains(SETTINGS) }
        }
        assertTrue("settings not in foreground", resumed)
        shell("input keyevent KEYCODE_HOME")
    }

    @Test
    fun launch_passesNoBoundsAndNoOptions() {
        val gateway = RecordingGateway()
        AppLauncher(gateway, catalog::resolve).open(settings())
        val expected = listOf("main", ComponentName(SETTINGS, settings().activityName), Process.myUserHandle(), null, null)
        assertEquals(listOf(expected), gateway.calls)
    }

    @Test
    fun launch_missingActivity_returnsErrorLine() {
        val ghost = settings().copy(label = "Fantasma", activityName = "com.android.settings.DoesNotExist")
        val launcher = AppLauncher(SystemLauncherGateway(launcherApps), catalog::resolve)
        assertTrue(launcher.open(ghost).text.startsWith("impossibile aprire Fantasma"))
    }

    private companion object {
        const val SETTINGS = "com.android.settings"
        const val TIMEOUT_MS = 5_000L
    }
}
