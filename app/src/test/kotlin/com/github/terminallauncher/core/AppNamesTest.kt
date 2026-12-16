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
    }
}
