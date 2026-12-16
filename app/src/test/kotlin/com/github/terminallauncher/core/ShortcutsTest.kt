package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutsTest {
    private val whatsapp = AppEntry("WhatsApp", "com.whatsapp", "com.whatsapp.Main", 0)
    private fun sc(id: String, label: String, enabled: Boolean = true, reason: String? = null) =
        ShortcutEntry(whatsapp, id, label, enabled, reason)

    private val kasia = sc("k", "Kasia")
    private val mamma = sc("m", "Mamma")
    private val marco = sc("mc", "Marco", enabled = false, reason = "chat archiviata")
    private val list = listOf(mamma, kasia, marco)

    @Test
    fun numbering_isStableByLabel() {
        assertEquals(listOf(kasia, mamma, marco), Shortcuts.numbered(list))
    }

    @Test
    fun selectByNumber() {
        assertEquals(ShortcutSelection.One(mamma), Shortcuts.select(list, "2"))
        assertEquals(ShortcutSelection.None, Shortcuts.select(list, "9"))
    }

    @Test
    fun selectByName_fuzzy() {
        assertEquals(ShortcutSelection.One(kasia), Shortcuts.select(list, "kasia"))
        assertEquals(ShortcutSelection.One(kasia), Shortcuts.select(list, "kas"))
    }

    @Test
    fun selectOnlyFuzzyCandidate_listsInsteadOfOpening() {
        val list = listOf(sc("x", "Esci"))
        assertEquals(ShortcutSelection.Many(list), Shortcuts.select(list, "esco"))
    }

    @Test
    fun selectAmbiguousName_listsCandidates() {
        assertEquals(ShortcutSelection.Many(listOf(mamma, marco)), Shortcuts.select(list, "ma"))
    }

    @Test
    fun selectMissingName_isNone() {
        assertEquals(ShortcutSelection.None, Shortcuts.select(list, "zzz"))
    }

    @Test
    fun selectDisabled_carriesTheReason() {
        assertEquals(ShortcutSelection.Disabled(marco), Shortcuts.select(list, "marco"))
    }

    @Test
    fun parser_keepsShortcutArguments() {
        assertEquals(Command.Shortcut(listOf("chrome", "2")), CommandParser.parse("sc chrome 2"))
        assertEquals(Command.Shortcut(listOf("whatsapp", "kasia")), CommandParser.parse("sc whatsapp kasia"))
        assertEquals(Command.Shortcut(listOf("nuova scheda")), CommandParser.parse("sc \"nuova scheda\""))
        assertEquals(Command.Shortcut(emptyList()), CommandParser.parse("sc"))
    }
    @Test
    fun numbering_equalLabels_ordersByIdIgnoringCase() {
        val first = sc("a", "kasia")
        val second = sc("b", "Kasia")
        assertEquals(listOf(first, second), Shortcuts.numbered(listOf(second, first)))
    }

    @Test
    fun select_exactName_winsOverPrefix() {
        val longer = sc("other", "Kasia 2")
        assertEquals(ShortcutSelection.One(kasia), Shortcuts.select(listOf(longer, kasia), "kasia"))
    }

}
