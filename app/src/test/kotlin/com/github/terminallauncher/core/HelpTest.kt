package com.github.terminallauncher.core

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpTest {
    private fun page(topic: String?) = HelpTexts.page(topic)!!.joinToString("\n")

    @Test
    fun systemHelp_namesWhatStaysWithTheSystem() {
        val text = page("sistema")
        listOf("tendina", "recenti", "blocco schermo", "impostazioni home").forEach {
            assertTrue("missing $it", text.contains(it))
        }
    }

    @Test
    fun generalHelp_pointsToSystemHelp() {
        assertTrue(page(null).contains("aiuto sistema"))
    }

    @Test
    fun unknownTopic_hasNoPage() {
        assertNull(HelpTexts.page("cucina"))
    }
}
