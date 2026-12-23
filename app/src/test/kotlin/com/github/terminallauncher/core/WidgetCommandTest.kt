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

    /** Parsed as the dispatcher does: a trailing size that is part of a catalog name stays in the name (R24). */
    private fun run(line: String, host: WidgetHost): Reply {
        val widgets = WidgetController(host, store)
        val action = (CommandParser.parse(line) { widgets.catalog().entries.map { it.name } } as Command.Widget).action
        return WidgetCommands.reply(action, widgets)
    }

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
        val reply = run("widget aggiungi", FakeHost(allowed = true, configure = false))
        assertEquals(listOf(Messages.WIDGETS_ADD_GUIDE, "1  Orologio"), reply.texts())
        assertEquals(LineAction("widget aggiungi 1", true, "Orologio"), reply.lines[1].action)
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

        assertEquals(listOf("Orologio: tolto"), reply.texts())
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

    private class SampleHost(val allowed: Boolean = true) : WidgetHost {
        private var next = 1
        override fun providers() = listOf(
            WidgetProvider("Ricerca", "g/.SearchWide", 60, appLabel = "Google", cells = "4x1"),
            WidgetProvider("Orologio", "clock/.Digital", 120, appLabel = "Orologio", cells = "2x2"),
            WidgetProvider("Meteo", "g/.Weather", 120, appLabel = "Google", cells = "2x2"),
            WidgetProvider("Ricerca", "g/.SearchSmall", 60, appLabel = "Google", cells = "2x1"),
        )
        override fun allocate() = next++
        override fun bindIfAllowed(id: Int, provider: String) = allowed
        override fun needsConfigure(id: Int) = false
        override fun delete(id: Int) = Unit
        override fun isGone(slot: WidgetSlot) = false
        override fun hostedIds() = emptySet<Int>()
    }

    private val sampleList = listOf(
        "tocca un widget per aggiungerlo, o scrivi widget aggiungi <n>",
        "Google",
        "  1  Meteo",
        "  2  Ricerca 2x1",
        "  3  Ricerca 4x1",
        "Orologio",
        "  4  Orologio",
    )

    @Test
    fun aggiungi_withoutName_printsTheGroupedNumberedList() {
        val reply = run("widget aggiungi", SampleHost())
        assertEquals(sampleList, reply.texts())
        assertEquals(
            listOf(null, null, LineAction("widget aggiungi 1", true, "Meteo (Google)"), LineAction("widget aggiungi 2", true, "Ricerca 2x1 (Google)"),
                LineAction("widget aggiungi 3", true, "Ricerca 4x1 (Google)"), null, LineAction("widget aggiungi 4", true, "Orologio")),
            reply.actions(),
        )
    }

    @Test
    fun aggiungi_number_namesTheWidgetBeforeTheBindScreen() {
        val reply = run("widget aggiungi 1", SampleHost(allowed = false))
        assertEquals(listOf("aggiungo: Meteo (Google)"), reply.texts())
        assertEquals(SystemScreen.WidgetBind(1, "g/.Weather"), reply.request().screen)
    }

    @Test
    fun aggiungi_number_addsAtOnceWhenTheBindIsAllowed() {
        val reply = run("widget aggiungi 3", SampleHost())
        assertEquals(listOf("aggiungo: Ricerca 4x1 (Google)", "widget aggiunto: Ricerca 4x1 (Google)"), reply.texts())
        assertEquals("g/.SearchWide", store.board.slots.single().provider)
    }

    @Test
    fun aggiungi_numberOutOfRange_showsTheRange() {
        val reply = run("widget aggiungi 99", SampleHost())
        assertEquals(listOf("nessun widget numero 99 (1-4)") + sampleList, reply.texts())
        assertEquals(LineKind.ERROR, reply.lines.first().kind)
        assertEquals(null, reply.effect)
        assertEquals(0, store.board.slots.size)
    }

    @Test
    fun aggiungi_zero_isOutOfRange() {
        assertEquals("nessun widget numero 0 (1-4)", run("widget aggiungi 0", SampleHost()).texts().first())
    }

    @Test
    fun aggiungi_aLabelEqualToTheNumber_winsOverThePosition() {
        val host = object : WidgetHost by SampleHost() {
            override fun providers() = listOf(
                WidgetProvider("Meteo", "g/.Weather", 120, appLabel = "Google", cells = "2x2"),
                WidgetProvider("2", "num/.Two", 60, appLabel = "Numeri", cells = "1x1"),
            )
        }
        run("widget aggiungi 2", host)
        assertEquals("num/.Two", store.board.slots.single().provider)
        store.board = WidgetBoard()
        run("widget aggiungi 1", host)
        assertEquals("g/.Weather", store.board.slots.single().provider)
    }

    @Test
    fun aggiungi_ambiguousName_listsOnlyTheCandidatesWithTheirFullListNumbers() {
        val reply = run("widget aggiungi ricerca", SampleHost())
        assertEquals(
            listOf(
                Messages.widgetAmbiguous("ricerca"), Messages.WIDGETS_ADD_GUIDE,
                "Google", "  2  Ricerca 2x1", "  3  Ricerca 4x1",
            ),
            reply.texts(),
        )
        assertEquals(LineAction("widget aggiungi 3", true, "Ricerca 4x1 (Google)"), reply.lines.last().action)
        assertEquals(LineKind.ERROR, reply.lines.first().kind)
    }

    @Test
    fun aggiungi_unknownName_listsTheWholeListInsteadOfCommas() {
        val reply = run("widget aggiungi xyz", SampleHost())
        assertEquals(listOf(Messages.widgetNotFound("xyz")) + sampleList, reply.texts())
    }

    @Test
    fun aggiungi_name_withSize_picksThatWidget() {
        run("widget aggiungi ricerca 2x1", SampleHost())
        assertEquals("g/.SearchSmall", store.board.slots.single().provider)
    }
}
