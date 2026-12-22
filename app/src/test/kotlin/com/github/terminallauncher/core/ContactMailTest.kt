package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMailTest {
    private val kasia = Contact(1, "Kasia", listOf("333 111 2222", "02 5555"), emails = listOf("kasia@example.com"))
    private val karim = Contact(2, "Karim", listOf("333 333 4444"))
    private val luca = Contact(3, "Luca Rossi", emptyList(), emails = listOf("luca@work.it", "l.rossi@home.it"))
    private val calls = mutableListOf<String>()
    private val opened = mutableListOf<String>()
    private var state = ContactsState.GRANTED
    private var contacts = listOf(kasia, karim, luca)
    private var installed = listOf(app("Gmail", "com.google.android.gm"), app("Slack", "com.Slack"))

    private val directory = object : ContactDirectory {
        override fun state() = state
        override fun contacts() = if (state == ContactsState.GRANTED) contacts else emptyList()
    }
    private val actions = object : ContactActions {
        override fun dial(number: String) = calls.add("dial:$number")
        override fun composeSms(number: String) = calls.add("sms:$number")
        override fun defaultSmsPackage(): String? = null
        override fun openChat(app: MessagingApp, row: DataRow) = calls.add("chat:${app.word}:${row.id}")
        override fun composeEmail(app: MailApp, address: String) = calls.add("mail:${app.word}:$address")
    }
    private val dispatcher get() = Dispatcher({ installed }, Services(
        opener = { opened.add(it.label); TerminalLine("→ ${it.label}") }, profiles = NoProfiles, system = NoSystem,
        settings = MemorySettings(), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
        widgets = NoWidgets.controller(), vpn = { false }, contacts = directory, contactActions = actions,
    ))

    private fun app(label: String, pkg: String) = AppEntry(label, pkg, "$pkg.Main", 0)
    private fun reply(line: String) = dispatcher.handle(line, emptyList())
    private fun run(line: String) = reply(line).lines.map { it.text }
    private fun complete(line: String) = Completer.complete(line, emptyList(), emptyList(), contacts)

    @Test fun parse_theNewWordsKeepTheRestOfTheLine() {
        assertEquals(Command.Reach(ContactKind.WHO, "kasia"), CommandParser.parse("chi kasia"))
        assertEquals(Command.Reach(ContactKind.GMAIL, "kasia 2"), CommandParser.parse("GMAIL kasia 2"))
        assertEquals(Command.Reach(ContactKind.WEBEX, null), CommandParser.parse("webex"))
    }

    @Test fun who_oneContact_printsNameNumbersAndEmail() {
        assertEquals(listOf("Kasia", "  tel    333 111 2222", "  tel    02 5555", "  email  kasia@example.com"), run("chi kasia"))
    }

    @Test fun who_contactWithoutNumbersOrEmails_saysSo() {
        contacts = listOf(Contact(9, "Zeno", emptyList()))
        assertEquals(listOf("Zeno", "  nessun numero né email"), run("chi zeno"))
    }

    @Test fun who_severalMatches_listsOnlyTheNames() {
        assertEquals(listOf("più contatti corrispondono a \"ka\":", "  Kasia", "  Karim"), run("chi ka"))
    }

    @Test fun who_noMatchOrOneLetter_isAnError() {
        assertEquals(listOf("nessun contatto: zeno"), run("chi zeno"))
        assertEquals(LineKind.ERROR, reply("chi k").lines.single().kind)
        assertEquals(LineKind.ERROR, reply("chi").lines.single().kind)
    }

    @Test fun who_withoutThePermission_asksForItAndPrintsWhenGranted() {
        state = ContactsState.DENIED
        val effect = reply("chi kasia").effect as UiEffect.SystemRequest
        state = ContactsState.GRANTED
        assertEquals("Kasia", effect.onResult(true).lines.first().text)
    }

    @Test fun who_aNumberIsNotAName() {
        assertEquals(listOf("nessun contatto: 333 111 2222"), run("chi 333 111 2222"))
    }

    @Test fun mail_oneAddress_composesIt() {
        assertEquals(listOf("Gmail: Kasia kasia@example.com"), run("gmail kasia"))
        assertEquals(listOf("mail:gmail:kasia@example.com"), calls)
    }

    @Test fun mail_contactWithoutEmail_saysSoAndSendsNothing() {
        assertEquals(listOf("Karim non ha email"), run("gmail karim"))
        assertTrue(calls.isEmpty())
    }

    @Test fun mail_severalAddresses_listThemAndTheIndexPicksOne() {
        val listing = run("gmail luca")
        assertEquals("Luca Rossi ha 2 email: tocca una riga, poi premi Invio o scrivi gmail luca rossi <n>", listing[0])
        assertEquals(listOf("  1  luca@work.it", "  2  l.rossi@home.it"), listing.drop(1))
        assertTrue(calls.isEmpty())
        run("gmail luca rossi 2")
        assertEquals(listOf("mail:gmail:l.rossi@home.it"), calls)
        assertEquals(LineKind.ERROR, reply("gmail luca rossi 3").lines.single().kind)
        assertEquals(listOf("mail:gmail:l.rossi@home.it"), calls)
    }

    @Test fun mail_severalAddresses_rowsCarryTheNumberedCommandAndWaitInThePrompt() {
        val rows = reply("gmail luca").lines
        assertEquals(null, rows[0].action)
        assertEquals(LineAction("gmail luca rossi 1", false, "scrivi a luca@work.it"), rows[1].action)
        assertEquals(LineAction("gmail luca rossi 2", false, "scrivi a l.rossi@home.it"), rows[2].action)
    }

    @Test fun mail_appNotInstalled_saysSo_andOtherAppsUseTheirOwnPackage() {
        assertEquals(listOf("Outlook non è installata"), run("outlook kasia"))
        installed = listOf(app("Proton Mail", "ch.protonmail.android"), app("Outlook", "com.microsoft.office.outlook"))
        run("protonmail kasia")
        run("outlook kasia")
        assertEquals(listOf("mail:protonmail:kasia@example.com", "mail:outlook:kasia@example.com"), calls)
    }

    @Test fun mail_withoutArgument_opensTheApp() {
        assertEquals(listOf("→ Gmail"), run("gmail"))
        assertEquals(listOf("Proton Mail non è installata"), run("protonmail"))
        assertEquals(listOf("Gmail"), opened)
        assertTrue(calls.isEmpty())
    }

    @Test fun mail_ambiguousOrUnknownName_actsOnNone() {
        assertEquals(listOf("nessun contatto: zeno"), run("gmail zeno"))
        assertTrue(calls.isEmpty())
    }

    @Test fun work_withAName_explainsAndOpensTheApp_withoutTheContactsPermission() {
        state = ContactsState.DENIED
        assertEquals(listOf("slack non apre chat per nome: apro l'app", "→ Slack"), run("slack kasia"))
        assertEquals(listOf("Slack"), opened)
        assertTrue(calls.isEmpty())
    }

    @Test fun work_notInstalled_isAnErrorAndWithoutArgumentOpensTheApp() {
        assertEquals(listOf("Webex non è installata"), run("webex kasia"))
        assertEquals(listOf("Webex non è installata"), run("webex"))
        run("slack")
        assertEquals(listOf("Slack"), opened)
    }

    @Test fun contacts_fromRows_keepEachEmailOnce() {
        val rows = listOf(
            RawContactRow(1, "Kasia", 1, Contacts.EMAIL_MIMETYPE, "kasia@example.com"),
            RawContactRow(1, "Kasia", 2, Contacts.EMAIL_MIMETYPE, " kasia@example.com "),
            RawContactRow(1, "Kasia", 3, Contacts.EMAIL_MIMETYPE, null),
            RawContactRow(1, "Kasia", 4, Contacts.EMAIL_MIMETYPE, "  "),
            RawContactRow(1, "Kasia", 5, Contacts.EMAIL_MIMETYPE, "k@work.it"),
            RawContactRow(1, "Kasia", 6, Contacts.PHONE_MIMETYPE, "111"),
        )
        val built = Contacts.from(rows).single()
        assertEquals(listOf("kasia@example.com", "k@work.it"), built.emails)
        assertEquals(listOf("111"), built.phones)
        assertTrue(Contacts.EMAIL_MIMETYPE in Contacts.MIMETYPES)
    }

    @Test fun completion_whoProposesEveryone_mailOnlyWhoHasAnAddress_workNobody() {
        assertEquals(listOf("Kasia", "Karim"), complete("chi ka").candidates)
        assertEquals(listOf("Kasia"), complete("gmail ka").candidates)
        assertEquals("gmail Kasia", complete("gmail ka").text)
        assertTrue(complete("slack ka").candidates.isEmpty())
        assertEquals("gmail Kasia", Completer.replaceWord("gmail ka", "Kasia"))
        assertEquals(listOf("chiama", "chi"), complete("chi").candidates)
    }

    @Test fun fallback_aWeakMatchNeverOpensAnotherApp_aStrongOneDoes() {
        installed = listOf(app("Clock", "com.google.android.deskclock"))
        assertEquals(listOf("Slack non è installata"), run("slack kasia"))
        assertEquals(listOf("Slack non è installata"), run("slack"))
        assertEquals(listOf("Proton Mail non è installata"), run("protonmail"))
        assertTrue(opened.isEmpty())
        installed = listOf(app("Clock", "com.google.android.deskclock"), app("Slack Beta", "com.slack.beta"))
        assertEquals(listOf("slack non apre chat per nome: apro l'app", "→ Slack Beta"), run("slack kasia"))
        assertEquals(listOf("Slack Beta"), opened)
    }

    @Test fun contacts_fromRows_dropAddressesThatAreNotOneMailbox() {
        val bad = listOf("a@x.it,b@y.it", "a@x.it;b@y.it", "Kasia <a@x.it>", "a b@x.it", "no-at", "@x.it", "a@", "a@b@c.it")
        val rows = (bad + "ok+tag@x.it").mapIndexed { i, v -> RawContactRow(1, "Kasia", i.toLong(), Contacts.EMAIL_MIMETYPE, v) }
        assertEquals(listOf("ok+tag@x.it"), Contacts.from(rows).single().emails)
    }

    @Test fun fallback_severalStrongMatches_listTheNeighboursInsteadOfSayingNotInstalled() {
        installed = listOf(app("Slack Beta", "com.slack.beta"), app("Slack Work", "com.slack.work"))
        val lines = reply("slack kasia").lines
        assertEquals("più app corrispondono a \"slack\":", lines[0].text)
        assertEquals(listOf("  Slack Beta", "  Slack Work"), lines.drop(1).map { it.text })
        assertTrue(opened.isEmpty())
        assertEquals(listOf("più app corrispondono a \"slack\":", "  Slack Beta", "  Slack Work"), run("slack"))
    }
}
