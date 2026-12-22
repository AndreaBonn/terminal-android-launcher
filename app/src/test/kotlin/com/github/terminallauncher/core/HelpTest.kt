package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpTest {
    private fun page(topic: String?) = HelpTexts.page(topic)!!.joinToString("\n")

    @Test
    fun systemHelp_namesWhatStaysWithTheSystem() {
        val text = page("sistema")
        listOf("tendina", "recenti", "blocco schermo", "impostazioni home", "impostazioni rapide", "gesti").forEach {
            assertTrue("missing $it", text.contains(it))
        }
    }

    @Test
    fun generalHelp_pointsToSystemHelp() {
        assertTrue(page(null).contains("help sistema"))
    }

    @Test
    fun licensesHelp_citesTheFontLicense() {
        val text = page("licenze")
        assertTrue(text.contains("JetBrains Mono"))
        assertTrue(text.contains("SIL Open Font License"))
    }

    @Test
    fun licensesHelp_citesTheIconSetAndItsLicense() {
        val text = page("licenze")
        assertTrue(text.contains("Font Awesome 6.5.1"))
        assertTrue(text.contains("CC BY 4.0"))
        assertTrue(text.contains("NERD_FONTS_ICONS.txt"))
    }

    @Test
    fun shortcutHelp_explainsUsageAndLimits() {
        val text = page("sc")
        assertTrue(text.contains("sc <app> <numero|nome>"))
        assertTrue(text.contains("https://wa.me/"))
    }

    @Test
    fun clockHelpLines_areAsShortAsTheirNeighbours() {
        HelpTexts.GENERAL.filter { it.trimStart().startsWith("timer") || it.trimStart().startsWith("sveglia") }
            .also { assertEquals(2, it.size) }
            .forEach { assertTrue("${it.length}: $it", it.length <= 55) }
    }

    @Test
    fun unknownTopic_hasNoPage() {
        assertNull(HelpTexts.page("cucina"))
    }

    @Test
    fun generalHelp_showsTheEnglishSynonymsOnTheLineOfTheirCommand() {
        val lines = HelpTexts.GENERAL.map { it.trim() }
        mapOf("pulisci" to "(clear)", "cronologia" to "(history)", "app" to "(ls)", "aiuto" to "(help)").forEach { (command, synonym) ->
            assertTrue("missing $synonym", lines.any { it.startsWith("$command ") && it.contains(synonym) })
        }
    }
}
