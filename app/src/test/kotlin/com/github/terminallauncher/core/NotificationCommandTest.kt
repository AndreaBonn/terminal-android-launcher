package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCommandTest {
    private class FakeAccess(
        var granted: Boolean = true,
        var rows: List<NotificationRow> = emptyList(),
        var outcome: OpenOutcome = OpenOutcome.OPENED,
        val outcomes: MutableMap<String, OpenOutcome> = mutableMapOf(),
        var settingsOpens: Boolean = true,
    ) : NotificationAccess {
        val opened = mutableListOf<String>()
        var settingsCalls = 0
        override fun isGranted() = granted
        override fun rows() = rows
        override fun allRows() = rows
        override fun open(key: String): OpenOutcome = (outcomes[key] ?: outcome).also { opened += key }
        override fun openAccessSettings(): Boolean = settingsOpens.also { settingsCalls++ }
        override fun dismiss(keys: List<String>): Dismissal = Dismissal.Removed(0)
    }

    private val kasia = NotificationRow("wa Kasia (2)", listOf("k1", "k2"))
    private val mamma = NotificationRow("⚠ Mamma", listOf("c1"))
    private val more = NotificationRow("+2 altre", emptyList())

    // One list memory for the whole test, as the app keeps one for the whole process
    private val listMemory = NotificationList()

    private fun run(line: String, access: NotificationAccess): List<TerminalLine> =
        Dispatcher({ emptyList() }, Services(
            opener = { TerminalLine("→ ${it.label}") }, profiles = NoProfiles, system = NoSystem,
            settings = MemorySettings(), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
            widgets = NoWidgets.controller(), vpn = { false }, notifications = access, notificationList = listMemory,
        )).handle(line, emptyList()).lines

    private fun texts(line: String, access: NotificationAccess) = run(line, access).map { it.text }

    @Test fun parse_acceptsNothingANumberOrAccess() {
        assertEquals(Command.Notifications(NotificationAction.List), CommandParser.parse("notifiche"))
        assertEquals(Command.Notifications(NotificationAction.Open(2)), CommandParser.parse("notifiche 2"))
        assertEquals(Command.Notifications(NotificationAction.Access), CommandParser.parse("Notifiche accesso"))
    }

    @Test fun parse_rejectsAnythingElse() {
        listOf("notifiche tutte", "notifiche 2 3", "notifiche 0", "notifiche -1", "notifiche accesso 2").forEach {
            assertTrue(it, CommandParser.parse(it) is Command.Unknown)
        }
    }

    @Test fun list_withoutAccess_tellsHowToTurnItOn() {
        val access = FakeAccess(granted = false, rows = listOf(kasia))
        assertEquals(listOf("accesso alle notifiche non attivo: notifiche accesso"), texts("notifiche", access))
    }

    @Test fun list_withAccessAndTwoRows_printsTheStateAndNumberedRows() {
        val lines = texts("notifiche", FakeAccess(rows = listOf(kasia, mamma)))
        assertEquals(listOf("accesso alle notifiche attivo", "tocca una riga per aprirla", "1  wa Kasia (2)", "2  ⚠ Mamma"), lines)
    }

    @Test fun list_rowsCarryTheCommandThatOpensThem() {
        val lines = run("notifiche", FakeAccess(rows = listOf(kasia, more, mamma)))
        assertEquals(null, lines[0].action)
        assertEquals(null, lines[1].action)
        val first = lines[2].action!!
        assertEquals("notifiche 1", first.command)
        assertTrue(first.runsAtOnce)
        assertEquals("apri notifica wa Kasia (2)", first.label)
        assertEquals("notifiche 2", lines.single { it.text.endsWith("⚠ Mamma") }.action!!.command)
    }

    @Test fun list_tenRows_alignTheNumbersToTheRight() {
        val rows = (1..10).map { NotificationRow("wa N$it", listOf("k$it")) }
        val lines = texts("notifiche", FakeAccess(rows = rows))
        assertEquals(" 1  wa N1", lines[2])
        assertEquals("10  wa N10", lines.last())
    }

    @Test fun list_overflowLineHasNoNumber() {
        val lines = texts("notifiche", FakeAccess(rows = listOf(kasia, more)))
        assertEquals(listOf("accesso alle notifiche attivo", "tocca una riga per aprirla", "1  wa Kasia (2)", "+2 altre"), lines)
        assertEquals(null, run("notifiche", FakeAccess(rows = listOf(kasia, more))).last().action)
    }

    @Test fun list_withAccessAndNoRows_saysThereAreNone() {
        assertEquals(listOf("accesso alle notifiche attivo", "nessuna notifica"), texts("notifiche", FakeAccess()))
    }

    @Test fun open_sendsTheKeyOfTheNewestNotificationOfTheRowOnly() {
        val access = FakeAccess(rows = listOf(kasia, mamma))
        texts("notifiche", access)
        assertEquals(listOf("apro wa Kasia (2)"), texts("notifiche 1", access))
        assertEquals(listOf("k1"), access.opened)
        assertEquals(listOf("apro ⚠ Mamma"), texts("notifiche 2", access))
        assertEquals(listOf("k1", "c1"), access.opened)
    }

    @Test fun open_numberBeyondTheList_isOutsideAndOpensNothing() {
        val access = FakeAccess(rows = listOf(kasia, mamma))
        texts("notifiche", access)
        val lines = run("notifiche 3", access)
        assertEquals(listOf("numero fuori elenco"), lines.map { it.text })
        assertEquals(LineKind.ERROR, lines.single().kind)
        assertTrue(access.opened.isEmpty())
    }

    @Test fun open_theOverflowLineCannotBeOpened() {
        val access = FakeAccess(rows = listOf(kasia, more))
        texts("notifiche", access)
        assertEquals(listOf("numero fuori elenco"), texts("notifiche 2", access))
        assertTrue(access.opened.isEmpty())
    }

    @Test fun open_goneNotification_isReportedAsAnError() {
        val access = FakeAccess(rows = listOf(kasia))
        texts("notifiche", access)
        access.outcome = OpenOutcome.GONE
        val lines = run("notifiche 1", access)
        assertEquals(listOf("notifica non più disponibile"), lines.map { it.text })
        assertEquals(LineKind.ERROR, lines.single().kind)
    }

    @Test fun open_numberResolvesOnTheLastPrintedList_notOnTheRowsOfNow() {
        val newer = NotificationRow("tg Luca", listOf("t1"))
        val access = FakeAccess(rows = listOf(kasia, mamma))
        texts("notifiche", access)
        access.rows = listOf(newer, kasia, mamma)
        assertEquals(listOf("apro wa Kasia (2)"), texts("notifiche 1", access))
        assertEquals(listOf("k1"), access.opened)
        assertEquals(listOf("apro ⚠ Mamma"), texts("notifiche 2", access))
        assertEquals(listOf("k1", "c1"), access.opened)
    }

    @Test fun open_beforeAnyList_isOutsideTheList() {
        val access = FakeAccess(rows = listOf(kasia))
        assertEquals(listOf("numero fuori elenco"), texts("notifiche 1", access))
        assertTrue(access.opened.isEmpty())
    }

    @Test fun open_aNumberFromAnOlderListDoesNotSurviveANewList() {
        val access = FakeAccess(rows = listOf(kasia, mamma))
        texts("notifiche", access)
        access.rows = listOf(kasia)
        texts("notifiche", access)
        assertEquals(listOf("numero fuori elenco"), texts("notifiche 2", access))
        assertTrue(access.opened.isEmpty())
    }

    @Test fun open_rowWhoseNewestIsGoneButAnOlderOneIsNot_opensTheOlder() {
        val access = FakeAccess(rows = listOf(kasia), outcomes = mutableMapOf("k1" to OpenOutcome.GONE))
        texts("notifiche", access)
        assertEquals(listOf("apro wa Kasia (2)"), texts("notifiche 1", access))
        assertEquals(listOf("k1", "k2"), access.opened)
    }

    @Test fun open_rowWhoseNotificationsAreAllGone_isReported_andTheNumberStaysOnItsRow() {
        val access = FakeAccess(rows = listOf(kasia, mamma), outcomes = mutableMapOf("c1" to OpenOutcome.GONE))
        texts("notifiche", access)
        assertEquals(listOf("notifica non più disponibile"), texts("notifiche 2", access))
        assertEquals(listOf("apro wa Kasia (2)"), texts("notifiche 1", access))
    }

    @Test fun open_listenerNotBound_tellsHowToTurnItOnInsteadOfGone() {
        val access = FakeAccess(rows = listOf(kasia))
        texts("notifiche", access)
        access.outcome = OpenOutcome.NO_ACCESS
        val lines = run("notifiche 1", access)
        assertEquals(listOf(NotificationCommands.NOT_GRANTED), lines.map { it.text })
        assertEquals(LineKind.ERROR, lines.single().kind)
    }

    @Test fun open_withoutAccess_tellsHowToTurnItOnAndOpensNothing() {
        val access = FakeAccess(granted = false, rows = listOf(kasia))
        assertEquals(listOf("accesso alle notifiche non attivo: notifiche accesso"), texts("notifiche 1", access))
        assertTrue(access.opened.isEmpty())
    }

    @Test fun access_opensTheSettingsPageEvenWithoutAccess() {
        val access = FakeAccess(granted = false)
        assertEquals(listOf("apro le impostazioni dell'accesso alle notifiche"), texts("notifiche accesso", access))
        assertEquals(1, access.settingsCalls)
    }

    @Test fun access_withoutAPageToOpen_saysSo() {
        val lines = run("notifiche accesso", FakeAccess(settingsOpens = false))
        assertEquals(LineKind.ERROR, lines.single().kind)
        assertEquals("questa azione non è disponibile su questo telefono", lines.single().text)
    }

    @Test fun help_listsTheCommandAndTheTopicExplainsRestrictedSettings() {
        assertTrue(HelpTexts.GENERAL.any { it.contains("notifiche") })
        val page = HelpTexts.page("notifiche")!!.joinToString("\n")
        assertTrue(page, page.contains("impostazioni con restrizioni"))
        assertTrue(page, page.contains("notifiche accesso"))
    }

    @Test fun enter_isRequired_theCommandsDoNotRunFromAChipTap() {
        listOf("notifiche", "notifiche 1", "notifiche accesso").forEach { assertTrue(it, !QuickRun.runsAtOnce(it)) }
        assertTrue(QuickRun.runsAtOnce("aiuto notifiche"))
    }
}
