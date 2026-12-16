package com.github.terminallauncher.platform

import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.AliasTarget
import com.github.terminallauncher.core.LinkIntent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkErrorTest {
    private val system = SystemIntents(InstrumentationRegistry.getInstrumentation().targetContext) { null }

    @Test
    fun schemeWithoutApp_returnsFalseWithoutCrashing() {
        assertFalse(system.view(LinkIntent.of(AliasTarget.Link("rdp://pc.local"))))
    }

    @Test
    fun schemeWithApp_returnsTrue() {
        assertTrue(system.view(LinkIntent.of(AliasTarget.Link("https://example.org"))))
        shell("input keyevent KEYCODE_HOME")
    }
}
