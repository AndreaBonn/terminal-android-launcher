package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactCommandTest {
    private val whatsappRow = DataRow(id = 90, mimetype = MessagingApp.WHATSAPP.mimetype)
    private val kasia = Contact(1, "Kasia", listOf("333 111 2222"), mapOf(MessagingApp.WHATSAPP to whatsappRow))
    private val karim = Contact(2, "Karim", listOf("333 333 4444", "02 5555"))
    private val luca = Contact(3, "Luca Rossi", listOf("333 555 6666", "06 7777"))
    private val calls = mutableListOf<String>()
    private var state = ContactsState.GRANTED
    private var contacts = listOf(kasia, karim, luca)
    private var installed = listOf(app("WhatsApp", "com.whatsapp"))
    private val opened = mutableListOf<String>()
    private var loaded = true
    private var loadedByNow: () -> Unit = {}
    private var smsPackage: String? = "com.android.messaging"

    private val directory = object : ContactDirectory {
        override fun state() = state
        override fun contacts() = if (state == ContactsState.GRANTED) contacts else emptyList()
        override fun isLoaded() = loaded
        override fun loadNow() = loadedByNow()
    }
    private val actions = object : ContactActions {
        override fun dial(number: String) = calls.add("dial:$number")
        override fun composeSms(number: String) = calls.add("sms:$number")
        override fun defaultSmsPackage() = smsPackage
        override fun openChat(app: MessagingApp, row: DataRow) = calls.add("chat:${app.word}:${row.id}")
    }
    private val dispatcher get() = Dispatcher({ installed }, Services(
        opener = { opened.add(it.label); TerminalLine("→ ${it.label}") }, profiles = NoProfiles, system = NoSystem,
        settings = MemorySettings(), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
        widgets = NoWidgets.controller(), vpn = { false }, contacts = directory, contactActions = actions,
    ))

    private fun app(label: String, pkg: String) = AppEntry(label, pkg, "$pkg.Main", 0)
    private fun reply(line: String) = dispatcher.handle(line, emptyList())
    private fun run(line: String) = reply(line).lines.map { it.text }

    @Test fun parse_contactWordsKeepTheRestOfTheLineAsArgument() {
        assertEquals(Command.Reach(ContactKind.CALL, "333 123 4567"), CommandParser.parse("chiama 333 123 4567"))
        assertEquals(Command.Reach(ContactKind.WHATSAPP, "kasia"), CommandParser.parse("WhatsApp kasia"))
        assertEquals(Command.Reach(ContactKind.SMS, null), CommandParser.parse("sms"))
        assertEquals(Command.Reach(ContactKind.SIGNAL, null), CommandParser.parse("signal"))
    }

    @Test fun isPhoneNumber_acceptsDigitsPlusBracketsAndDashes() {
        listOf("123", "+39 333 123 4567", "(02) 1234-567", "3331234567").forEach { assertTrue(it, Contacts.isPhoneNumber(it)) }
        listOf("12", "kasia", "333 abc", "", "+", "12 kasia 3").forEach { assertTrue(it, !Contacts.isPhoneNumber(it)) }
    }

    @Test fun matcher_ranksExactThenPrefixThenWordPrefix() {
        val all = listOf(Contact(1, "Ka", emptyList()), kasia, karim, luca, Contact(4, "Anna Rossi", emptyList()))
        assertEquals(listOf("Ka"), ContactMatcher.match("ka", all).map { it.name })
        assertEquals(listOf("Kasia", "Karim"), ContactMatcher.match("ka", all.drop(1)).map { it.name })
        assertEquals(listOf("Luca Rossi", "Anna Rossi"), ContactMatcher.match("ross", all).map { it.name })
        assertEquals(listOf("Kasia"), ContactMatcher.match("Kàsia", all).map { it.name })
        assertTrue(ContactMatcher.match("kazia", all).isEmpty())
        assertTrue(ContactMatcher.match("  ", all).isEmpty())
    }

    @Test fun call_withANumber_opensTheDialerWithoutThePermission() {
        state = ContactsState.DENIED
        assertEquals(listOf("chiama 333 123 4567"), run("chiama 333 123 4567"))
        assertEquals(listOf("dial:333 123 4567"), calls)
        run("sms 3331234567")
        assertEquals(listOf("dial:333 123 4567", "sms:3331234567"), calls)
    }

    @Test fun call_withoutArgument_opensTheEmptyDialer() {
        run("chiama")
        assertEquals(listOf("dial:"), calls)
    }

    @Test fun sms_withoutArgument_opensTheDefaultSmsAppThroughTheOpener() {
        installed = listOf(app("Messaggi", "com.android.messaging"), app("Altro", "com.altro"))
        assertEquals(listOf("→ Messaggi"), run("sms"))
        assertEquals(listOf("Messaggi"), opened)
        assertTrue(calls.isEmpty())
    }

    @Test fun sms_withoutArgument_noDefaultSmsApp_isAnError() {
        installed = listOf(app("Messaggi", "com.android.messaging"))
        smsPackage = null
        assertEquals(LineKind.ERROR, reply("sms").lines.single().kind)
        smsPackage = "com.non.installata"
        assertEquals(LineKind.ERROR, reply("sms").lines.single().kind)
        assertTrue(opened.isEmpty())
    }

    @Test fun whatsapp_withoutArgument_fallsBackToTheAppWithThatNameWhenThePackageIsMissing() {
        installed = listOf(app("WhatsApp Business", "com.whatsapp.w4b"))
        assertEquals(listOf("→ WhatsApp Business"), run("whatsapp"))
        assertEquals(listOf("WhatsApp Business"), opened)
    }

    @Test fun whatsapp_withoutArgument_prefersTheExactPackage() {
        installed = listOf(app("WhatsApp Business", "com.whatsapp.w4b"), app("WhatsApp", "com.whatsapp"))
        run("whatsapp")
        assertEquals(listOf("WhatsApp"), opened)
    }

    @Test fun matcher_aSingleCharacterNeverActsAsAPrefix_butAnExactNameDoes() {
        val all = listOf(Contact(1, "A", emptyList()), kasia, karim, luca)
        assertEquals(listOf("A"), ContactMatcher.match("a", all).map { it.name })
        assertTrue(ContactMatcher.match("k", listOf(kasia, karim)).isEmpty())
        assertTrue(ContactMatcher.match("r", listOf(luca)).isEmpty())
        assertEquals(listOf("Luca Rossi"), ContactMatcher.match("ro", listOf(luca)).map { it.name })
        assertEquals(LineKind.ERROR, reply("chiama k").lines.single().kind)
        assertTrue(calls.isEmpty())
    }

    @Test fun call_homonyms_listTheNumbersToTellThemApart() {
        contacts = listOf(
            Contact(1, "Kasia", listOf("333 111 2222")),
            Contact(2, "Kasia", listOf("333 999 0000", "02 5555")),
            Contact(3, "Karim", listOf("333 333 4444")),
        )
        val lines = run("chiama kasia")
        assertEquals("  Kasia  333 111 2222", lines[1])
        assertEquals("  Kasia  333 999 0000, 02 5555", lines[2])
        assertTrue(calls.isEmpty())
        assertEquals("  Karim", run("chiama ka").last())
    }

    @Test fun call_oneContactOneNumber_dialsIt() {
        assertEquals(listOf("chiama Kasia: 333 111 2222"), run("chiama kasia"))
        assertEquals(listOf("dial:333 111 2222"), calls)
    }

    @Test fun call_twoNumbers_listsThemAndTheIndexPicksOne() {
        val listing = run("chiama karim")
        assertEquals("  1  333 333 4444", listing[1])
        assertEquals("  2  02 5555", listing[2])
        assertTrue(calls.isEmpty())
        run("chiama karim 2")
        run("sms luca rossi 1")
        assertEquals(listOf("dial:02 5555", "sms:333 555 6666"), calls)
    }

    @Test fun call_manyNumbers_rowsCarryTheNumberedCommand() {
        val lines = run("chiama karim")
        assertEquals("Karim ha 2 numeri: tocca una riga o scrivi chiama karim <n>", lines[0])
        val rows = reply("chiama karim").lines
        assertEquals(null, rows[0].action)
        assertEquals(LineAction("chiama karim 1", true, "chiama Karim 333 333 4444"), rows[1].action)
        assertEquals(LineAction("chiama karim 2", true, "chiama Karim 02 5555"), rows[2].action)
        // The tapped command is the one the row names: it dials the number printed on that row
        run(rows[2].action!!.command)
        assertEquals(listOf("dial:02 5555"), calls)
    }

    @Test fun sms_manyNumbers_rowsRunAtOnceAndUseTheContactNameInLowercase() {
        val rows = reply("sms luca rossi").lines
        assertEquals(LineAction("sms luca rossi 2", true, "sms Luca Rossi 06 7777"), rows[2].action)
        assertTrue(calls.isEmpty())
    }

    @Test fun call_tenNumbers_alignTheNumbersToTheRight() {
        contacts = listOf(Contact(9, "Ufficio", (1..10).map { "02 000$it" }))
        val lines = run("chiama ufficio")
        assertEquals("   1  02 0001", lines[1])
        assertEquals("  10  02 00010", lines[10])
    }

    @Test fun call_indexOutOfRange_isAnErrorAndDialsNothing() {
        val result = reply("chiama karim 3")
        assertEquals(LineKind.ERROR, result.lines.single().kind)
        assertTrue(calls.isEmpty())
    }

    @Test fun call_ambiguousName_listsTheCandidatesAndActsOnNone() {
        val lines = run("chiama ka")
        assertEquals(listOf("  Kasia", "  Karim"), lines.drop(1))
        assertTrue(calls.isEmpty())
    }

    @Test fun call_unknownName_isAnError() {
        val result = reply("chiama zeno")
        assertEquals("nessun contatto: zeno", result.lines.single().text)
        assertEquals(LineKind.ERROR, result.lines.single().kind)
    }

    @Test fun name_withoutThePermission_asksForItAndRunsAgainWhenGranted() {
        state = ContactsState.DENIED
        val effect = reply("chiama kasia").effect as UiEffect.SystemRequest
        assertEquals(SystemScreen.ContactsPermission, effect.screen)
        assertTrue(calls.isEmpty())
        state = ContactsState.GRANTED
        assertEquals(listOf("chiama Kasia: 333 111 2222"), effect.onResult(true).lines.map { it.text })
    }

    @Test fun name_permissionRefused_explainsAndKeepsNumbersWorking() {
        state = ContactsState.DENIED
        val effect = reply("sms kasia").effect as UiEffect.SystemRequest
        val answer = effect.onResult(false)
        assertEquals(ContactCommands.PERMISSION_DENIED, answer.lines.single().text)
        assertEquals(LineKind.ERROR, answer.lines.single().kind)
        run("sms 3331234567")
        assertEquals(listOf("sms:3331234567"), calls)
    }

    @Test fun whatsapp_contactWithTheRow_opensItsChat() {
        assertEquals(listOf("WhatsApp: Kasia"), run("whatsapp kasia"))
        assertEquals(listOf("chat:whatsapp:90"), calls)
    }

    @Test fun whatsapp_contactWithoutTheRow_saysSo() {
        assertEquals(listOf("Karim non ha WhatsApp nei contatti"), run("whatsapp karim"))
        assertTrue(calls.isEmpty())
    }

    @Test fun whatsapp_appNotInstalled_saysSoEvenWithTheRow() {
        installed = emptyList()
        assertEquals(listOf("WhatsApp non è installata"), run("whatsapp kasia"))
        assertEquals(listOf("WhatsApp non è installata"), run("whatsapp"))
        assertTrue(calls.isEmpty() && opened.isEmpty())
    }

    @Test fun chatWords_withoutArgument_openTheApp() {
        installed = listOf(app("WhatsApp", "com.whatsapp"), app("Telegram", "org.telegram.messenger"))
        run("whatsapp")
        run("telegram")
        assertEquals(listOf("WhatsApp", "Telegram"), opened)
        assertEquals(listOf("Signal non è installata"), run("signal"))
    }

    @Test fun telegramAndSignal_useTheirOwnRow() {
        val row = DataRow(7, MessagingApp.SIGNAL.mimetype)
        contacts = listOf(kasia.copy(messaging = mapOf(MessagingApp.SIGNAL to row)))
        installed = listOf(app("Signal", "org.thoughtcrime.securesms"), app("Telegram", "org.telegram.messenger"))
        run("signal kasia")
        assertEquals(listOf("chat:signal:7"), calls)
        assertEquals(listOf("Kasia non ha Telegram nei contatti"), run("telegram kasia"))
    }

    @Test fun actions_thatNoAppHandles_reportTheFailure() {
        val bare = Dispatcher({ emptyList() }, Services(
            opener = { TerminalLine("") }, profiles = NoProfiles, system = NoSystem, settings = MemorySettings(),
            aliases = MemoryAliasStore(), shortcuts = NoShortcuts, widgets = NoWidgets.controller(), vpn = { false },
        ))
        assertEquals(LineKind.ERROR, bare.handle("chiama 123", emptyList()).lines.single().kind)
        assertNull(bare.handle("chiama 123", emptyList()).effect)
    }

    @Test fun contacts_fromRows_groupByContactAndKeepOneCopyOfANumber() {
        val phone = Contacts.PHONE_MIMETYPE
        val rows = listOf(
            RawContactRow(2, "Zeno", 10, phone, "111"),
            RawContactRow(1, "Àlex", 11, phone, "222"),
            RawContactRow(1, "Àlex", 12, phone, "222"),
            RawContactRow(1, "Àlex", 13, MessagingApp.TELEGRAM.mimetype, "x"),
            RawContactRow(1, "Àlex", 14, phone, null),
        )
        val built = Contacts.from(rows)
        assertEquals(listOf("Àlex", "Zeno"), built.map { it.name })
        assertEquals(listOf("222"), built.first().phones)
        assertEquals(DataRow(13, MessagingApp.TELEGRAM.mimetype), built.first().messaging[MessagingApp.TELEGRAM])
    }

    @Test fun name_grantedButNeverLoaded_loadsOnTheSpot_andAnswers() {
        loaded = false
        loadedByNow = { loaded = true }
        val effect = reply("chiama kasia").effect as UiEffect.Background
        assertEquals(listOf("chiama Kasia: 333 111 2222"), effect.work().lines.map { it.text })
    }

    @Test fun name_grantedFromOutsideTheApp_afterAStartWithoutPermission_loadsAndAnswers() {
        // B6 twin: the first refresh ran while the permission was missing and left the cache unloaded
        var permitted = false
        val cache = ContactCache(granted = { permitted }, read = { listOf(RawContactRow(1, "Kasia", 10, Contacts.MIMETYPES.first(), "333")) },
            background = { it.run() }, onMain = { it.run() })
        cache.refresh()
        permitted = true
        val env = ContactEnv(cache, actions, { installed }, { TerminalLine("→ ${it.label}") })
        val effect = ContactCommands.reply(Command.Reach(ContactKind.WHO, "kasia"), env).effect as UiEffect.Background
        assertEquals(listOf("Kasia", "  tel    333"), effect.work().lines.map { it.text })
    }

    @Test fun name_whileTheLoadIsStillRunning_saysSoInsteadOfNoContact() {
        loaded = false
        listOf("chiama kasia", "sms kasia", "whatsapp kasia").forEach {
            val line = (reply(it).effect as UiEffect.Background).work().lines.single()
            assertEquals("contatti in caricamento, riprova", line.text)
            assertEquals(LineKind.ERROR, line.kind)
        }
        assertTrue(calls.isEmpty())
        run("chiama 123")
        assertEquals(listOf("dial:123"), calls)
        loaded = true
        assertEquals(listOf("chiama Kasia: 333 111 2222"), run("chiama kasia"))
    }
}
