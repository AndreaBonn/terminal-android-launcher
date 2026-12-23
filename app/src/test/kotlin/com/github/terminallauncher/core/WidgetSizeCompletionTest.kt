package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSizeCompletionTest {
    private val sizedProviders = listOf(
        WidgetProvider("Orologio", "com.c/.W", 100, "Clock", "2x2", SizeLimits(CellSpan(2, 2), 40, 40, 110, 110, ResizeMode.BOTH, 1f)),
        WidgetProvider("Meteo", "com.g/.W", 100, "Google", "4x1", SizeLimits(CellSpan(4, 1), 0, 0, 0, 0, ResizeMode.NONE, 1f)),
    )
    private val sizedSources = CompletionSources(
        widgetProviders = sizedProviders,
        widgetSlots = listOf(WidgetSlot(1, "com.c/.W", 100), WidgetSlot(2, "com.g/.W", 100), WidgetSlot(3, "gone.app/.W", 100, CellSpan(3, 2))),
    )

    @Test
    fun complete_widgetResizeNumber_offersTheSizesOfThatWidget() {
        val clock = Completer.complete("widget dimensione 1 ", sizedSources)
        assertEquals(listOf("2x2", "1x1", "1x2", "2x1"), clock.candidates.take(4))
        assertEquals(listOf("4x1"), Completer.complete("widget dimensione 2 ", sizedSources).candidates)
        assertEquals(listOf("3x2"), Completer.complete("widget dimensione 3 ", sizedSources).candidates)
        assertEquals(emptyList<String>(), Completer.complete("widget dimensione 9 ", sizedSources).candidates)
    }

    @Test
    fun complete_widgetResizeNumberWithPrefix_filtersAndFillsTheOnlyMatch() {
        val one = Completer.complete("widget dimensione 1 1", sizedSources)
        assertEquals(listOf("1x1", "1x2"), one.candidates)
        assertEquals("widget dimensione 1 1", one.text)
        val single = Completer.complete("widget dimensione 2 4", sizedSources)
        assertEquals(listOf("4x1"), single.candidates)
        assertEquals("widget dimensione 2 4x1", single.text)
    }

    @Test
    fun complete_widgetAddNumber_offersTheSizesOfTheCatalogEntry() {
        // Catalog order: Orologio (Clock) is 1, Meteo (Google) is 2
        assertEquals("2x2", Completer.complete("widget aggiungi 1 ", sizedSources).candidates.first())
        assertEquals(listOf("4x1"), Completer.complete("widget aggiungi 2 ", sizedSources).candidates)
        assertEquals(emptyList<String>(), Completer.complete("widget aggiungi 7 ", sizedSources).candidates)
    }

    @Test
    fun complete_widgetAddName_stillSearchesTheCatalogNotTheSizes() {
        assertEquals(listOf("Orologio"), Completer.complete("widget aggiungi orol", sizedSources).candidates)
    }

    @Test
    fun complete_widgetResizeSpace_stillOffersTheSlots() {
        assertEquals(3, Completer.complete("widget dimensione ", sizedSources).candidates.size)
    }

    @Test
    fun replaceWord_widgetSizeChip_keepsTheNumberAndPutsTheSize() {
        assertEquals("widget dimensione 1 4x2", Completer.replaceWord("widget dimensione 1 4", "4x2"))
        assertEquals("widget aggiungi 3 2x2", Completer.replaceWord("widget aggiungi 3 ", "2x2"))
    }
}
