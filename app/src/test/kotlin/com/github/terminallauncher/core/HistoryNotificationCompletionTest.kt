package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryNotificationCompletionTest {
    private fun complete(line: String) = Completer.complete(line, CompletionSources())

    @Test
    fun complete_batchC_cronologiaRmAndNotifiche() {
        assertEquals(listOf("pulisci"), complete("cronologia ").candidates)
        assertEquals(emptyList<String>(), complete("cronologia c").candidates)
        val english = complete("history c")
        assertEquals(listOf("clear"), english.candidates)
        assertEquals("history clear", english.text)
        assertEquals(listOf("pulisci"), complete("history p").candidates)
        assertEquals(listOf("alert"), complete("rm ").candidates)
        assertEquals("rm alert ", Completer.replaceWord("rm a", "alert"))
        assertEquals(listOf("tutto"), complete("rm alert ").candidates)
        assertEquals(listOf("accesso"), complete("notifiche a").candidates)
    }
}
