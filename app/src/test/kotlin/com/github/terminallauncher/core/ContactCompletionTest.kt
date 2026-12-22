package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactCompletionTest {
    private val whatsapp = mapOf(MessagingApp.WHATSAPP to DataRow(1, MessagingApp.WHATSAPP.mimetype))
    private val kasia = Contact(1, "Kasia", listOf("1"), whatsapp)
    private val karim = Contact(2, "Karim", listOf("2"))
    private val luca = Contact(3, "Luca Rossi", listOf("3"))
    private val everyone = listOf(kasia, karim, luca)

    private fun complete(line: String, contacts: List<Contact> = everyone) = Completer.complete(line, emptyList(), emptyList(), contacts)

    @Test fun call_afterTheCommand_proposesTheMatchingNames() {
        val result = complete("chiama ka")
        assertEquals(listOf("Kasia", "Karim"), result.candidates)
        assertEquals("chiama ka", result.text)
    }

    @Test fun call_singleMatch_completesTheName() {
        assertEquals("sms Kasia", complete("sms kas").text)
        assertEquals("chiama Luca Rossi", complete("chiama ross").text)
    }

    @Test fun chatApp_proposesOnlyWhoHasThatAppsRow() {
        assertEquals(listOf("Kasia"), complete("whatsapp ka").candidates)
        assertEquals("whatsapp Kasia", complete("whatsapp ka").text)
        assertTrue(complete("telegram ka").candidates.isEmpty())
    }

    @Test fun withoutContacts_noNamesButTheCommandsStillComplete() {
        assertTrue(complete("chiama ka", emptyList()).candidates.isEmpty())
        assertEquals("chiama ka", complete("chiama ka", emptyList()).text)
        assertTrue(complete("chia", emptyList()).candidates.contains("chiama"))
    }

    @Test fun names_areAtMostFive_andNeedTwoCharacters() {
        val many = (1..8).map { Contact(it.toLong(), "Marco $it", listOf("1")) }
        assertEquals(5, complete("chiama ma", many).candidates.size)
        assertTrue(complete("chiama m", many).candidates.isEmpty())
    }

    @Test fun pick_aNameReplacesTheArgument() {
        assertEquals("chiama Kasia", Completer.replaceWord("chiama ka", "Kasia"))
        assertEquals("whatsapp Kasia", Completer.replaceWord("whatsapp ka", "Kasia"))
    }

    @Test fun commonPrefix_isComputedOnEveryMatch_notOnTheFirstFive() {
        val many = ('A'..'E').map { Contact(it.code.toLong(), "Marco $it", listOf("1")) } + Contact(9, "Marcus", listOf("1"))
        val result = complete("chiama ma", many)
        assertEquals(5, result.candidates.size)
        assertEquals("chiama marc", result.text)
    }
}
