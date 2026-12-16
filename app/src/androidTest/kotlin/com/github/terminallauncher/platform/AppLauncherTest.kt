package com.github.terminallauncher.platform

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.core.TerminalLine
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
        val line = launcher.open(ghost)
        assertTrue(line.text.startsWith("impossibile aprire Fantasma") && line.kind == LineKind.ERROR)
    }

    private class ThrowingGateway(private val error: RuntimeException) : LauncherGateway {
        override fun startMain(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?) {
            throw error
        }
        override fun startDetails(component: ComponentName, user: UserHandle, sourceBounds: Rect?, opts: Bundle?) {
            throw error
        }
    }

    @Test
    fun open_synthetic_opensAppDetails() {
        val gateway = RecordingGateway()
        AppLauncher(gateway, catalog::resolve).open(settings().copy(isSynthetic = true))
        assertEquals(listOf("details"), gateway.calls.map { it.first() })
    }

    @Test
    fun open_gatewayDenied_returnsErrorLineWithDeniedText() {
        val launcher = AppLauncher(ThrowingGateway(SecurityException("denied")), catalog::resolve)
        val line = launcher.open(settings().copy(label = "Banca"))
        assertEquals(
            TerminalLine("impossibile aprire Banca: il sistema non lo consente", LineKind.ERROR),
            line,
        )
    }

    @Test
    fun open_activityNotFound_returnsErrorKind() {
        val launcher = AppLauncher(ThrowingGateway(ActivityNotFoundException()), catalog::resolve)
        assertEquals(LineKind.ERROR, launcher.open(settings()).kind)
    }

    @Test
    fun open_unresolvable_returnsErrorWithoutCallingGateway() {
        val gateway = RecordingGateway()
        val line = AppLauncher(gateway, { null }).open(settings().copy(label = "Fantasma"))
        assertEquals(
            TerminalLine("impossibile aprire Fantasma: l'app non è più disponibile", LineKind.ERROR) to emptyList<Any>(),
            line to gateway.calls,
        )
    }

    private companion object {
        const val SETTINGS = "com.android.settings"
        const val TIMEOUT_MS = 5_000L
    }
}
