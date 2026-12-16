package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AppNamesTest {
    @Test
    fun normalize_removesCaseAccentsAndSpaces() {
        assertEquals("caffeelatte", AppNames.normalize("Caffè e Latte"))
    }

    @Test
    fun words_splitsOnSeparatorsAndNormalizes() {
        assertEquals(listOf("com", "android", "dialer"), AppNames.words("com.android.dialer"))
        assertEquals(listOf("google", "maps"), AppNames.words("Google Maps"))
    }

    @Test
    fun editDistance_countsInsertionsDeletionsSubstitutions() {
        assertEquals(0, AppNames.editDistance("abc", "abc"))
        assertEquals(2, AppNames.editDistance("chorme", "chrome"))
        assertEquals(3, AppNames.editDistance("", "abc"))
        assertEquals(1, AppNames.editDistance("chrome", "chrme"))
        assertEquals(1, AppNames.editDistance("chrme", "chrome"))
        assertEquals(3, AppNames.editDistance("abc", ""))
    }
}

class NonLatinNamesTest {
    @Test
    fun normalize_keepsLettersOfEveryScript() {
        assertEquals("微信", AppNames.normalize("微 信"))
        assertEquals("كاميرا", AppNames.normalize("كاميرا"))
    }

    @Test
    fun match_nonLatinLabel_isFoundExactly() {
        val wechat = AppEntry("微信", "com.tencent.mm", "com.tencent.mm.Main", 0)
        assertEquals(MatchRank.EXACT, AppMatcher.match("微信", listOf(wechat)).single().rank)
    }
}
