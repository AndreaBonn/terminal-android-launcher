package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CompletionTest {
    private fun app(label: String, pkg: String) = AppEntry(label, pkg, "$pkg.Main", 0)

    private val apps = listOf(
        app("Calcolatrice", "com.google.android.calculator"),
        app("Calcio Live", "it.calcio.live"),
        app("Chrome", "com.android.chrome"),
        app("Fotocamera", "com.android.camera"),
        app("Google Maps", "com.google.android.apps.maps"),
    )

    @Test
    fun complete_sharedPrefix_extendsToLongestCommonPrefix() {
        val result = Completer.complete("cal", apps)
        assertEquals("calc", result.text)
        assertEquals(listOf("calc", "Calcio Live", "Calcolatrice"), result.candidates)
    }

    @Test
    fun complete_singleApp_completesTheFullLabel() {
        assertEquals("Fotocamera", Completer.complete("fotoc", apps).text)
    }

    @Test
    fun complete_commandPrefix_listsCommandsBeforeApps() {
        val result = Completer.complete("c", apps)
        assertEquals("cronologia", result.candidates.first())
        assertEquals(5, result.candidates.size)
    }

    @Test
    fun complete_argumentOfAppCommand_completesTheAppName() {
        val result = Completer.complete("info chr", apps)
        assertEquals("info Chrome", result.text)
        assertEquals(listOf("Chrome"), result.candidates)
    }

    @Test
    fun complete_noCandidates_leavesInputUnchanged() {
        val result = Completer.complete("zzz", apps)
        assertEquals("zzz", result.text)
        assertEquals(emptyList<String>(), result.candidates)
    }

    @Test
    fun complete_fuzzyCandidate_isListedButDoesNotRewriteInput() {
        val result = Completer.complete("chorme", apps)
        assertEquals("chorme", result.text)
        assertEquals(listOf("Chrome"), result.candidates)
    }

    @Test
    fun complete_blankInput_hasNoCandidates() {
        assertEquals(emptyList<String>(), Completer.complete("", apps).candidates)
    }
    @Test
    fun complete_unknownAppArgument_leavesInputUnchanged() {
        val result = Completer.complete("info zzz", apps)
        assertEquals("info zzz", result.text)
        assertEquals(emptyList<String>(), result.candidates)
    }

    @Test
    fun complete_englishHistory_completesFromHist() {
        val result = Completer.complete("hist", apps)
        assertEquals("history", result.text)
        assertEquals(listOf("history"), result.candidates)
    }

    @Test
    fun complete_clockCommands_completeFromTheirPrefix() {
        assertEquals("timer", Completer.complete("tim", apps).text)
        assertEquals("sveglia", Completer.complete("sve", apps).text)
    }

    @Test
    fun complete_widgetSpace_offersSubcommands() {
        val result = Completer.complete("widget ", apps)
        assertEquals(listOf("aggiungi", "rimuovi", "pulisci"), result.candidates)
        assertEquals("widget ", result.text)
    }

    @Test
    fun complete_widgetPrefix_filtersAndGhostsTheSubcommand() {
        val result = Completer.complete("widget ri", apps)
        assertEquals(listOf("rimuovi"), result.candidates)
        assertEquals("widget rimuovi", result.text)
        assertEquals(emptyList<String>(), Completer.complete("widget zz", apps).candidates)
        assertEquals(emptyList<String>(), Completer.complete("widget aggiungi me", apps).candidates)
    }

    @Test
    fun replaceWord_tableSubcommand_keepsTheCommand() {
        assertEquals("widget pulisci", Completer.replaceWord("widget ", "pulisci"))
        assertEquals("widget rimuovi ", Completer.replaceWord("widget ri", "rimuovi"))
        assertEquals("widget aggiungi ", Completer.replaceWord("  widget ", "aggiungi"))
    }
}

class ReplaceWordTest {
    @Test
    fun replaceWord_firstWord_isReplacedByCandidate() {
        assertEquals("Fotocamera", Completer.replaceWord("fot", "Fotocamera"))
    }

    @Test
    fun replaceWord_argumentOfAppCommand_keepsTheCommand() {
        assertEquals("info Chrome", Completer.replaceWord("info chr", "Chrome"))
    }

    @Test
    fun replaceWord_otherCommandWithArgument_replacesTheLine() {
        assertEquals("cronologia", Completer.replaceWord("pulisci x", "cronologia"))
    }
}

class LeadingSpaceCompletionTest {
    @Test
    fun complete_leadingSpaces_areIgnored() {
        val chrome = AppEntry("Chrome", "com.android.chrome", "com.google.Main", 0)
        val result = Completer.complete("  chr", listOf(chrome))
        assertEquals("Chrome", result.text)
        assertEquals(listOf("Chrome"), result.candidates)
    }
}

class AliasCompletionTest {
    @Test
    fun aliasNames_areCandidates() {
        val result = Completer.complete("me", emptyList(), aliasNames = listOf("nas", "meteo"))
        assertEquals(listOf("meteo"), result.candidates)
        assertEquals("meteo", result.text)
    }
}

class MultiWordCompletionTest {
    private val maps = AppEntry("Google Maps", "com.google.android.apps.maps", "m.Main", 0)

    @Test
    fun multiWordAppName_isCompleted() {
        val result = Completer.complete("google ma", listOf(maps))
        assertEquals(listOf("Google Maps"), result.candidates)
        assertEquals("Google Maps", result.text)
    }

    @Test
    fun commandWithoutAppArgument_stillGetsNoCandidates() {
        assertEquals(emptyList<String>(), Completer.complete("tema ma", listOf(maps)).candidates)
    }

    @Test
    fun replaceWord_leadingSpaces_keepsTheCommand() {
        assertEquals("info Chrome", Completer.replaceWord("  info chr", "Chrome"))
    }
}
