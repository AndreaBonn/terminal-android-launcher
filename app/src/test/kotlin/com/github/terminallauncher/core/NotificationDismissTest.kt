package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDismissTest {
    /** [present] is what the system still holds; [rows] is what the band shows now. */
    private class FakeAccess(var granted: Boolean = true, var rows: List<NotificationRow> = emptyList()) : NotificationAccess {
        /** The rows folded into `+N altre`: the band does not show them, `tutto` still counts them. */
        var hidden: List<NotificationRow> = emptyList()
        /** False while the listener is not bound, even if the access is granted. */
        var bound = true
        val present = mutableSetOf<String>()
        val dismissed = mutableListOf<String>()
        override fun isGranted() = granted
        override fun rows() = rows
        override fun allRows() = rows.filter { it.keys.isNotEmpty() } + hidden
        override fun open(key: String) = OpenOutcome.OPENED
        override fun openAccessSettings() = true
        override fun dismiss(keys: List<String>): Dismissal =
            if (!bound) Dismissal.NoAccess else Dismissal.Removed(keys.filter { it in present }.onEach { present -= it; dismissed += it }.size)
    }

    private val rowA = NotificationRow("wa Kasia (2)", listOf("a1", "a2"))
    private val rowB = NotificationRow("⚠ Mamma", listOf("b1"))
    private val rowC = NotificationRow("gm Luca", listOf("c1"))

    private val memory = NotificationList()

    private fun reply(line: String, access: NotificationAccess): Reply =
        Dispatcher({ emptyList() }, Services(
            opener = { TerminalLine("→ ${it.label}") }, profiles = NoProfiles, system = NoSystem,
            settings = MemorySettings(), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
            widgets = NoWidgets.controller(), vpn = { false }, notifications = access, notificationList = memory,
        )).handle(line, emptyList())

    private fun texts(line: String, access: NotificationAccess) = reply(line, access).lines.map { it.text }

    private fun phone(vararg rows: NotificationRow) = FakeAccess(rows = rows.toList()).also { a -> a.present += rows.flatMap { it.keys } }

    @Test fun parse_acceptsTheThreeForms() {
        assertEquals(Command.Remove(AlertAction.List), CommandParser.parse("rm alert"))
        assertEquals(Command.Remove(AlertAction.One(2)), CommandParser.parse("RM Alert 2"))
        assertEquals(Command.Remove(AlertAction.All), CommandParser.parse("rm alert tutto"))
    }

    @Test fun list_printsNumberedRowsAndOffersOneChipEach_plusAllOfThem() {
        val result = reply("rm alert", phone(rowA, rowB))
        assertEquals(listOf("tocca una riga per toglierla, poi premi Invio", "1  wa Kasia (2)", "2  ⚠ Mamma"), result.lines.map { it.text })
        assertEquals(
            listOf(Chip("1 wa Kasia (2)", "rm alert 1"), Chip("2 ⚠ Mamma", "rm alert 2"), Chip("tutto", "rm alert tutto")),
            result.chips,
        )
    }

    @Test fun list_rowsCarryTheRemoveCommandAndWaitInThePrompt() {
        val rows = reply("rm alert", phone(rowA, rowB)).lines
        assertEquals(null, rows[0].action)
        assertEquals(LineAction("rm alert 1", false, "togli notifica wa Kasia (2)"), rows[1].action)
        assertEquals(LineAction("rm alert 2", false, "togli notifica ⚠ Mamma"), rows[2].action)
    }

    @Test fun list_withoutRows_saysSoAndOffersNoChips() {
        val result = reply("rm alert", phone())
        assertEquals(listOf("nessuna notifica"), result.lines.map { it.text })
        assertEquals(emptyList<Chip>(), result.chips)
    }

    @Test fun list_remainderLine_isNotNumberedNorAChip() {
        val result = reply("rm alert", phone(rowA, NotificationRow("+2 altre", emptyList())))
        assertEquals(
            listOf("tocca una riga per toglierla, poi premi Invio", "1  wa Kasia (2)", "+2 altre"),
            result.lines.map { it.text },
        )
        assertEquals(null, result.lines.last().action)
        assertEquals(listOf("rm alert 1", "rm alert tutto"), result.chips.map { it.text })
    }

    @Test fun one_removesTheRowOfTheLastListNotWhatSitsAtThatPlaceNow() {
        val access = phone(rowA, rowB)
        reply("rm alert", access)
        // C arrives in front: the band now reads C, A, B, and the user still means B (the second of the list)
        access.rows = listOf(rowC, rowA, rowB)
        access.present += rowC.keys
        assertEquals(listOf("tolta ⚠ Mamma"), texts("rm alert 2", access))
        assertEquals(listOf("b1"), access.dismissed)
        assertTrue("c1" in access.present && "a1" in access.present)
    }

    @Test fun one_aRowOfTwoNotifications_removesBoth() {
        val access = phone(rowA, rowB)
        reply("rm alert", access)
        texts("rm alert 1", access)
        assertEquals(listOf("a1", "a2"), access.dismissed)
    }

    @Test fun one_rowAlreadyGone_saysSoAndRemovesNothing() {
        val access = phone(rowA, rowB)
        reply("rm alert", access)
        access.present -= rowB.keys
        val result = reply("rm alert 2", access)
        assertEquals(listOf(TerminalLine("notifica già sparita", LineKind.ERROR)), result.lines)
        assertEquals(emptyList<String>(), access.dismissed)
    }

    @Test fun one_numberOutsideTheList_orBeforeAnyList_isRefused() {
        val access = phone(rowA)
        assertEquals(listOf("numero fuori elenco"), texts("rm alert 1", access))
        reply("rm alert", access)
        assertEquals(listOf("numero fuori elenco"), texts("rm alert 2", access))
        assertEquals(emptyList<String>(), access.dismissed)
    }

    @Test fun notificheList_setsTheNumbersOfRmAlert() {
        val access = phone(rowA, rowB)
        texts("notifiche", access)
        assertEquals(listOf("tolta ⚠ Mamma"), texts("rm alert 2", access))
    }

    @Test fun all_removesOnlyTheKeysOfTheBand() {
        val access = phone(rowA, rowB)
        access.present += setOf("hidden", "other-app")
        assertEquals(listOf("tolte 3 notifiche"), texts("rm alert tutto", access))
        assertEquals(listOf("a1", "a2", "b1"), access.dismissed)
        assertEquals(setOf("hidden", "other-app"), access.present)
    }

    @Test fun all_alsoRemovesTheRowsFoldedIntoTheRemainder_butNotOtherApps() {
        val shown = (1..4).map { NotificationRow("wa N$it", listOf("s$it")) }
        val access = phone(*shown.toTypedArray(), NotificationRow("+2 altre", emptyList()))
        access.hidden = listOf(NotificationRow("wa N5", listOf("h5")), NotificationRow("wa N6", listOf("h6")))
        access.present += setOf("h5", "h6", "other-app")
        assertEquals(listOf("tolte 6 notifiche"), texts("rm alert tutto", access))
        assertEquals(listOf("s1", "s2", "s3", "s4", "h5", "h6"), access.dismissed)
        assertEquals(setOf("other-app"), access.present)
    }

    @Test fun all_withNothingInTheBand_removesNothing() {
        val access = phone().also { it.present += "other-app" }
        assertEquals(listOf("nessuna notifica"), texts("rm alert tutto", access))
        assertEquals(emptyList<String>(), access.dismissed)
    }

    @Test fun withoutAccess_nothingIsRemoved() {
        val access = phone(rowA).also { it.granted = false }
        listOf("rm alert", "rm alert 1", "rm alert tutto").forEach {
            assertEquals(it, listOf("accesso alle notifiche non attivo: notifiche accesso"), texts(it, access))
        }
        assertEquals(emptyList<String>(), access.dismissed)
    }

    @Test fun accessGrantedButListenerNotBound_saysTheAccessIsOff_andNeverAlreadyGone() {
        val access = phone(rowA, rowB)
        reply("rm alert", access)
        access.bound = false
        listOf("rm alert 1", "rm alert tutto").forEach {
            assertEquals(it, listOf(TerminalLine("accesso alle notifiche non attivo: notifiche accesso", LineKind.ERROR)), reply(it, access).lines)
        }
        assertEquals(emptyList<String>(), access.dismissed)
        access.bound = true
        assertEquals(listOf("tolta wa Kasia (2)"), texts("rm alert 1", access))
    }

    @Test fun otherWordsAfterRm_showTheMenu_andRemoveNothing() {
        val access = phone(rowA)
        reply("rm alert", access)
        val menu = listOf("tocca una riga e conferma con Invio, o scrivi rm <scelta>", "1  alert [tutto]")
        listOf("rm", "rm altro", "rm alert x", "rm alert 0", "rm alert 1 2", "rm alert -1").forEach {
            val result = reply(it, access)
            assertEquals(it, menu, result.lines.map { line -> line.text })
            assertEquals(it, LineAction("rm alert ", false, "alert"), result.lines[1].action)
        }
        assertEquals(emptyList<String>(), access.dismissed)
    }

    @Test fun quickRun_neverRunsRmAlertByItself_whileAShowingCommandDoes() {
        assertFalse(QuickRun.runsAtOnce("rm alert 2"))
        assertFalse(QuickRun.runsAtOnce("rm alert tutto"))
        assertFalse(QuickRun.runsAtOnce("rm alert"))
        assertTrue(QuickRun.runsAtOnce("apri chrome"))
    }
}
