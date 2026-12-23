package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Answer Q2: what the mic heard runs at once only when it opens or shows something; the rest waits for Enter. */
class VoiceGateTest {
    @Test
    fun anAppName_runsAtOnce() {
        assertEquals(VoiceAction.Run("chrome"), VoiceGate.decide("chrome"))
        assertEquals(VoiceAction.Run("apri chrome"), VoiceGate.decide("apri chrome"))
    }

    @Test
    fun readOnlyCommands_runAtOnce() {
        val lines = listOf("impostazioni wifi", "aiuto", "app", "cronologia", "info chrome", "widget", "voce")
        assertEquals(lines.map(VoiceAction::Run), lines.map(VoiceGate::decide))
    }

    @Test
    fun commandsThatChangeSomething_waitInThePrompt() {
        val lines = listOf(
            "disinstalla chrome", "widget rimuovi 1", "widget pulisci", "widget aggiungi meteo",
            "widget aggiungi meteo 2x2", "widget dimensione 2 4x2", "widget sposta 3 2", "alias x=chrome",
            "togli-alias x", "profilo lavoro pausa", "privato chiudi", "vpn su", "tema ambra", "prompt ciao",
            "avvio no", "pulisci", "sc whatsapp kasia",
        )
        assertEquals(lines.map(VoiceAction::Fill), lines.map(VoiceGate::decide))
    }

    @Test
    fun aKnownCommandWithWrongArguments_waitsInThePrompt() {
        assertEquals(VoiceAction.Fill("voce prova"), VoiceGate.decide("voce prova"))
    }

    @Test
    fun recognizerPunctuationAndCase_areDroppedBeforeDeciding() {
        assertEquals(VoiceAction.Run("Chrome"), VoiceGate.decide("  Chrome. "))
        assertEquals(VoiceAction.Fill("Disinstalla Chrome"), VoiceGate.decide("Disinstalla Chrome!"))
    }

    @Test
    fun nothingHeard_isIgnored() {
        assertEquals(VoiceAction.Ignore, VoiceGate.decide("   "))
        assertEquals(VoiceAction.Ignore, VoiceGate.decide("."))
    }
}
