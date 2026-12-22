package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AppFilterTest {
    private fun app(label: String, pkg: String = "com.example.${label.lowercase().filter(Char::isLetter)}") =
        AppEntry(label, pkg, "Main", 0)

    private val installed = listOf(
        app("Calendario"), app("Chrome", "com.android.chrome"), app("Calcolatrice"), app("Caffè"),
        app("Chrome [lavoro]", "com.android.chrome"), app("Calcio Live"), app("Impostazioni", "com.android.settings"),
        app("Maps", "com.google.android.apps.maps"), app("Gmail", "com.google.android.gm"),
    )

    private fun labels(filter: String) = AppFilter.filter(installed, filter).map { it.label }

    @Test
    fun filter_substringOfLabel_listsMatchesAlphabetically() {
        assertEquals(listOf("Calcio Live", "Calcolatrice", "Calendario"), labels("cal"))
    }

    @Test
    fun filter_isCaseInsensitiveAndKeepsProfileMarks() {
        assertEquals(listOf("Chrome", "Chrome [lavoro]"), labels("CHR"))
    }

    @Test
    fun filter_ignoresAccentsOnBothSides() {
        assertEquals(listOf("Caffè"), labels("caffe"))
        assertEquals(listOf("Caffè"), labels("CAFFÈ"))
    }

    @Test
    fun filter_matchesThePackageName() {
        assertEquals(listOf("Gmail", "Maps"), labels("com.google"))
    }

    @Test
    fun filter_containsAnywhereNotOnlyAtTheStart() {
        assertEquals(listOf("Impostazioni"), labels("stazio"))
    }

    @Test
    fun filter_noMatch_isEmpty() {
        assertEquals(emptyList<String>(), labels("zzz"))
    }

    @Test
    fun filter_onlySeparators_matchesNothingInsteadOfEverything() {
        assertEquals(emptyList<String>(), labels("--"))
    }
}
