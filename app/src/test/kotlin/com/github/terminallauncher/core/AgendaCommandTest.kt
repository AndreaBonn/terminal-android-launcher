package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AgendaCommandTest {
    private val now = LocalDateTime.of(2026, 12, 22, 10, 0)
    private var state = CalendarState.GRANTED
    private var loaded = true
    private var unreadable = false
    private var loadedByNow: () -> Unit = {}
    private var events = listOf(
        LocalDateTime.of(2026, 12, 22, 15, 30).let { CalendarEvent("Dentista", it, it.plusHours(1), false) },
    )
    private val calendar = object : CalendarDirectory {
        override fun state() = state
        override fun events() = if (state == CalendarState.GRANTED) events else emptyList()
        override fun isLoaded() = loaded
        override fun isUnreadable() = unreadable
        override fun loadNow() = loadedByNow()
    }
    private val dispatcher = Dispatcher(
        apps = { emptyList() },
        services = Services({ TerminalLine("→ ${it.label}") }, NoProfiles, NoSystem, MemorySettings(), MemoryAliasStore(),
            NoShortcuts, NoWidgets.controller(), { true }, calendar = calendar, clock = { now }),
    )

    private fun reply(line: String = "agenda") = dispatcher.handle(line, emptyList())

    @Test fun parse_agenda_isTheCommand_andWithAnArgumentUnknown() {
        assertEquals(Command.Agenda, CommandParser.parse("agenda"))
        assertEquals(Command.Agenda, CommandParser.parse("AGENDA"))
        assertEquals(Command.Unknown("agenda domani"), CommandParser.parse("agenda domani"))
    }

    @Test fun agenda_listsTheNext48HoursByDay() {
        assertEquals(listOf("oggi", "  15:30  Dentista"), reply().lines.map { it.text })
    }

    @Test fun agenda_noEvents_saysSo() {
        events = emptyList()
        val result = reply()
        assertEquals(listOf("nessun evento nelle prossime 48 ore"), result.lines.map { it.text })
        assertEquals(LineKind.OUTPUT, result.lines.single().kind)
    }

    @Test fun agenda_withoutThePermission_asksForItAndRunsAgainWhenGranted() {
        state = CalendarState.DENIED
        val effect = reply().effect as UiEffect.SystemRequest
        assertEquals(SystemScreen.CalendarPermission, effect.screen)
        state = CalendarState.GRANTED
        assertEquals(listOf("oggi", "  15:30  Dentista"), effect.onResult(true).lines.map { it.text })
    }

    @Test fun agenda_permissionRefused_explainsWithAnError() {
        state = CalendarState.DENIED
        val effect = reply().effect as UiEffect.SystemRequest
        val answer = effect.onResult(false)
        assertEquals(AgendaCommands.PERMISSION_DENIED, answer.lines.single().text)
        assertEquals(LineKind.ERROR, answer.lines.single().kind)
        assertTrue(answer.effect == null)
    }

    @Test fun agenda_grantedButNeverLoaded_loadsOnTheSpot_andAnswersWithTheEvents() {
        loaded = false
        val effect = reply().effect as UiEffect.Background
        loadedByNow = { loaded = true }
        assertEquals(listOf("oggi", "  15:30  Dentista"), effect.work().lines.map { it.text })
    }

    @Test fun agenda_grantedFromOutsideTheApp_afterAStartWithoutPermission_showsTheEvents() {
        // B6: the first refresh ran while the permission was missing and left the cache unloaded
        var permitted = false
        val cache = CalendarCache(
            granted = { permitted },
            read = { events },
            background = { it.run() },
            onMain = { it.run() },
        )
        cache.refresh()
        permitted = true
        val effect = AgendaCommands.reply(cache) { now }.effect as UiEffect.Background
        assertEquals(listOf("oggi", "  15:30  Dentista"), effect.work().lines.map { it.text })
    }

    @Test fun agenda_loadStillRunning_saysItIsLoading_notThatNothingIsPlanned() {
        loaded = false
        val result = (reply().effect as UiEffect.Background).work()
        assertEquals("calendario in caricamento, riprova", result.lines.single().text)
        assertEquals(LineKind.ERROR, result.lines.single().kind)
    }

    @Test fun agenda_firstLoadFailed_saysUnreadable_notLoading() {
        loaded = false
        unreadable = true
        val result = reply()
        assertEquals("calendario non leggibile", result.lines.single().text)
        assertEquals(LineKind.ERROR, result.lines.single().kind)
    }

    @Test fun agenda_isListedInTheHelp_andInTheCommandNames() {
        assertTrue(HelpTexts.GENERAL.any { it.trimStart().startsWith("agenda") })
        assertTrue(CommandNames.AGENDA in CommandNames.ALL)
    }
}
