package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsCodecTest {
    @Test
    fun roundTrip_keepsEveryField() {
        val settings = LauncherSettings(theme = "ambra", prompt = "io@pixel:~$", bootEffect = true)
        assertEquals(settings, SettingsCodec.decode(SettingsCodec.encode(settings)))
    }

    @Test
    fun decode_missingFields_takeDefaults() {
        assertEquals(LauncherSettings(theme = "mono"), SettingsCodec.decode("""{"theme":"mono"}"""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_notJson_throws() {
        SettingsCodec.decode("{ non json")
    }

    @Test
    fun defaults_matchThePlan() {
        val defaults = LauncherSettings()
        assertEquals("verde", defaults.theme)
        assertEquals("bonn@telefono:~$", defaults.prompt)
        assertEquals(false, defaults.bootEffect)
    }

    @Test
    fun decode_nullFields_takeDefaults() {
        // Android's org.json returns "null" from optString on a JSON null; the codec must not depend on that
        assertEquals(LauncherSettings(), SettingsCodec.decode("""{"theme":null,"prompt":null,"bootEffect":null}"""))
    }
}
