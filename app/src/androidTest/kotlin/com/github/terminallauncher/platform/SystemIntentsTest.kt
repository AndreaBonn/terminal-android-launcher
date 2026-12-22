package com.github.terminallauncher.platform

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.MailApp
import com.github.terminallauncher.core.SettingsPage
import com.github.terminallauncher.core.UninstallResult
import com.github.terminallauncher.core.VpnIntent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SystemIntentsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val system = SystemIntents(context) { entry ->
        ComponentName(entry.packageName, entry.activityName) to Process.myUserHandle()
    }

    // A Settings task left by the previous test would only be brought to front, hiding the page asked for
    @Before
    fun closeSettings() {
        shell("am force-stop com.android.settings")
        // force-stop alone can leave the task in recents: go Home and wait until Settings is no longer on top
        shell("input keyevent KEYCODE_HOME")
        assertTrue(topActivity(), waitFor(TIMEOUT_MS) { !topActivity().contains("com.android.settings") })
    }

    @After
    fun backHome() {
        shell("input keyevent KEYCODE_HOME")
    }

    private fun topActivity(): String =
        shell("dumpsys activity activities").lineSequence().firstOrNull { it.contains("topResumedActivity") }.orEmpty()

    private fun awaitTop(fragment: String) = waitFor(TIMEOUT_MS) { topActivity().contains(fragment) }

    @Test
    fun settingsWifi_bringsTheWifiPageToFront() {
        assertTrue(system.openSettings(SettingsPage.WIFI))
        assertTrue(topActivity(), awaitTop("com.android.settings") && awaitTop("Wifi"))
    }

    @Test
    fun notificationAccess_opensTheListenerPageOfSettings() {
        assertTrue(system.openNotificationAccess())
        assertTrue(topActivity(), awaitTop("com.android.settings"))
        // The detail page is the one addressed to a single listener, not the list of all of them
        val dump = shell("dumpsys activity activities")
        assertTrue("not the detail page", dump.contains("NotificationAccessDetailsActivity"))
    }

    @Test
    fun appInfo_chrome_opensItsDetailsPage() {
        val chrome = AppEntry("Chrome", "com.android.chrome", "com.google.android.apps.chrome.Main", 0)
        assertTrue(system.appInfo(chrome))
        assertTrue(topActivity(), awaitTop("com.android.settings"))
        // Android 15 shows App info in SpaActivity; the task's root intent names the package
        val dump = shell("dumpsys activity activities")
        assertTrue("no App info intent for Chrome", dump.contains("dat=package:com.android.chrome"))
    }

    @Test
    fun uninstall_testApk_showsConfirmation_andCancelKeepsIt() {
        val testApk = AppEntry("Test", TEST_PACKAGE, "$TEST_PACKAGE.None", 0)
        assertEquals(UninstallResult.CONFIRMING, system.uninstall(testApk))
        assertTrue(topActivity(), awaitTop("packageinstaller") && awaitTop("Uninstall"))
        shell("input keyevent KEYCODE_BACK")
        assertTrue(shell("pm list packages $TEST_PACKAGE").contains("package:$TEST_PACKAGE"))
    }

    @Test
    fun uninstall_systemApp_isRefused() {
        val settings = AppEntry("Settings", "com.android.settings", "com.android.settings.Settings", 0)
        assertEquals(UninstallResult.SYSTEM_APP, system.uninstall(settings))
    }

    private class RecordingContext(base: Context, private val respond: Boolean) : ContextWrapper(base) {
        val started = mutableListOf<Intent>()
        override fun startActivity(intent: Intent) {
            started += intent
            if (!respond) throw ActivityNotFoundException()
        }
    }

    private fun vpnSentThrough(context: RecordingContext): Boolean =
        SystemIntents(context) { null }.send(VpnIntent("com.tailscale.ipn.CONNECT_VPN", "com.tailscale.ipn"))

    @Test
    fun sendVpn_startsExplicitIntentToThePackage() {
        val recording = RecordingContext(context, respond = true)
        vpnSentThrough(recording)
        val intent = recording.started.single()
        assertEquals(listOf("com.tailscale.ipn.CONNECT_VPN", "com.tailscale.ipn"), listOf(intent.action, intent.`package`))
    }

    @Test
    fun sendVpn_carriesNoExtras() {
        val recording = RecordingContext(context, respond = true)
        vpnSentThrough(recording)
        assertTrue(recording.started.single().extras?.isEmpty ?: true)
    }

    @Test
    fun sendVpn_noActivityAnswers_returnsFalse() {
        assertFalse(vpnSentThrough(RecordingContext(context, respond = false)))
    }

    @Test
    fun sendVpn_activityAnswers_returnsTrue() {
        assertTrue(vpnSentThrough(RecordingContext(context, respond = true)))
    }

    @Test
    fun composeEmail_isAMailtoSendToRestrictedToTheAppAndSendsNothing() {
        val recording = RecordingContext(context, respond = true)
        assertTrue(SystemIntents(recording) { null }.composeEmail(MailApp.GMAIL, "kasia@example.com"))
        val intent = recording.started.single()
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("mailto:kasia@example.com", intent.dataString)
        assertEquals("com.google.android.gm", intent.`package`)
        assertTrue(intent.extras?.isEmpty ?: true)
    }

    @Test
    fun composeEmail_encodesWhatIsNotAMailboxCharacter() {
        fun dataFor(address: String): String? {
            val recording = RecordingContext(context, respond = true)
            SystemIntents(recording) { null }.composeEmail(MailApp.GMAIL, address)
            return recording.started.single().dataString
        }
        assertEquals("mailto:a%2Bb@x.it", dataFor("a+b@x.it"))
        assertEquals("mailto:j%C3%B6rg@x.it", dataFor("jörg@x.it"))
    }

    @Test
    fun composeEmail_noActivityAnswers_returnsFalse() {
        assertFalse(SystemIntents(RecordingContext(context, respond = false)) { null }.composeEmail(MailApp.OUTLOOK, "a@b.it"))
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val TEST_PACKAGE = "com.github.terminallauncher.test"
    }
}
