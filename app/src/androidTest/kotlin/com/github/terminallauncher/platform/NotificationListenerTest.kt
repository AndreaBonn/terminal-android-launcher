package com.github.terminallauncher.platform

import android.provider.Telephony
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.Dismissal
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Runs on the AVD: the launcher process receives real notifications posted by the shell once the access is granted. */
class NotificationListenerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val component = "com.github.terminallauncher/com.github.terminallauncher.platform.NotificationRowsListener"
    private val tag = "listenertest"

    @Before
    fun grantAccess() {
        // Access may be left granted by a reboot check or by hand: start every test from the denied state
        shell("cmd notification disallow_listener $component")
        assertTrue("a stale instance is still bound", waitFor(BIND_TIMEOUT_MS) { NotificationRowsListener.instance == null })
        shell("cmd notification allow_listener $component")
        assertTrue("the system did not bind the listener", waitFor(BIND_TIMEOUT_MS) { NotificationRowsListener.instance != null })
    }

    @After
    fun removeProbesAndDenyAccess() {
        NotificationRowsListener.instance?.let { listener ->
            listener.activeNotifications.filter { it.tag == tag }.forEach { listener.cancelNotification(it.key) }
        }
        waitFor(FLOW_TIMEOUT_MS) { ours().isEmpty() }
        shell("cmd notification disallow_listener $component")
        assertTrue("the listener stayed bound after the deny", waitFor(BIND_TIMEOUT_MS) { NotificationRowsListener.instance == null })
    }

    private fun ours() = NotificationRowsListener.facts.value.filter { it.key.contains("|$tag|") }

    private fun postConversation() {
        shell("cmd notification post -t Kasia -S messaging --conversation Kasia --message Kasia:segreto-uno --message Kasia:segreto-due $tag x")
    }

    @Test
    fun conversationNotification_reachesTheFlowWithItsCountAndNoText() {
        postConversation()
        assertTrue("no fact within 2 s", waitFor(FLOW_TIMEOUT_MS) { ours().isNotEmpty() })
        val fact = ours().single()
        assertEquals("Kasia", fact.conversationTitle)
        assertEquals(2, fact.messageCount)
        assertEquals("com.android.shell", fact.packageName)
        assertFalse(fact.isGroupSummary)
        assertFalse("the shell is not on the allowlist", fact.isAllowlisted)
        assertFalse("message text leaked into a fact: $fact", fact.toString().contains("segreto"))
    }

    @Test
    fun unboundWhileAccessIsGranted_bindsAgainWithANewInstance() {
        val first = NotificationRowsListener.instance!!
        first.requestUnbind()
        assertTrue("no new instance after the unbind", waitFor(BIND_TIMEOUT_MS) {
            NotificationRowsListener.instance.let { it != null && it !== first }
        })
        postConversation()
        assertTrue("the new instance does not publish", waitFor(FLOW_TIMEOUT_MS) { ours().isNotEmpty() })
    }

    @Test
    fun cancelledNotification_leavesTheFlowWithin2Seconds() {
        postConversation()
        assertTrue(waitFor(FLOW_TIMEOUT_MS) { ours().isNotEmpty() })
        val key = ours().single().key
        NotificationRowsListener.instance!!.cancelNotification(key)
        assertTrue("fact still there after 2 s", waitFor(FLOW_TIMEOUT_MS) { ours().isEmpty() })
    }

    @Test
    fun defaultSmsApp_isReadWithoutAnyPermission() {
        assertNotNull("no default SMS app on the AVD", NotificationRowsListener.defaultSmsPackage(context))
    }

    @Test
    fun factOfTheDefaultSmsApp_isAllowlisted_andTheSmsPackageIsReadAtEveryUpdate() {
        val original = NotificationRowsListener.defaultSmsPackage
        try {
            NotificationRowsListener.defaultSmsPackage = { "com.android.shell" }
            postConversation()
            assertTrue("shell is not allowlisted while it is the SMS app", waitFor(FLOW_TIMEOUT_MS) { ours().singleOrNull()?.isAllowlisted == true })
            NotificationRowsListener.defaultSmsPackage = { null }
            shell("cmd notification post -t Altro $tag y")
            assertTrue("the change of SMS app did not count at the next update", waitFor(FLOW_TIMEOUT_MS) { ours().isNotEmpty() && ours().none { it.isAllowlisted } })
        } finally {
            NotificationRowsListener.defaultSmsPackage = original
        }
    }

    @Test
    fun dismiss_throughTheRealListener_removesTheNotificationFromTheSystemAndCountsOnlyWhatWasThere() {
        postConversation()
        assertTrue(waitFor(FLOW_TIMEOUT_MS) { ours().isNotEmpty() })
        val key = ours().single().key
        val opener = NotificationOpener(context)
        assertEquals(Dismissal.Removed(1), opener.dismiss(listOf(key, "no|such|key")))
        assertTrue("still in the system after 2 s", waitFor(FLOW_TIMEOUT_MS) {
            NotificationRowsListener.instance?.activeNotifications.orEmpty().none { it.key == key }
        })
        assertEquals(Dismissal.Removed(0), opener.dismiss(listOf(key)))
    }

    @Test
    fun denyingAccess_emptiesTheFlowAndUnbindsTheListener() {
        postConversation()
        assertTrue(waitFor(FLOW_TIMEOUT_MS) { ours().isNotEmpty() })
        assertTrue("the setting does not list the listener", waitFor(FLOW_TIMEOUT_MS) { NotificationRowsListener.isAccessGranted(context) })
        shell("cmd notification disallow_listener $component")
        assertTrue("flow not empty after 2 s", waitFor(FLOW_TIMEOUT_MS) { NotificationRowsListener.facts.value.isEmpty() })
        assertTrue("the setting still lists the listener", waitFor(FLOW_TIMEOUT_MS) { !NotificationRowsListener.isAccessGranted(context) })
        assertNull(NotificationRowsListener.instance)
    }

    private companion object {
        const val BIND_TIMEOUT_MS = 5_000L
        const val FLOW_TIMEOUT_MS = 2_000L
    }
}
