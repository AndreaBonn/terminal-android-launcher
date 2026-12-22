package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SysInfoTest {
    @Test fun formatsFacts() {
        val facts = SystemFacts("Google", "Pixel 8 Pro", "17", 37, null, 44_236_840_960, 128_000_000_000, 273_120_000)
        assertEquals(listOf("modello   Google Pixel 8 Pro", "android   17 (API 37)", "batteria  n/d", "spazio    44,2 GB liberi su 128 GB", "acceso da 3 g 3 h 52 min"), formatSystemFacts(facts))
        assertEquals("modello   Google Pixel 8 Pro", formatSystemFacts(facts.copy(model = "Google Pixel 8 Pro")).first())
    }

    private val base = SystemFacts("Google", "Pixel 8 Pro", "17", 37, null, 1, 1, 0)

    @Test fun format_shortUptime_dropsLeadingZeroUnits() {
        assertEquals("acceso da 27 min", formatSystemFacts(base.copy(uptimeMillis = 27 * 60_000L)).last())
        assertEquals("acceso da 2 h 5 min", formatSystemFacts(base.copy(uptimeMillis = 125 * 60_000L)).last())
        assertEquals("acceso da 1 g 0 h 3 min", formatSystemFacts(base.copy(uptimeMillis = (1440 + 3) * 60_000L)).last())
    }

    @Test fun format_lowercaseOrBlankManufacturer_isNormalized() {
        assertEquals("modello   Samsung SM-S918B", formatSystemFacts(base.copy(manufacturer = "samsung", model = "SM-S918B")).first())
        assertEquals("modello   SM-S918B", formatSystemFacts(base.copy(manufacturer = " ", model = "SM-S918B")).first())
    }
}
