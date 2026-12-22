package com.github.terminallauncher.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceNameTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun deviceName_isReadableWithoutPermissionsAndMatchesTheShell() {
        val fromShell = shell("settings get global device_name").trim().takeUnless { it == "null" }
        assertEquals(fromShell, deviceName(context))
    }
}
