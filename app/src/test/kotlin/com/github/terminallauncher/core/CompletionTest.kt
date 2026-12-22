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
        val result = Completer.complete("cal", CompletionSources(apps))
        assertEquals("calc", result.text)
        assertEquals(listOf("calc", "Calcio Live", "Calcolatrice"), result.candidates)
    }

    @Test
    fun complete_singleApp_completesTheFullLabel() {
        assertEquals("Fotocamera", Completer.complete("fotoc", CompletionSources(apps)).text)
    }

    @Test
    fun complete_commandPrefix_listsCommandsBeforeApps() {
        val result = Completer.complete("c", CompletionSources(apps))
        assertEquals("cronologia", result.candidates.first())
        assertEquals(5, result.candidates.size)
    }

    @Test
    fun complete_argumentOfAppCommand_completesTheAppName() {
        val result = Completer.complete("info chr", CompletionSources(apps))
        assertEquals("info Chrome", result.text)
        assertEquals(listOf("Chrome"), result.candidates)
    }

    @Test
    fun complete_noCandidates_leavesInputUnchanged() {
        val result = Completer.complete("zzz", CompletionSources(apps))
        assertEquals("zzz", result.text)
        assertEquals(emptyList<String>(), result.candidates)
    }

    @Test
    fun complete_fuzzyCandidate_isListedButDoesNotRewriteInput() {
        val result = Completer.complete("chorme", CompletionSources(apps))
        assertEquals("chorme", result.text)
        assertEquals(listOf("Chrome"), result.candidates)
    }

    @Test
    fun complete_blankInput_hasNoCandidates() {
        assertEquals(emptyList<String>(), Completer.complete("", CompletionSources(apps)).candidates)
    }
    @Test
    fun complete_unknownAppArgument_leavesInputUnchanged() {
        val result = Completer.complete("info zzz", CompletionSources(apps))
        assertEquals("info zzz", result.text)
        assertEquals(emptyList<String>(), result.candidates)
    }

    @Test
    fun complete_englishHistory_completesFromHist() {
        val result = Completer.complete("hist", CompletionSources(apps))
        assertEquals("history", result.text)
        assertEquals(listOf("history"), result.candidates)
    }

    @Test
    fun complete_clockCommands_completeFromTheirPrefix() {
        assertEquals("timer", Completer.complete("tim", CompletionSources(apps)).text)
        assertEquals("sveglia", Completer.complete("sve", CompletionSources(apps)).text)
    }

    @Test
    fun complete_widgetSpace_offersSubcommands() {
        val result = Completer.complete("widget ", CompletionSources(apps))
        assertEquals(listOf("aggiungi", "rimuovi", "pulisci"), result.candidates)
        assertEquals("widget ", result.text)
    }

    @Test
    fun complete_widgetPrefix_filtersAndGhostsTheSubcommand() {
        val result = Completer.complete("widget ri", CompletionSources(apps))
        assertEquals(listOf("rimuovi"), result.candidates)
        assertEquals("widget rimuovi", result.text)
        assertEquals(emptyList<String>(), Completer.complete("widget zz", CompletionSources(apps)).candidates)
        assertEquals(emptyList<String>(), Completer.complete("widget aggiungi me", CompletionSources(apps)).candidates)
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
        val result = Completer.complete("  chr", CompletionSources(listOf(chrome)))
        assertEquals("Chrome", result.text)
        assertEquals(listOf("Chrome"), result.candidates)
    }
}

class AliasCompletionTest {
    @Test
    fun aliasNames_areCandidates() {
        val result = Completer.complete("me", CompletionSources(aliases = listOf("nas", "meteo")))
        assertEquals(listOf("meteo"), result.candidates)
        assertEquals("meteo", result.text)
    }
}

class MultiWordCompletionTest {
    private val maps = AppEntry("Google Maps", "com.google.android.apps.maps", "m.Main", 0)

    @Test
    fun multiWordAppName_isCompleted() {
        val result = Completer.complete("google ma", CompletionSources(listOf(maps)))
        assertEquals(listOf("Google Maps"), result.candidates)
        assertEquals("Google Maps", result.text)
    }

    @Test
    fun commandWithoutAppArgument_stillGetsNoCandidates() {
        assertEquals(emptyList<String>(), Completer.complete("tema ma", CompletionSources(listOf(maps))).candidates)
    }

    @Test
    fun replaceWord_leadingSpaces_keepsTheCommand() {
        assertEquals("info Chrome", Completer.replaceWord("  info chr", "Chrome"))
    }
}

class CompletionSourcesTest {
    private val kasia = Contact(id = 1, name = "Kasia", phones = listOf("+39 333 1112233"))

    @Test
    fun sources_default_isEmptyEverywhere() {
        assertEquals(emptyList<String>(), Completer.complete("chiama ka", CompletionSources()).candidates)
        assertEquals(emptyList<String>(), Completer.complete("zz", CompletionSources()).candidates)
    }

    @Test
    fun sources_contacts_feedTheNamesAfterChiama() {
        val result = Completer.complete("chiama ka", CompletionSources(contacts = listOf(kasia)))
        assertEquals(listOf("Kasia"), result.candidates)
    }
}

class TableValueCompletionTest {
    private fun complete(line: String) = Completer.complete(line, CompletionSources())

    @Test
    fun accentedValue_isCompletedLikeTheParserReadsIt() {
        assertEquals(listOf("si"), complete("avvio sì").candidates)
        assertEquals(listOf("giu"), complete("vpn giù").candidates)
    }

    @Test
    fun tema_space_offersTheThemeNames() {
        assertEquals(listOf("verde", "ambra", "mono"), complete("tema ").candidates)
        assertEquals("tema ", complete("tema ").text)
    }

    @Test
    fun tema_prefix_filtersAndGhostsTheName() {
        val result = complete("tema a")
        assertEquals(listOf("ambra"), result.candidates)
        assertEquals("tema ambra", result.text)
        assertEquals(emptyList<String>(), complete("tema zz").candidates)
        assertEquals(emptyList<String>(), complete("tema ambra ").candidates)
    }

    @Test
    fun avvioAndPrivato_offerTheirChoices() {
        assertEquals(listOf("si", "no"), complete("avvio ").candidates)
        assertEquals(listOf("apri", "chiudi"), complete("privato ").candidates)
        assertEquals("privato apri", complete("privato a").text)
    }

    @Test
    fun vpn_space_offersSuGiuNord() {
        assertEquals(listOf("su", "giu", "nord"), complete("vpn ").candidates)
        assertEquals(listOf("su"), complete("vpn s").candidates)
    }

    @Test
    fun profilo_twoLevels_lavoroThenPausaOrRiprendi() {
        assertEquals(listOf("lavoro"), complete("profilo ").candidates)
        assertEquals(listOf("pausa", "riprendi"), complete("profilo lavoro ").candidates)
        val result = complete("profilo lavoro p")
        assertEquals(listOf("pausa"), result.candidates)
        assertEquals("profilo lavoro pausa", result.text)
        assertEquals(emptyList<String>(), complete("profilo lavoro pausa ").candidates)
    }

    @Test
    fun sfondo_space_offersBloccoRipristina_andConfermaAfterBlocco() {
        assertEquals(listOf("blocco", "ripristina"), complete("sfondo ").candidates)
        assertEquals(listOf("conferma"), complete("sfondo blocco ").candidates)
        assertEquals(emptyList<String>(), complete("sfondo ripristina ").candidates)
    }

    @Test
    fun replaceWord_secondLevel_keepsTheFirstLevel() {
        assertEquals("profilo lavoro pausa", Completer.replaceWord("profilo lavoro pa", "pausa"))
        assertEquals("profilo lavoro ", Completer.replaceWord("profilo ", "lavoro"))
        assertEquals("sfondo blocco conferma", Completer.replaceWord("sfondo blocco ", "conferma"))
    }

    @Test
    fun replaceWord_dynamicAndChoiceValues_leaveNoTrailingSpace() {
        assertEquals("tema ambra", Completer.replaceWord("tema a", "ambra"))
        assertEquals("avvio si", Completer.replaceWord("avvio ", "si"))
        assertEquals("vpn su", Completer.replaceWord("vpn ", "su"))
    }
}
