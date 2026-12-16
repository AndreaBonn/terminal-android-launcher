package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMatcherTest {

    private fun app(label: String, pkg: String, profile: ProfileKind = ProfileKind.MAIN) =
        AppEntry(label = label, packageName = pkg, activityName = "$pkg.Main", userSerial = profile.ordinal.toLong(), profile = profile)

    private val chrome = app("Chrome", "com.android.chrome")
    private val chromeWork = app("Chrome", "com.android.chrome", ProfileKind.WORK)
    private val calculator = app("Calcolatrice", "com.google.android.calculator")
    private val calcio = app("Calcio Live", "it.calcio.live")
    private val caffe = app("Caffè", "it.bar.caffe")
    private val phone = app("Telefono", "com.android.dialer")
    private val maps = app("Google Maps", "com.google.android.apps.maps")
    private val catalog = listOf(chromeWork, chrome, calculator, calcio, caffe, phone, maps)

    private fun labels(query: String) = AppMatcher.match(query, catalog).map { it.entry }

    @Test
    fun match_exactLabel_returnsChromeFirstWithExactRank() {
        val result = AppMatcher.match("chrome", catalog)
        assertEquals(chrome, result.first().entry)
        assertEquals(MatchRank.EXACT, result.first().rank)
    }

    @Test
    fun match_sharedPrefix_returnsBothCandidates() {
        assertEquals(listOf(calcio, calculator), labels("calc"))
    }

    @Test
    fun match_typo_findsChromeByEditDistance() {
        assertEquals(chrome, labels("chorme").first())
        assertEquals(MatchRank.FUZZY, AppMatcher.match("chorme", catalog).first().rank)
    }

    @Test
    fun match_withoutAccent_findsAccentedLabelExactly() {
        val result = AppMatcher.match("caffe", catalog)
        assertEquals(caffe, result.first().entry)
        assertEquals(MatchRank.EXACT, result.first().rank)
    }

    @Test
    fun match_packageWord_findsPhoneByDialer() {
        assertEquals(listOf(phone), labels("dialer"))
    }

    @Test
    fun match_noMatch_returnsEmpty() {
        assertTrue(labels("xyz").isEmpty())
    }

    @Test
    fun match_sameLabelOnTwoProfiles_putsMainProfileFirst() {
        assertEquals(listOf(chrome, chromeWork), labels("chrome").take(2))
    }

    @Test
    fun match_wordPrefix_findsMapsBeforeSubsequence() {
        val result = AppMatcher.match("maps", catalog)
        assertEquals(maps, result.first().entry)
        assertEquals(MatchRank.WORD_PREFIX, result.first().rank)
    }

    @Test
    fun match_spacesInQuery_areIgnored() {
        assertEquals(maps, labels("google maps").first())
    }

    @Test
    fun match_subsequence_ranksBelowPrefix() {
        val result = AppMatcher.match("tlf", catalog)
        assertEquals(listOf(phone), result.map { it.entry })
        assertEquals(MatchRank.SUBSEQUENCE, result.first().rank)
    }

    @Test
    fun match_blankQuery_returnsEmpty() {
        assertTrue(labels("  ").isEmpty())
    }
}
