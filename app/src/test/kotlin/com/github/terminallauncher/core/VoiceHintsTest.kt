package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceHintsTest {
    private fun app(label: String) = AppEntry(label, "pkg.$label", "Main", 0)

    @Test
    fun hints_areTheAppNames_aliases_andCommandWords_onceEach() {
        val hints = VoiceHints.of(listOf(app("Tailscale"), app("YT Music"), app("Tailscale")), listOf("kasia"))
        assertEquals(listOf("Tailscale", "YT Music", "kasia"), hints.take(3))
        assertTrue(CommandNames.ALL.all { it in hints })
        assertEquals(hints.distinct(), hints)
    }

    /** App names first: on a phone with many apps the cap drops command words before any app. */
    @Test
    fun hints_areCapped_keepingAppsFirst() {
        val apps = List(VoiceHints.MAX + 10) { app("app$it") }
        val hints = VoiceHints.of(apps, emptyList())
        assertEquals(VoiceHints.MAX, hints.size)
        assertEquals("app0", hints.first())
    }
}
