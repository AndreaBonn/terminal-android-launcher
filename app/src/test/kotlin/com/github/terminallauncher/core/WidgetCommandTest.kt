package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetCommandTest {
    private class FakeHost(val allowed: Boolean, val configure: Boolean) : WidgetHost {
        val live = mutableSetOf<Int>()
        private var next = 1
        override fun providers() = listOf(WidgetProvider("Orologio", "clock/.Digital", 120))
        override fun allocate() = next++.also { live += it }
        override fun bindIfAllowed(id: Int, provider: String) = allowed
        override fun needsConfigure(id: Int) = configure
        override fun delete(id: Int) {
            live -= id
        }
        override fun isGone(slot: WidgetSlot) = false
        override fun hostedIds() = live.toSet()
    }

    private class MemoryWidgets(override var board: WidgetBoard = WidgetBoard()) : WidgetStore {
        override fun save(board: WidgetBoard): Boolean {
            this.board = board
            return true
        }
    }

    private val store = MemoryWidgets()

    private fun run(line: String, host: WidgetHost): Reply =
        WidgetCommands.reply((CommandParser.parse(line) as Command.Widget).action, WidgetController(host, store))

    private fun Reply.texts() = lines.map { it.text }

    private fun Reply.request() = effect as UiEffect.SystemRequest

    @Test
    fun widget_alone_togglesThePane() {
        assertEquals(UiEffect.ShowWidgetPage, run("widget", FakeHost(allowed = true, configure = false)).effect)
    }

    /** Walk M5 trace `widget` on an empty panel: the pane draws nothing, so the line is the only answer. */
    @Test
    fun widget_onAnEmptyPanel_saysHowToAddOne() {
        val reply = run("widget", FakeHost(allowed = true, configure = false))
        assertEquals(listOf(Messages.WIDGETS_EMPTY), reply.texts())
        assertEquals(UiEffect.ShowWidgetPage, reply.effect)
    }

    @Test
    fun widget_withWidgets_onlyToggles() {
        val host = FakeHost(allowed = true, configure = false)
        run("widget aggiungi orologio", host)
        assertEquals(Reply(effect = UiEffect.ShowWidgetPage), run("widget", host))
    }

    @Test
    fun aggiungi_withoutName_listsTheAvailableWidgets() {
        assertEquals(listOf("disponibili: Orologio"), run("widget aggiungi", FakeHost(allowed = true, configure = false)).texts())
    }

    @Test
    fun aggiungi_allowedWithoutConfiguration_addsAtOnce() {
        val reply = run("widget aggiungi orologio", FakeHost(allowed = true, configure = false))
        assertEquals(listOf("widget aggiunto: Orologio"), reply.texts())
        assertEquals(listOf("clock/.Digital"), store.board.slots.map { it.provider })
    }

    @Test
    fun aggiungi_bindThenConfigure_asksBothScreensAndCommits() {
        val host = FakeHost(allowed = false, configure = true)

        val bind = run("widget aggiungi orologio", host).request()
        val configure = bind.onResult(true).request()
        val done = configure.onResult(true)

        assertEquals(SystemScreen.WidgetBind(1, "clock/.Digital"), bind.screen)
        assertEquals(SystemScreen.WidgetConfigure(1), configure.screen)
        assertEquals(listOf("widget aggiunto: Orologio"), done.texts())
        assertEquals(listOf(1), store.board.slots.map { it.appWidgetId })
    }

    @Test
    fun aggiungi_bindRefused_printsAnErrorAndFreesTheId() {
        val host = FakeHost(allowed = false, configure = false)

        val refused = run("widget aggiungi orologio", host).request().onResult(false)

        assertEquals(listOf(TerminalLine("widget non aggiunto: permesso negato", LineKind.ERROR)), refused.lines)
        assertEquals(emptySet<Int>(), host.live)
    }

    @Test
    fun aggiungi_configurationCancelled_printsAnErrorAndAddsNothing() {
        val host = FakeHost(allowed = true, configure = true)

        val cancelled = run("widget aggiungi orologio", host).request().onResult(false)

        assertEquals(listOf(TerminalLine("widget non aggiunto: configurazione annullata", LineKind.ERROR)), cancelled.lines)
        assertEquals(emptyList<WidgetSlot>(), store.board.slots)
    }

    @Test
    fun rimuovi_outOfRange_isAnError() {
        val reply = run("widget rimuovi 3", FakeHost(allowed = true, configure = false))
        assertEquals(listOf(TerminalLine("nessun widget numero 3 (ce ne sono 0)", LineKind.ERROR)), reply.lines)
    }

    @Test
    fun rimuovi_existingWidget_removesIt() {
        val host = FakeHost(allowed = true, configure = false)
        run("widget aggiungi orologio", host)

        val reply = run("widget rimuovi 1", host)

        assertEquals(listOf("widget 1 tolto"), reply.texts())
        assertEquals(emptyList<WidgetSlot>(), store.board.slots)
    }

    @Test
    fun pulisci_withoutOrphans_saysNoneDeleted() {
        assertEquals(listOf("widget eliminati: 0"), run("widget pulisci", FakeHost(allowed = true, configure = false)).texts())
    }

    private fun Reply.actions() = lines.map { it.action }

    @Test
    fun rimuovi_alone_listsThePanel() {
        val host = FakeHost(allowed = true, configure = false)
        run("widget aggiungi orologio", host)
        val reply = run("widget rimuovi", host)
        assertEquals(listOf(Messages.WIDGETS_REMOVE_GUIDE, "1  Orologio"), reply.texts())
        assertEquals(null, reply.lines[0].action)
        assertEquals(LineAction("widget rimuovi 1 ", false, "Orologio"), reply.lines[1].action)
    }

    @Test
    fun rimuovi_alone_emptyPanel_offersAdd() {
        val reply = run("widget rimuovi", FakeHost(allowed = true, configure = false))
        assertEquals(listOf(Messages.WIDGETS_NONE, "[+ aggiungi]"), reply.texts())
        assertEquals(listOf(null, LineAction("widget aggiungi", true, "aggiungi")), reply.actions())
    }

    private class ListHost(val providers: List<WidgetProvider>) : WidgetHost {
        private var next = 1
        override fun providers() = providers
        override fun allocate() = next++
        override fun bindIfAllowed(id: Int, provider: String) = true
        override fun needsConfigure(id: Int) = false
        override fun delete(id: Int) = Unit
        override fun isGone(slot: WidgetSlot) = false
        override fun hostedIds() = emptySet<Int>()
    }

    @Test
    fun rimuovi_alone_sameNameTwice_showsTheSizes() {
        val host = ListHost(
            listOf(
                WidgetProvider("Ricerca", "g/.Wide", 60, appLabel = "Google", cells = "4x1"),
                WidgetProvider("Ricerca", "g/.Small", 60, appLabel = "Google", cells = "2x1"),
            ),
        )
        store.board = WidgetBoard(listOf(WidgetSlot(1, "g/.Wide", 60), WidgetSlot(2, "g/.Small", 60)))
        val texts = run("widget rimuovi", host).texts()
        assertEquals(listOf(Messages.WIDGETS_REMOVE_GUIDE, "1  Ricerca 4x1 (Google)", "2  Ricerca 2x1 (Google)"), texts)
    }

    @Test
    fun rimuovi_alone_uninstalledProvider_namesThePackageNotTheClass() {
        store.board = WidgetBoard(listOf(WidgetSlot(1, "com.weather/.WeatherWidgetProvider", 60)))
        val texts = run("widget rimuovi", ListHost(emptyList())).texts()
        assertEquals(listOf(Messages.WIDGETS_REMOVE_GUIDE, "1  widget non più installato (com.weather)"), texts)
    }
}
