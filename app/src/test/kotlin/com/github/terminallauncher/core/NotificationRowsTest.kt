package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRowsTest {
    private fun fact(
        key: String = "k",
        pkg: String = "com.whatsapp",
        label: String = "WhatsApp",
        title: String = "Kasia",
        conversationTitle: String? = null,
        messages: Int = 1,
        number: Int = 0,
        summary: Boolean = false,
        ongoing: Boolean = false,
        category: String? = "msg",
        conversation: Boolean = true,
        time: Long = 1_000,
        profile: Int = 0,
        allowlisted: Boolean = false,
    ) = NotificationFact(key, pkg, label, title, conversationTitle, messages, number, summary, ongoing, category, conversation, time, profile, allowlisted)

    private fun texts(vararg facts: NotificationFact, columns: Int = 40) =
        NotificationRows.build(facts.toList(), columns).map { it.text }

    @Test
    fun conversationWithTwoMessages_showsCount() {
        assertEquals(listOf("wa Kasia (2)"), texts(fact(messages = 2)))
    }

    @Test
    fun numberLargerThanTheMessagesInTheNotification_winsAsCount() {
        assertEquals(listOf("wa Luca (12)"), texts(fact(title = "Luca", messages = 1, number = 12)))
    }

    @Test
    fun singleMessage_hasNoCount() {
        assertEquals(listOf("wa Kasia"), texts(fact(messages = 1)))
    }

    @Test
    fun missedCall_usesWarningMarkEvenWhenNotAConversation() {
        val call = fact(pkg = "com.google.android.dialer", label = "Phone", title = "Mamma", category = "missed_call", conversation = false)
        assertEquals(listOf("⚠ Mamma"), texts(call))
    }

    @Test
    fun groupSummaryAndOngoingMusic_produceNoRow_whileTheConversationBesideThemDoes() {
        val summary = fact(key = "s", summary = true, title = "Summary")
        val music = fact(key = "m", pkg = "com.spotify.music", label = "Spotify", title = "Song", ongoing = true, conversation = false, category = "transport")
        assertEquals(listOf("wa Kasia"), texts(summary, music, fact(key = "c")))
    }

    @Test
    fun notificationThatIsNeitherConversationNorMissedCall_isLeftOut() {
        val other = fact(key = "o", pkg = "com.example", label = "Example", conversation = false, category = "email")
        assertEquals(emptyList<String>(), texts(other))
        assertEquals(listOf("ex Kasia"), texts(other.copy(isConversation = true)))
    }

    @Test
    fun knownAppsGetTheirTableLabel() {
        val rows = texts(
            fact(key = "1", pkg = "org.telegram.messenger", label = "Telegram", title = "A", time = 5),
            fact(key = "2", pkg = "org.thoughtcrime.securesms", label = "Signal", title = "B", time = 4),
            fact(key = "3", pkg = "com.google.android.apps.messaging", label = "Messaggi", title = "C", time = 3),
            fact(key = "4", pkg = "com.google.android.gm", label = "Gmail", title = "D", time = 2, category = "email"),
        )
        assertEquals(listOf("tg A", "sg B", "sm C", "gm D"), rows)
    }

    @Test
    fun unknownApp_usesTheFirstTwoAsciiLettersOfItsLabel() {
        assertEquals(listOf("sl Anna"), texts(fact(pkg = "com.Slack", label = "Slack", title = "Anna")))
        assertEquals(listOf("pe Anna"), texts(fact(pkg = "x.y", label = "Pèrsonal", title = "Anna")))
    }

    @Test
    fun sameConversationTwice_isOneRowWithTheSummedCount() {
        val rows = NotificationRows.build(listOf(fact(key = "a", messages = 2), fact(key = "b", messages = 1)), 40)
        assertEquals(listOf("wa Kasia (3)"), rows.map { it.text })
        assertEquals(listOf("a", "b"), rows.single().keys)
    }

    @Test
    fun rowKeys_listTheNewestNotificationFirst() {
        val rows = NotificationRows.build(listOf(fact(key = "old", time = 1), fact(key = "new", time = 9), fact(key = "mid", time = 5)), 40)
        assertEquals(listOf("new", "mid", "old"), rows.single().keys)
    }

    @Test
    fun rowDescription_spellsTheAppOutInsteadOfTheCode() {
        assertEquals("WhatsApp Kasia (2)", NotificationRows.build(listOf(fact(messages = 2)), 40).single().description)
        val call = fact(pkg = "com.google.android.dialer", label = "Phone", title = "Mamma", category = "missed_call", conversation = false)
        assertEquals("chiamata persa Mamma", NotificationRows.build(listOf(call), 40).single().description)
        assertEquals("+1 altre", NotificationRows.build(List(5) { fact(key = "k$it", title = "T$it", time = it.toLong()) }, 40).last().description)
    }

    @Test
    fun sameTitleInDifferentProfilesOrApps_staysApart() {
        val rows = texts(fact(key = "a"), fact(key = "b", profile = 10, time = 2), fact(key = "c", pkg = "org.telegram.messenger", label = "Telegram", time = 3))
        assertEquals(3, rows.size)
    }

    @Test
    fun conversationTitleWinsOverTheSenderTitle() {
        assertEquals(listOf("wa Famiglia"), texts(fact(title = "Zia: ciao", conversationTitle = "Famiglia")))
    }

    @Test
    fun mostRecentConversationComesFirst() {
        assertEquals(listOf("wa Nuova", "wa Vecchia"), texts(fact(key = "1", title = "Vecchia", time = 1), fact(key = "2", title = "Nuova", time = 9)))
    }

    @Test
    fun sixConversations_showFourRowsAndTheRemainder() {
        val facts = (1..6).map { fact(key = "k$it", title = "N$it", time = it.toLong()) }
        val rows = NotificationRows.build(facts, 40)
        assertEquals(listOf("wa N6", "wa N5", "wa N4", "wa N3", "+2 altre"), rows.map { it.text })
        assertEquals(emptyList<String>(), rows.last().keys)
    }

    @Test
    fun maxRowsLifted_listsEveryConversationWithItsKeys_andNoRemainder() {
        val facts = (1..6).map { fact(key = "k$it", title = "N$it", time = it.toLong()) }
        val rows = NotificationRows.build(facts, 40, maxRows = Int.MAX_VALUE)
        assertEquals(6, rows.size)
        assertEquals(listOf("k6", "k5", "k4", "k3", "k2", "k1"), rows.flatMap { it.keys })
    }

    @Test
    fun exactlyFourConversations_haveNoRemainderLine() {
        val facts = (1..4).map { fact(key = "k$it", title = "N$it", time = it.toLong()) }
        assertEquals(4, NotificationRows.build(facts, 40).size)
    }

    @Test
    fun longName_isCutToTheColumnsWithAnEllipsis_keepingLabelAndCount() {
        val name = "a".repeat(60)
        val line = texts(fact(title = name, messages = 2), columns = 30).single()
        assertEquals(30, line.length)
        assertTrue(line, line.startsWith("wa a") && line.endsWith("… (2)"))
    }

    @Test
    fun nameThatFitsExactly_isNotCut() {
        val line = texts(fact(title = "b".repeat(27)), columns = 30).single()
        assertEquals("wa " + "b".repeat(27), line)
    }

    @Test
    fun blankTitle_becomesUnknown_andEmojiAreDropped() {
        assertEquals(listOf("wa sconosciuto"), texts(fact(title = "  ")))
        assertEquals(listOf("wa Kasia"), texts(fact(title = "Kasia 😀")))
    }

    @Test
    fun invisibleAndJoinedEmojiParts_areDropped() {
        assertEquals(listOf("wa sconosciuto"), texts(fact(title = "\u2764\uFE0F")))
        assertEquals(listOf("wa Kasia"), texts(fact(title = "Kasia \uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67")))
        assertEquals(listOf("wa 1"), texts(fact(title = "1\uFE0F\u20E3")))
    }

    @Test
    fun numbersOfNotificationsInTheSameConversation_areSummed() {
        val rows = texts(fact(key = "a", number = 5), fact(key = "b", number = 3, messages = 1))
        assertEquals(listOf("wa Kasia (8)"), rows)
    }

    @Test
    fun rowKeepsTheKeysOfItsNotifications() {
        assertEquals(listOf("zz"), NotificationRows.build(listOf(fact(key = "zz")), 40).single().keys)
    }

    @Test
    fun noFacts_noRows() {
        assertEquals(emptyList<NotificationRow>(), NotificationRows.build(emptyList(), 40))
    }

    private val gmail = fact(key = "g1", pkg = "com.google.android.gm", label = "Gmail", title = "Luca", category = "email", conversation = false, allowlisted = true)

    @Test
    fun allowlistedMail_isShownEvenWhenItIsNoConversation() {
        assertEquals(listOf("gm Luca"), texts(gmail))
    }

    @Test
    fun twoMailsFromTheSameSender_areOneRowWithTheCount() {
        val rows = NotificationRows.build(listOf(gmail, gmail.copy(key = "g2", postTime = 2_000)), 40)
        assertEquals(listOf("gm Luca (2)"), rows.map { it.text })
        assertEquals(listOf("g2", "g1"), rows.single().keys)
    }

    @Test
    fun summaryAlone_isOneRowWithItsNumber_andTheSummaryTitleInTheDescription() {
        val summary = fact(
            key = "o", pkg = "com.microsoft.office.outlook", label = "Outlook", title = "3 nuovi messaggi",
            number = 3, summary = true, category = "email", conversation = false, allowlisted = true,
        )
        val row = NotificationRows.build(listOf(summary), 40).single()
        assertEquals("ou (3)", row.text)
        assertEquals("Outlook 3 nuovi messaggi (3)", row.description)
        assertEquals(listOf("o"), row.keys)
    }

    @Test
    fun summaryAloneWithoutANumber_isAnOrphanAndAddsNoRow_whileOneWithANumberDoes() {
        val orphan = gmail.copy(key = "s", title = "", number = 0, isGroupSummary = true)
        assertEquals(emptyList<String>(), texts(orphan))
        assertEquals(listOf("gm (2)"), texts(orphan.copy(number = 2)))
    }

    @Test
    fun summaryBesideItsMessages_addsNoRow() {
        val summary = gmail.copy(key = "s", title = "2 nuovi", number = 2, isGroupSummary = true)
        val rows = texts(summary, gmail, gmail.copy(key = "g2", title = "Anna", postTime = 5_000))
        assertEquals(listOf("gm Anna", "gm Luca"), rows)
    }

    @Test
    fun otherAppThatIsNoConversation_staysOut_whileTheAllowlistedOneBesideItShows() {
        val other = fact(key = "o", pkg = "com.example", label = "Example", title = "Promo", category = "promo", conversation = false)
        assertEquals(listOf("gm Luca"), texts(other, gmail))
    }

    @Test
    fun defaultSmsApp_showsAsAllowlisted() {
        val sms = fact(key = "s", pkg = "com.example.sms", label = "Messaggi", title = "3331234567", category = "msg", conversation = false, allowlisted = true)
        assertEquals(listOf("me 3331234567"), texts(sms))
        assertEquals(emptyList<String>(), texts(sms.copy(isAllowlisted = false)))
    }

    @Test
    fun ongoingAllowlistedNotification_isStillLeftOut() {
        assertEquals(emptyList<String>(), texts(gmail.copy(isOngoing = true)))
    }

    @Test
    fun allowlistTable_hasTheAppsOfQ15() {
        val expected = listOf(
            "com.whatsapp", "org.telegram.messenger", "org.thoughtcrime.securesms", "com.google.android.gm",
            "ch.protonmail.android", "com.microsoft.office.outlook", "com.Slack", "com.cisco.webex.meetings",
        )
        expected.forEach { assertTrue(it, NotificationRows.isAllowlisted(it, defaultSmsPackage = null)) }
        assertTrue(NotificationRows.isAllowlisted("com.example.sms", defaultSmsPackage = "com.example.sms"))
        assertEquals(false, NotificationRows.isAllowlisted("com.example", defaultSmsPackage = "com.example.sms"))
    }
}
