package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T2308 and T2313: the size and page forms of `widget`, from the parser to the board and the replies. */
class WidgetPagesCommandsTest {
    private fun slot(id: Int, w: Int, h: Int, page: Int) = WidgetSlot(id, "p$id.app/.W", heightDp = 100, span = CellSpan(w, h), page = page)

    /** Page 1: Uno 4x3 and Due 4x2 (full); page 2: Tre 4x2 and Quattro 2x2. */
    private val twoPages = WidgetBoard(listOf(slot(1, 4, 3, 0), slot(2, 4, 2, 0), slot(3, 4, 2, 1), slot(4, 2, 2, 1)))
    private val names = listOf("Uno", "Due", "Tre", "Quattro")

    private class Host(val providers: List<WidgetProvider>) : WidgetHost {
        val allocated = mutableListOf<Int>()
        override fun providers() = providers
        override fun allocate() = (allocated.size + 1).also { allocated += it }
        override fun bindIfAllowed(id: Int, provider: String) = true
        override fun needsConfigure(id: Int) = false
        override fun delete(id: Int) = Unit
        override fun isGone(slot: WidgetSlot) = false
        override fun hostedIds() = allocated.toSet()
    }

    private class Memory(override var board: WidgetBoard) : WidgetStore {
        override fun save(board: WidgetBoard): Boolean {
            this.board = board
            return true
        }
    }

    private fun controller(board: WidgetBoard, host: Host = Host(names.mapIndexed { i, n -> WidgetProvider(n, "p${i + 1}.app/.W", 100) })) =
        WidgetController(host, Memory(board))

    private fun run(line: String, widgets: WidgetController): Reply =
        WidgetCommands.reply((CommandParser.parse(line) as Command.Widget).action, widgets)

    private fun Reply.texts() = lines.map { it.text }

    // --- parser (T2308) ---

    @Test
    fun add_withASizeAfterTheName_readsTheSize() {
        assertEquals(Command.Widget(WidgetAction.Add("3", CellSpan(2, 2))), CommandParser.parse("widget aggiungi 3 2x2"))
        assertEquals(Command.Widget(WidgetAction.Add("meteo roma", CellSpan(4, 1))), CommandParser.parse("widget aggiungi meteo roma 4X1"))
    }

    @Test
    fun add_withASizeAlone_isAName() {
        assertEquals(Command.Widget(WidgetAction.Add("4x1", null)), CommandParser.parse("widget aggiungi 4x1"))
    }

    @Test
    fun add_withoutASize_isAsBefore() {
        assertEquals(Command.Widget(WidgetAction.Add("meteo", null)), CommandParser.parse("widget aggiungi meteo"))
        assertEquals(Command.Widget(WidgetAction.Add("3 99999999999x2", null)), CommandParser.parse("widget aggiungi 3 99999999999x2"))
    }

    @Test
    fun add_aSizeThatIsPartOfACatalogName_staysInTheName() {
        val parsed = CommandParser.parse("widget aggiungi ricerca 4x1") { listOf("Meteo", "Ricerca 4x1") }
        assertEquals(Command.Widget(WidgetAction.Add("ricerca 4x1", null)), parsed)
        val other = CommandParser.parse("widget aggiungi ricerca 2x1") { listOf("Meteo", "Ricerca 4x1") }
        assertEquals(Command.Widget(WidgetAction.Add("ricerca", CellSpan(2, 1))), other)
    }

    @Test
    fun catalogNames_areReadOnlyForALineWithASize() {
        var reads = 0
        val names = { reads++; listOf("Ricerca 4x1") }
        CommandParser.parse("widget aggiungi meteo", names)
        CommandParser.parse("widget rimuovi 1", names)
        CommandParser.parse("chrome", names)
        assertEquals(0, reads)
        CommandParser.parse("widget aggiungi meteo 2x2", names)
        assertEquals(1, reads)
    }

    @Test
    fun resize_readsNumberAndSizeAndRejectsTheRest() {
        assertEquals(Command.Widget(WidgetAction.Resize(null, null)), CommandParser.parse("widget dimensione"))
        assertEquals(Command.Widget(WidgetAction.Resize(2, null)), CommandParser.parse("widget dimensione 2"))
        assertEquals(Command.Widget(WidgetAction.Resize(2, CellSpan(4, 2))), CommandParser.parse("WIDGET Dimensione 2 4X2"))
        listOf("widget dimensione 4x2", "widget dimensione due", "widget dimensione 2 4x2 x", "widget dimensione 2 grande").forEach {
            assertEquals(it, Command.Unknown(it), CommandParser.parse(it))
        }
    }

    @Test
    fun move_needsNumberAndPage() {
        assertEquals(Command.Widget(WidgetAction.Move(3, 2)), CommandParser.parse("widget sposta 3 2"))
        listOf("widget sposta", "widget sposta 3", "widget sposta a b", "widget sposta 3 2 1", "widget sposta 3 2x2").forEach {
            assertEquals(it, Command.Unknown(it), CommandParser.parse(it))
        }
    }

    @Test
    fun theNewForms_followTheGateOfTheMicAndTheTap() {
        val waitsOnVoice = listOf("widget aggiungi meteo 2x2", "widget dimensione 2 4x2", "widget dimensione", "widget sposta 3 2")
        assertEquals(waitsOnVoice.map(VoiceAction::Fill), waitsOnVoice.map(VoiceGate::decide))
        assertTrue(TapRun.runsAtOnce("widget aggiungi 3 2x2"))
        assertFalse(TapRun.runsAtOnce("widget dimensione 2 4x2"))
        assertFalse(TapRun.runsAtOnce("widget sposta 3 2"))
    }

    // --- board (T2313) ---

    @Test
    fun move_toTheNextPage_createsIt() {
        val move = twoPages.move(3, 3) as WidgetMove.Moved
        assertEquals(3, move.page)
        assertEquals(listOf(listOf(1, 2), listOf(4), listOf(3)), move.board.pages().map { page -> page.map { it.appWidgetId } })
    }

    @Test
    fun move_theOnlyWidgetOfAPage_makesThatPageDisappear() {
        val board = WidgetBoard(listOf(slot(1, 4, 3, 0), slot(3, 4, 2, 1)))
        val move = board.move(1, 2) as WidgetMove.Moved
        assertEquals(1, move.page)
        assertEquals(listOf(listOf(3, 1)), move.board.pages().map { page -> page.map { it.appWidgetId } })
    }

    @Test
    fun move_toANewPageWhileLeavingAnEmptyOne_reportsThePageAfterTheShift() {
        val board = WidgetBoard(listOf(slot(1, 4, 3, 0), slot(3, 4, 2, 1)))
        val move = board.move(1, 3) as WidgetMove.Moved
        assertEquals(2, move.page)
        assertEquals(listOf(listOf(3), listOf(1)), move.board.pages().map { page -> page.map { it.appWidgetId } })
    }

    @Test
    fun move_beyondTheNextPage_saysWhichPagesExist() {
        assertEquals(WidgetMove.NoPage(twoPages.slots[2], 5, 3), twoPages.move(3, 5))
        assertEquals(WidgetMove.NoPage(twoPages.slots[2], 0, 3), twoPages.move(3, 0))
    }

    @Test
    fun move_toAPageWithoutRoom_isRefused() {
        assertEquals(WidgetMove.Full(twoPages.slots[2], 1), twoPages.move(3, 1))
    }

    @Test
    fun move_toTheSamePage_changesNothing() {
        assertEquals(WidgetMove.AlreadyThere(twoPages.slots[2], 2), twoPages.move(3, 2))
    }

    @Test
    fun move_aNumberThatIsNotThere_isOutOfRange() {
        assertEquals(WidgetMove.OutOfRange(5, 4), twoPages.move(5, 1))
        assertEquals(WidgetMove.OutOfRange(0, 4), twoPages.move(0, 1))
    }

    @Test
    fun move_intoAGap_putsTheWidgetAtTheEndOfThePageOrder() {
        val board = WidgetBoard(listOf(slot(1, 2, 2, 0), slot(2, 1, 1, 1), slot(3, 1, 1, 1)))
        val moved = (board.move(2, 1) as WidgetMove.Moved).board
        assertEquals(listOf(1, 2), moved.pages()[0].map { it.appWidgetId })
        val placed = GridSpec().layout(moved.pages()[0].map { it.span })!!
        assertEquals(Placement(2, 0, CellSpan(1, 1)), placed[1])
    }

    // --- replies ---

    @Test
    fun moveErrors_nameTheWidget() {
        val widgets = controller(twoPages)
        assertEquals(listOf("Tre: pagina 5 non esiste (1-3)"), run("widget sposta 3 5", widgets).texts())
        assertEquals(listOf("Tre: pagina 1 piena per un 4x2"), run("widget sposta 3 1", widgets).texts())
        assertEquals(listOf("Tre è già a pagina 2"), run("widget sposta 3 2", widgets).texts())
        assertEquals(listOf("nessun widget numero 9 (ce ne sono 4)"), run("widget sposta 9 1", widgets).texts())
    }

    @Test
    fun moveOutcome_ofADoneMove_namesTheWidgetAndThePage() {
        val move = twoPages.move(3, 3)
        assertEquals(listOf("Tre: spostato a pagina 3"), WidgetCommands.moveOutcome(move, "Tre").texts())
        assertEquals(listOf("Tre: spostato a pagina 3; ${Messages.NOT_SAVED}"), WidgetCommands.moveOutcome(move, "Tre", saved = false).texts())
    }

    @Test
    fun move_savesTheBoardWithTheWidgetOnTheNewPage() {
        val store = Memory(twoPages)
        val widgets = WidgetController(Host(names.mapIndexed { i, n -> WidgetProvider(n, "p${i + 1}.app/.W", 100) }), store)
        val reply = run("widget sposta 3 3", widgets)
        assertEquals(listOf("Tre: spostato a pagina 3"), reply.texts())
        assertEquals((twoPages.move(3, 3) as WidgetMove.Moved).board, store.board)
    }

    @Test
    fun moveRefused_leavesTheSavedBoardAsItWas() {
        val store = Memory(twoPages)
        val widgets = WidgetController(Host(names.mapIndexed { i, n -> WidgetProvider(n, "p${i + 1}.app/.W", 100) }), store)
        run("widget sposta 3 9", widgets)
        assertEquals(twoPages, store.board)
    }

    @Test
    fun rimuovi_withTwoPages_listsThemUnderHeadersWithContinuousNumbers() {
        val reply = run("widget rimuovi", controller(twoPages))
        assertEquals(listOf(Messages.WIDGETS_REMOVE_GUIDE, "pagina 1", "  1  Uno", "  2  Due", "pagina 2", "  3  Tre", "  4  Quattro"), reply.texts())
        assertEquals("widget rimuovi 3 ", reply.lines[5].action?.command)
        assertFalse(reply.lines[5].action!!.runsAtOnce)
    }

    @Test
    fun rimuovi_withOnePage_hasNoHeader() {
        val one = WidgetBoard(listOf(slot(1, 4, 2, 0), slot(2, 4, 2, 0)))
        assertEquals(listOf(Messages.WIDGETS_REMOVE_GUIDE, "1  Uno", "2  Due"), run("widget rimuovi", controller(one)).texts())
    }

    @Test
    fun addWithASizeThePlatformDoesNotAllow_isNotAddedAndAllocatesNothing() {
        val host = Host(names.mapIndexed { i, n -> WidgetProvider(n, "p${i + 1}.app/.W", 100) })
        val store = Memory(WidgetBoard())
        val reply = run("widget aggiungi uno 2x2", WidgetController(host, store))
        assertEquals(LineKind.ERROR, reply.lines.first().kind)
        assertEquals("dimensione 2x2 non ammessa per Uno", reply.texts().first())
        assertTrue(host.allocated.isEmpty())
        assertTrue(store.board.slots.isEmpty())
    }

    @Test
    fun resize_ofANumberThatIsNotThere_isAnErrorAndSavesNothing() {
        val store = Memory(twoPages)
        val reply = run("widget dimensione 9 4x2", WidgetController(Host(emptyList()), store))
        assertEquals(listOf("nessun widget numero 9 (1-4)"), reply.texts())
        assertNull(reply.effect)
        assertEquals(twoPages, store.board)
    }
}
