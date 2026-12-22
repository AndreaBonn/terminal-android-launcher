package com.github.terminallauncher.platform

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
