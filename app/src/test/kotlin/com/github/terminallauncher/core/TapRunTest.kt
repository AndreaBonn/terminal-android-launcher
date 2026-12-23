package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Decision D8: a tapped row runs at once by [TapRun], a wider rule than [QuickRun], which the mic keeps. */
class TapRunTest {
    @Test
    fun everythingQuickRunAllows_runsAtOnceOnATap() {
        val lines = listOf("chrome", "apri chrome", "impostazioni wifi", "aiuto", "app", "cronologia", "info chrome", "widget", "voce")
        assertTrue(lines.all(TapRun::runsAtOnce))
    }

    @Test
    fun addingAWidget_runsAtOnceOnATap() {
        assertTrue(TapRun.runsAtOnce("widget aggiungi 3"))
        assertTrue(TapRun.runsAtOnce("widget aggiungi meteo"))
        assertTrue(TapRun.runsAtOnce("widget aggiungi 3 2x2"))
    }

    @Test
    fun callingOrTextingANumberedMatch_runsAtOnceOnATap() {
        assertTrue(TapRun.runsAtOnce("chiama mario 2"))
        assertTrue(TapRun.runsAtOnce("sms mario 1"))
    }

    @Test
    fun callingByNameWithoutANumber_waits() {
        assertFalse(TapRun.runsAtOnce("chiama mario"))
        assertFalse(TapRun.runsAtOnce("chiama"))
        assertFalse(TapRun.runsAtOnce("sms"))
    }

    @Test
    fun anythingThatChangesOrDeletes_waitsInThePrompt() {
        val lines = listOf(
            "widget rimuovi 1", "widget pulisci", "widget dimensione 2 4x2", "widget sposta 3 2", "disinstalla chrome", "alias x=chrome", "togli-alias x",
            "rm alert 2", "profilo lavoro pausa", "privato chiudi", "vpn su", "tema ambra", "prompt ciao",
            "avvio no", "pulisci", "sc whatsapp kasia", "cronologia pulisci", "sfondo blocco", "whatsapp mario 2",
            "gmail mario 2", "chiama 2",
        )
        assertEquals(emptyList<String>(), lines.filter(TapRun::runsAtOnce))
    }

    @Test
    fun anEmptyLine_waits() {
        assertFalse(TapRun.runsAtOnce(""))
    }

    @Test
    fun quickRunAndTheMic_stayAsTheyWere() {
        assertFalse(QuickRun.runsAtOnce("widget aggiungi 3"))
        assertFalse(QuickRun.runsAtOnce("chiama mario 2"))
        assertEquals(VoiceAction.Fill("widget aggiungi 3"), VoiceGate.decide("widget aggiungi 3"))
    }

    @Test
    fun openingANotification_runsAtOnce_listingAndAccessWait() {
        assertTrue(TapRun.runsAtOnce("notifiche 1"))
        assertFalse(TapRun.runsAtOnce("notifiche accesso"))
        assertFalse(TapRun.runsAtOnce("rm alert 1"))
    }
}
