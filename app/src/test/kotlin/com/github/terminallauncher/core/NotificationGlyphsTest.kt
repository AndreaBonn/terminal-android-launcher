package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** The glyph column of the band (Q14): what `display` draws against what `text` keeps for the terminal. */
class NotificationGlyphsTest {
    private fun fact(
        key: String = "k",
        pkg: String = "com.whatsapp",
        label: String = "WhatsApp",
        title: String = "Kasia",
        messages: Int = 1,
        number: Int = 0,
        summary: Boolean = false,
        category: String? = "msg",
        conversation: Boolean = true,
        time: Long = 1_000,
        allowlisted: Boolean = false,
    ) = NotificationFact(key, pkg, label, title, null, messages, number, summary, false, category, conversation, time, 0, allowlisted)

    private fun display(vararg facts: NotificationFact) = NotificationRows.build(facts.toList(), 40).map { it.display }

    @Test
    fun appWithAGlyph_showsItInsteadOfTheCode_butTextKeepsTheCode() {
        val row = NotificationRows.build(listOf(fact(messages = 2)), 40).single()
        assertEquals("wa Kasia (2)", row.text)
        assertEquals("\uF232  Kasia (2)", row.display)
    }

    @Test
    fun everyAppOfTheTable_getsItsGlyph() {
        val expected = mapOf(
            "com.whatsapp" to '\uF232', "com.whatsapp.w4b" to '\uF232',
            "org.telegram.messenger" to '\uF2C6', "org.telegram.messenger.web" to '\uF2C6',
            "com.Slack" to '\uF198', "com.google.android.gm" to '\uF1A0',
            "com.microsoft.office.outlook" to '\uED04', "com.google.android.apps.messaging" to '\uEF68',
        )
        expected.forEach { (pkg, glyph) ->
            assertEquals(pkg, listOf("$glyph  A"), display(fact(pkg = pkg, label = "X", title = "A")))
        }
    }

    @Test
    fun appsWithoutAGlyph_keepTheTwoLetterCode() {
        assertEquals(listOf("sg A"), display(fact(pkg = "org.thoughtcrime.securesms", label = "Signal", title = "A")))
        assertEquals(listOf("we A"), display(fact(pkg = "com.cisco.webex.meetings", label = "Webex", title = "A", allowlisted = true)))
        assertEquals(listOf("pr A"), display(fact(pkg = "ch.protonmail.android", label = "Proton Mail", title = "A", allowlisted = true)))
        assertEquals(listOf("pe A"), display(fact(pkg = "x.y", label = "Pèrsonal", title = "A")))
    }

    @Test
    fun missedCall_isPaddedToTheSameColumnAsTheOtherLabels() {
        val call = fact(pkg = "com.google.android.dialer", label = "Phone", title = "Mamma", category = "missed_call", conversation = false)
        assertEquals(listOf("⚠  Mamma"), display(call))
        assertEquals("⚠ Mamma", NotificationRows.build(listOf(call), 40).single().text)
    }

    @Test
    fun names_startOnTheSameColumnWhateverTheLabel() {
        val rows = NotificationRows.build(
            listOf(
                fact(key = "1", title = "Name", time = 5),
                fact(key = "2", pkg = "org.thoughtcrime.securesms", label = "Signal", title = "Name", time = 4),
                fact(key = "3", pkg = "com.google.android.dialer", label = "Phone", title = "Name", category = "missed_call", conversation = false, time = 3),
            ),
            40,
        )
        assertEquals(listOf(3, 3, 3), rows.map { it.display.indexOf("Name") })
    }

    @Test
    fun longName_isCutToTheSameWidthWithAGlyph() {
        val row = NotificationRows.build(listOf(fact(title = "a".repeat(60))), 20).single()
        assertEquals(20, row.display.length)
        assertEquals(row.text.length, row.display.length)
    }

    @Test
    fun summaryOnlyRow_showsTheGlyphAndTheCount() {
        val summary = fact(pkg = "com.google.android.gm", label = "Gmail", title = "3 messaggi", summary = true, number = 3, conversation = false, allowlisted = true)
        val row = NotificationRows.build(listOf(summary), 40).single()
        assertEquals("gm (3)", row.text)
        assertEquals("\uF1A0 (3)", row.display)
    }

    @Test
    fun overflowLine_hasNoGlyph() {
        val rows = NotificationRows.build(List(5) { fact(key = "k$it", title = "T$it", time = it.toLong()) }, 40)
        assertEquals("+1 altre", rows.last().display)
    }

    @Test
    fun missedCall_textUsesItsRealPrefixWidth_displayUsesTheColumn() {
        val call = fact(pkg = "com.google.android.dialer", label = "Phone", title = "Abcdefgh", category = "missed_call", conversation = false)
        val row = NotificationRows.build(listOf(call), 10).single()
        assertEquals("⚠ Abcdefgh", row.text)
        assertEquals("⚠  Abcdef…", row.display)
    }

    @Test
    fun titleWithAnotherAppsGlyph_losesIt() {
        val row = NotificationRows.build(listOf(fact(title = "Ka\uF232sia")), 40).single()
        assertEquals("wa Kasia", row.text)
        assertEquals("\uF232  Kasia", row.display)
    }
}
