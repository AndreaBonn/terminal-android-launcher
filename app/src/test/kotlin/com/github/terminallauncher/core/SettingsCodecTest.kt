package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsCodecTest {
    @Test
    fun roundTrip_keepsEveryField() {
        val settings = LauncherSettings(theme = "ambra", prompt = "io@pixel:~$", bootEffect = true, user = "kasia", userAsked = true)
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
        assertEquals("{utente}@{host}:~$", defaults.prompt)
        assertEquals(null, defaults.user)
        assertEquals(false, defaults.userAsked)
        assertEquals(false, defaults.bootEffect)
    }

    @Test
    fun decode_nullFields_takeDefaults() {
        // Android's org.json returns "null" from optString on a JSON null; the codec must not depend on that
        assertEquals(LauncherSettings(), SettingsCodec.decode("""{"theme":null,"prompt":null,"bootEffect":null}"""))
    }

    @Test
    fun decode_oldFixedDefaultPrompt_becomesTheNewDefault() {
        val old = "\u0062onn@telefono:~$"
        val decoded = SettingsCodec.decode("""{"theme":"ambra","prompt":"$old"}""")
        assertEquals(PromptFormat.DEFAULT, decoded.prompt)
        assertEquals("ambra", decoded.theme)
        assertEquals(false, decoded.userAsked)
    }

    @Test
    fun decode_customPrompt_staysIdentical() {
        assertEquals("{ora} >", SettingsCodec.decode("""{"prompt":"{ora} >"}""").prompt)
        assertEquals("io@telefono:~$", SettingsCodec.decode("""{"prompt":"io@telefono:~$"}""").prompt)
    }

    @Test
    fun decode_userFields_areRead() {
        val decoded = SettingsCodec.decode("""{"user":"kasia","userAsked":true}""")
        assertEquals("kasia", decoded.user)
        assertEquals(true, decoded.userAsked)
    }

    @Test
    fun decode_invalidUser_isDropped() {
        assertEquals(null, SettingsCodec.decode("""{"user":"a b"}""").user)
    }
}
