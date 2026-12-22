package com.github.terminallauncher.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class SystemInfoSourceTest {
    @Test fun readsDeviceFacts() {
        val facts = AndroidSystemInfoSource(InstrumentationRegistry.getInstrumentation().targetContext).read()
        assertEquals(shell("getprop ro.product.model").trim(), facts.model)
        assertEquals(shell("getprop ro.build.version.release").trim(), facts.release)
        val line = shell("df -k /data").trim().lines().last().trim().split(Regex("\\s+"))
        val available = line[line.size - 3].toLong() * 1024
        assertTrue("free space differs from df", abs(facts.freeBytes - available) <= available / 100)
    }
}
