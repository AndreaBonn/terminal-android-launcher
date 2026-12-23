package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T2310 and T2311: choosing the size when adding a widget, `widget dimensione`, and the widget named on removal. */
class WidgetSizeFlowTest {
    /** Resizable both ways from 2x2: 1x1 to 2x2 (px = dp at density 1, cells = (px + 30) / 70). */
    private val resizable = SizeLimits(CellSpan(2, 2), 40, 40, 110, 110, ResizeMode.BOTH, 1f)
    private val fixed = SizeLimits(CellSpan(4, 1), 0, 0, 0, 0, ResizeMode.NONE, 1f)
    private val roomy = SizeLimits(CellSpan(2, 2), 40, 40, 0, 0, ResizeMode.BOTH, 1f)

    private val meteo = WidgetProvider("Meteo", "meteo/.W", 100, appLabel = "Google", limits = resizable, defaultSpan = CellSpan(2, 2))
    private val ricerca = WidgetProvider("Ricerca", "search/.W", 100, appLabel = "Google", limits = fixed, defaultSpan = CellSpan(4, 1))
    private val orologio = WidgetProvider("Orologio", "clock/.W", 100, appLabel = "Orologio", limits = roomy, defaultSpan = CellSpan(2, 2))

    private class Host(val providers: List<WidgetProvider>) : WidgetHost {
        val live = mutableSetOf<Int>()
        var allocations = 0
        override fun providers() = providers
        override fun allocate() = (++allocations).also { live += it }
        override fun bindIfAllowed(id: Int, provider: String) = true
        override fun needsConfigure(id: Int) = false
        override fun delete(id: Int) {
            live -= id
        }
        override fun isGone(slot: WidgetSlot) = false
        override fun hostedIds() = live.toSet()
    }

    private class Memory(override var board: WidgetBoard) : WidgetStore {
        override fun save(board: WidgetBoard): Boolean {
            this.board = board
            return true
        }
    }

    private val host = Host(listOf(meteo, ricerca, orologio))

    private fun widgets(board: WidgetBoard = WidgetBoard()): Pair<WidgetController, Memory> {
        val store = Memory(board)
        return WidgetController(host, store) to store
    }

    private fun run(line: String, widgets: WidgetController): Reply {
        val action = (CommandParser.parse(line) { widgets.catalog().entries.map { it.name } } as Command.Widget).action
        return WidgetCommands.reply(action, widgets)
    }

    private fun Reply.texts() = lines.map { it.text }

    private fun slot(id: Int, provider: WidgetProvider, w: Int, h: Int, page: Int) =
        WidgetSlot(id, provider.component, heightDp = 100, span = CellSpan(w, h), page = page)

    // Catalog order: Meteo (Google) 1, Ricerca (Google) 2, Orologio 3 -> by app then label: Google/Meteo, Google/Ricerca, Orologio/Orologio
    private val meteoNumber get() = widgets().first.catalog().entries.first { it.provider === meteo }.number
    private val ricercaNumber get() = widgets().first.catalog().entries.first { it.provider === ricerca }.number

    // --- T2310 ---

    @Test
    fun add_withSeveralSizes_listsThemAndAllocatesNothing() {
        val (controller, store) = widgets()
        val reply = run("widget aggiungi $meteoNumber", controller)
        assertEquals(
            listOf("dimensione di Meteo (Google):", "1  2x2 (predefinita)", "2  1x1", "3  1x2", "4  2x1"),
            reply.texts(),
        )
        assertEquals("widget aggiungi $meteoNumber 2x2", reply.lines[1].action?.command)
        assertEquals("widget aggiungi $meteoNumber 1x1", reply.lines[2].action?.command)
        assertTrue(reply.lines.drop(1).all { it.action?.runsAtOnce == true })
        assertEquals(0, host.allocations)
        assertTrue(store.board.slots.isEmpty())
    }

    @Test
    fun add_byNameWithSeveralSizes_listsThemToo() {
        val reply = run("widget aggiungi meteo", widgets().first)
        assertEquals("dimensione di Meteo (Google):", reply.texts().first())
        assertEquals(0, host.allocations)
    }

    @Test
    fun add_withAnAllowedSize_savesTheSlotWithThatSpan() {
        val (controller, store) = widgets()
        run("widget aggiungi $meteoNumber 1x2", controller)
        assertEquals(CellSpan(1, 2), store.board.slots.single().span)
        assertEquals(1, host.allocations)
    }

    @Test
    fun add_byNameWithAnAllowedSize_savesTheSlotWithThatSpan() {
        val (controller, store) = widgets()
        val reply = run("widget aggiungi meteo 2x1", controller)
        assertEquals(listOf("widget aggiunto: Meteo (Google)"), reply.texts())
        assertEquals(CellSpan(2, 1), store.board.slots.single().span)
    }

    @Test
    fun add_withASizeThatIsNotAllowed_failsAndListsTheAllowedOnes() {
        val (controller, store) = widgets()
        val reply = run("widget aggiungi $meteoNumber 2x3", controller)
        assertEquals("dimensione 2x3 non ammessa per Meteo (Google)", reply.texts().first())
        assertEquals(LineKind.ERROR, reply.lines.first().kind)
        assertEquals("dimensione di Meteo (Google):", reply.texts()[1])
        assertEquals(0, host.allocations)
        assertEquals(emptySet<Int>(), host.hostedIds())
        assertTrue(store.board.slots.isEmpty())
    }

    @Test
    fun add_withAOversizedSize_isNotAllowed() {
        val reply = run("widget aggiungi $meteoNumber 9x9", widgets().first)
        assertEquals("dimensione 9x9 non ammessa per Meteo (Google)", reply.texts().first())
    }

    @Test
    fun add_withOneSize_keepsTheFlowOfToday() {
        val (controller, store) = widgets()
        val reply = run("widget aggiungi $ricercaNumber", controller)
        assertEquals(listOf("aggiungo: Ricerca (Google)", "widget aggiunto: Ricerca (Google)"), reply.texts())
        assertEquals(CellSpan(4, 1), store.board.slots.single().span)
    }

    @Test
    fun add_withTheOnlySizeTyped_isAddedAtOnce() {
        val (controller, store) = widgets()
        run("widget aggiungi ricerca 4x1", controller)
        assertEquals(CellSpan(4, 1), store.board.slots.single().span)
    }

    @Test
    fun add_withAnUnknownNameAndASize_listsTheWidgetsAndAllocatesNothing() {
        val reply = run("widget aggiungi nessuno 2x2", widgets().first)
        assertEquals(LineKind.ERROR, reply.lines.first().kind)
        assertEquals(0, host.allocations)
    }

    @Test
    fun add_aSizeThatDoesNotFitTheFirstPage_goesToTheFirstPageWithRoom() {
        val board = WidgetBoard(listOf(slot(11, orologio, 4, 5, 0), slot(12, orologio, 2, 2, 1)))
        val (controller, store) = widgets(board)
        run("widget aggiungi $meteoNumber 2x2", controller)
        assertEquals(1, store.board.slots.last { it.provider == meteo.component }.page)
    }

    // --- T2311 ---

    /** Page 1: Meteo 2x2 (id 1), Orologio 2x2 (id 2) and Ricerca 4x1 (id 3); the clock is the second widget. */
    private val twoOnOnePage get() = WidgetBoard(listOf(slot(1, meteo, 2, 2, 0), slot(2, orologio, 2, 2, 0), slot(3, ricerca, 4, 1, 0)))

    @Test
    fun dimensione_withoutASize_listsTheAllowedOnesWaitingForEnter() {
        val reply = run("widget dimensione 2", widgets(twoOnOnePage).first)
        assertEquals("dimensione di Orologio:", reply.texts().first())
        assertTrue(reply.texts()[1].endsWith("2x2 (predefinita)"))
        val rows = reply.lines.drop(1)
        assertTrue(rows.size > 1)
        assertTrue(rows.all { it.action != null && !it.action!!.runsAtOnce })
        assertEquals("widget dimensione 2 2x2", rows.first().action?.command)
    }

    @Test
    fun dimensione_thatStillFits_staysOnItsPage() {
        val (controller, store) = widgets(twoOnOnePage)
        val reply = run("widget dimensione 2 1x1", controller)
        assertEquals(listOf("Orologio: 1x1"), reply.texts())
        assertEquals(CellSpan(1, 1), store.board.slots.single { it.appWidgetId == 2 }.span)
        assertEquals(0, store.board.slots.single { it.appWidgetId == 2 }.page)
    }

    @Test
    fun dimensione_thatNoLongerFits_movesToTheFirstPageWithRoomAndSaysSo() {
        val (controller, store) = widgets(twoOnOnePage)
        val reply = run("widget dimensione 2 4x4", controller)
        assertEquals(listOf("Orologio: 4x4, spostato a pagina 2"), reply.texts())
        val moved = store.board.slots.single { it.appWidgetId == 2 }
        assertEquals(CellSpan(4, 4), moved.span)
        assertEquals(1, moved.page)
        assertEquals(listOf(listOf(1, 3), listOf(2)), store.board.pages().map { page -> page.map { it.appWidgetId } })
    }

    @Test
    fun dimensione_thatNoLongerFits_prefersAnExistingPageWithRoom() {
        val board = WidgetBoard(listOf(slot(1, meteo, 2, 2, 0), slot(2, orologio, 2, 2, 0), slot(4, meteo, 1, 1, 1)))
        val (controller, store) = widgets(board)
        val reply = run("widget dimensione 2 4x4", controller)
        assertEquals(listOf("Orologio: 4x4, spostato a pagina 2"), reply.texts())
        assertEquals(2, store.board.pages().size)
    }

    @Test
    fun dimensione_notAllowed_failsNamingTheWidgetAndKeepsTheBoard() {
        val (controller, store) = widgets(twoOnOnePage)
        val reply = run("widget dimensione 1 4x4", controller)
        assertEquals("dimensione 4x4 non ammessa per Meteo (Google)", reply.texts().first())
        assertEquals(LineKind.ERROR, reply.lines.first().kind)
        assertEquals(twoOnOnePage, store.board)
    }

    @Test
    fun dimensione_numberOutOfRange_saysTheValidRange() {
        val (controller, store) = widgets(twoOnOnePage)
        val reply = run("widget dimensione 9 2x2", controller)
        assertEquals(listOf("nessun widget numero 9 (1-3)"), reply.texts())
        assertEquals(LineKind.ERROR, reply.lines.first().kind)
        assertEquals(twoOnOnePage, store.board)
        assertEquals(listOf("nessun widget numero 9 (1-3)"), run("widget dimensione 9", controller).texts())
    }

    @Test
    fun dimensione_alone_listsThePanelWaitingForEnter() {
        val reply = run("widget dimensione", widgets(twoOnOnePage).first)
        assertEquals(Messages.WIDGETS_RESIZE_GUIDE, reply.texts().first())
        assertEquals(listOf("1  Meteo (Google)", "2  Orologio", "3  Ricerca (Google)"), reply.texts().drop(1))
        assertTrue(reply.lines.drop(1).all { !it.action!!.runsAtOnce })
        assertEquals("widget dimensione 2", reply.lines[2].action?.command?.trim())
        assertNull(reply.effect)
    }

    @Test
    fun dimensione_alone_onAnEmptyPanel_saysThereAreNone() {
        assertEquals(listOf(Messages.WIDGETS_NONE), run("widget dimensione", widgets().first).texts())
    }

    @Test
    fun dimensione_whenTheBoardCannotBeSaved_warns() {
        val store = object : WidgetStore {
            override var board = twoOnOnePage
            override fun save(board: WidgetBoard) = false
        }
        val reply = run("widget dimensione 2 1x1", WidgetController(host, store))
        assertEquals(listOf("Orologio: 1x1; ${Messages.NOT_SAVED}"), reply.texts())
    }

    @Test
    fun rimuovi_namesTheWidgetItRemoved() {
        val (controller, store) = widgets(twoOnOnePage)
        assertEquals(listOf("Orologio: tolto"), run("widget rimuovi 2", controller).texts())
        assertEquals(listOf(1, 3), store.board.slots.map { it.appWidgetId })
        assertEquals(listOf("Meteo (Google): tolto"), run("widget rimuovi 1", controller).texts())
    }
}
