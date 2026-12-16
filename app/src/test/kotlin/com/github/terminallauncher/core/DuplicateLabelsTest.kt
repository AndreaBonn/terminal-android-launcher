package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicateLabelsTest {
    private fun app(label: String, pkg: String, profile: ProfileKind = ProfileKind.MAIN) =
        AppEntry(label, pkg, "$pkg.Main", profile.ordinal.toLong(), profile)

    @Test
    fun sameLabelSameProfile_getsPackageSuffix() {
        val result = disambiguateLabels(listOf(app("Contatti", "com.a.contacts"), app("Contatti", "com.b.contacts")))
        assertEquals(listOf("Contatti (com.a.contacts)", "Contatti (com.b.contacts)"), result.map { it.label })
    }

    @Test
    fun sameLabelOtherProfile_isLeftAlone() {
        val result = disambiguateLabels(listOf(app("Chrome", "c"), app("Chrome [lavoro]", "c", ProfileKind.WORK)))
        assertEquals(listOf("Chrome", "Chrome [lavoro]"), result.map { it.label })
    }

    @Test
    fun duplicatesBecomeOpenable_byTheirSuffixedLabel() {
        val apps = disambiguateLabels(listOf(app("Contatti", "com.a.contacts"), app("Contatti", "com.b.contacts")))
        val match = AppMatcher.match("Contatti (com.b.contacts)", apps)
        assertEquals("com.b.contacts", match.first { it.rank == MatchRank.EXACT }.entry.packageName)
        assertEquals(1, match.count { it.rank == MatchRank.EXACT })
    }
}
