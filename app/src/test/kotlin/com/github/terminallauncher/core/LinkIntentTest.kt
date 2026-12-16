package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkIntentTest {
    @Test
    fun everyLink_isAPlainViewWithNewTaskOnly() {
        listOf("https://www.ilmeteo.it", "ssh://bonn@nas.local", "tel:+390701234567", "geo:0,0?q=Roma").forEach {
            val intent = LinkIntent.of(AliasTarget.Link(it))
            assertEquals(LinkIntent.ACTION_VIEW, intent.action)
            assertEquals(it, intent.uri)
            assertTrue(intent.newTask)
            assertNull(intent.component)
            assertTrue(intent.extras.isEmpty())
        }
    }

    @Test
    fun tel_isNeverACall() {
        assertEquals("android.intent.action.VIEW", LinkIntent.of(AliasTarget.Link("tel:+39070")).action)
    }
}
