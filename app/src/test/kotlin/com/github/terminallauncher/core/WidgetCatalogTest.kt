package com.github.terminallauncher.core

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class WidgetCatalogTest {
    private fun provider(label: String, app: String, cells: String, component: String = "$app/$label.$cells") =
        WidgetProvider(label = label, component = component, heightDp = 100, appLabel = app, cells = cells)

    private val sample = listOf(
        provider("Orologio", "Orologio", "2x2"),
        provider("Ricerca", "Google", "4x1"),
        provider("Meteo", "Google", "2x2"),
        provider("Ricerca", "Google", "2x1"),
        provider("Calendario", "Agenda", "4x2"),
    )

    @Test
    fun entries_sortedByAppThenLabelThenSizeAndNumberedFromOne() {
        val entries = WidgetCatalog(sample).entries

        assertEquals(
            listOf("Agenda/Calendario", "Google/Meteo", "Google/Ricerca 2x1", "Google/Ricerca 4x1", "Orologio/Orologio"),
            entries.map { "${it.provider.appLabel}/${it.name}" },
        )
        assertEquals(listOf(1, 2, 3, 4, 5), entries.map { it.number })
    }

    @Test
    fun name_sameLabelInSameApp_isToldApartBySizeNeverByComponent() {
        val names = WidgetCatalog(sample).entries.filter { it.provider.label == "Ricerca" }.map { it.name }

        assertEquals(listOf("Ricerca 2x1", "Ricerca 4x1"), names)
    }

    @Test
    fun name_labelEqualToAnotherAppsLabel_showsNoSize() {
        val catalog = WidgetCatalog(
            listOf(provider("Orologio", "Orologio", "2x2"), provider("Orologio", "Sveglia", "4x1")),
        )

        assertEquals(listOf("Orologio", "Orologio"), catalog.entries.map { it.name })
    }

    @Test
    fun groups_oneForEachApp_withNumbersContinuingAcrossGroups() {
        val groups = WidgetCatalog(sample).groups()

        assertEquals(listOf("Agenda", "Google", "Orologio"), groups.map { it.appLabel })
        assertEquals(listOf(listOf(1), listOf(2, 3, 4), listOf(5)), groups.map { group -> group.entries.map { it.number } })
    }

    @Test
    fun byNumber_returnsTheEntryAtThatPositionOfTheFullList() {
        assertEquals("Ricerca 4x1", WidgetCatalog(sample).byNumber(4)?.name)
    }

    @Test
    fun byNumber_outOfRange_isNull() {
        val catalog = WidgetCatalog(sample)

        assertNull(catalog.byNumber(0))
        assertNull(catalog.byNumber(6))
        assertNull(catalog.byNumber(-1))
    }

    @Test
    fun byNumber_recomputedFromTheProvidersGiven() {
        val smaller = WidgetCatalog(sample.filterNot { it.label == "Calendario" })

        assertEquals("Meteo", smaller.byNumber(1)?.name)
    }

    @Test
    fun search_keepsTheNumbersOfTheFullList() {
        val found = WidgetCatalog(sample).search("ricerca")

        assertEquals(listOf(3, 4), found.map { it.number })
    }

    @Test
    fun search_isCaseAndAccentInsensitive() {
        val catalog = WidgetCatalog(listOf(provider("Caffè", "Bar", "2x2")))

        assertEquals(listOf("Caffè"), catalog.search("CAFFE").map { it.name })
    }

    @Test
    fun search_ranksExactThenPrefixThenWordPrefix() {
        val catalog = WidgetCatalog(
            listOf(
                provider("Mappa meteo", "A", "2x2"),
                provider("Meteorologia", "A", "2x2"),
                provider("Meteo", "A", "2x2"),
            ),
        )

        assertEquals(listOf("Meteo", "Meteorologia", "Mappa meteo"), catalog.search("meteo").map { it.name })
    }

    @Test
    fun search_noMatchOrBlankQuery_isEmpty() {
        val catalog = WidgetCatalog(sample)

        assertEquals(emptyList<Any>(), catalog.search("zzz"))
        assertEquals(emptyList<Any>(), catalog.search("  "))
    }

    @Test
    fun emptyProviders_giveEmptyCatalog() {
        val catalog = WidgetCatalog(emptyList())

        assertEquals(emptyList<Any>(), catalog.entries)
        assertEquals(emptyList<Any>(), catalog.groups())
        assertNull(catalog.byNumber(1))
    }

    @Test
    fun sizes_sortAsNumbers() {
        val entries = WidgetCatalog(listOf(provider("Nota", "Keep", "10x2"), provider("Nota", "Keep", "2x2"))).entries
        assertEquals(listOf("Nota 2x2", "Nota 10x2"), entries.map { it.name })
    }

    @Test
    fun fullName_addsTheAppUnlessItIsTheName() {
        val entries = WidgetCatalog(sample).entries
        assertEquals("Meteo (Google)", entries.first { it.name == "Meteo" }.fullName)
        assertEquals("Orologio", entries.first { it.name == "Orologio" }.fullName)
    }
}
