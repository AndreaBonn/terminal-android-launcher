package com.github.terminallauncher.core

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
        assertTrue(page(null).contains("aiuto sistema"))
    }

    @Test
    fun licensesHelp_citesTheFontLicense() {
        val text = page("licenze")
        assertTrue(text.contains("JetBrains Mono"))
        assertTrue(text.contains("SIL Open Font License"))
    }

    @Test
    fun shortcutHelp_explainsUsageAndLimits() {
        val text = page("sc")
        assertTrue(text.contains("sc <app> <numero|nome>"))
        assertTrue(text.contains("https://wa.me/"))
    }

    @Test
    fun unknownTopic_hasNoPage() {
        assertNull(HelpTexts.page("cucina"))
    }

    @Test
    fun generalHelp_showsTheEnglishSynonymsNextToTheCommands() {
        val lines = HelpTexts.GENERAL
        listOf("pulisci (clear)", "cronologia (history)", "app (ls)").forEach { entry ->
            assertTrue("missing $entry", lines.any { it.trimStart().startsWith(entry) })
        }
    }
}
