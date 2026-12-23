package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetBoardTest {
    private val clock = WidgetSlot(appWidgetId = 7, provider = "com.deskclock/.Digital", heightDp = 120)
    private val maps = WidgetSlot(appWidgetId = 9, provider = "com.maps/.Search", heightDp = 80)

    @Test
    fun add_appendsInOrder() {
        assertEquals(listOf(clock, maps), WidgetBoard().add(clock).add(maps).slots)
    }

    @Test
    fun remove_byOneBasedNumber() {
        val result = WidgetBoard().add(clock).add(maps).remove(1)
        assertEquals(WidgetRemoval.Removed(WidgetBoard(listOf(maps)), clock), result)
    }

    @Test
    fun remove_outOfRange_isRefused() {
        assertEquals(WidgetRemoval.OutOfRange, WidgetBoard().add(clock).remove(2))
        assertEquals(WidgetRemoval.OutOfRange, WidgetBoard().add(clock).remove(0))
    }

    @Test
    fun codec_roundTrip() {
        val board = WidgetBoard().add(clock).add(maps)
        assertEquals(board, WidgetCodec.decode(WidgetCodec.encode(board)))
    }

    @Test
    fun parser_widgetCommands() {
        assertEquals(Command.Widget(WidgetAction.Toggle), CommandParser.parse("widget"))
        assertEquals(Command.Widget(WidgetAction.Add(null)), CommandParser.parse("widget aggiungi"))
        assertEquals(Command.Widget(WidgetAction.Add("orologio")), CommandParser.parse("widget aggiungi orologio"))
        assertEquals(Command.Widget(WidgetAction.Remove(2)), CommandParser.parse("widget rimuovi 2"))
        assertEquals(Command.Unknown("widget rimuovi due"), CommandParser.parse("widget rimuovi due"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_malformedJson_isACorruptFile() {
        WidgetCodec.decode("{ no")
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_slotWithoutHeight_isACorruptFile() {
        WidgetCodec.decode("""{"slots":[{"id":1,"provider":"clock/.Digital"}]}""")
    }

    private fun fixture(): String =
        checkNotNull(javaClass.getResource("/widgets-1.0.0.json")) { "fixture missing" }.readText()

    @Test
    fun decode_release100File_keepsTheThreeWidgetsInOrder() {
        val slots = WidgetCodec.decode(fixture()).slots
        assertEquals(listOf(7, 9, 12), slots.map { it.appWidgetId })
        assertEquals(
            listOf("com.deskclock/.Digital", "com.maps/.Search", "com.weather/.Forecast"),
            slots.map { it.provider },
        )
    }

    @Test
    fun fixture_isWhatTheCurrentEncoderWrites() {
        val board = WidgetCodec.decode(fixture())
        assertEquals(board, WidgetCodec.decode(WidgetCodec.encode(board)))
        assertEquals(
            listOf(LegacyWidget(7, "com.deskclock/.Digital", 120), LegacyWidget(9, "com.maps/.Search", 80), LegacyWidget(12, "com.weather/.Forecast", 200)),
            WidgetLegacyDecoder.decode(WidgetCodec.encode(board)),
        )
    }

    @Test
    fun legacyDecoder_readsTheRelease100Fixture() {
        assertEquals(listOf(7, 9, 12), WidgetLegacyDecoder.decode(fixture()).map { it.id })
    }

    private fun slot(id: Int, w: Int, h: Int, page: Int) =
        WidgetSlot(appWidgetId = id, provider = "p/.W$id", heightDp = 70 * h - 30, span = CellSpan(w, h), page = page)

    @Test
    fun decode_release100File_getsFullWidthSpansAndPackedPages() {
        val slots = WidgetCodec.decode(fixture()).slots
        assertEquals(listOf(CellSpan(4, 2), CellSpan(4, 1), CellSpan(4, 3)), slots.map { it.span })
        assertEquals(listOf(0, 0, 1), slots.map { it.page })
        assertEquals(listOf(listOf(7, 9), listOf(12)), WidgetCodec.decode(fixture()).pages().map { p -> p.map { it.appWidgetId } })
    }

    @Test
    fun decode_release100File_clampsAnOversizedHeightToTheGrid() {
        val text = """{"widgets":[{"id":1,"provider":"a/.W","heightDp":2000}]}"""
        assertEquals(CellSpan(4, 5), WidgetCodec.decode(text).slots.single().span)
    }

    @Test
    fun codec_version2_roundTripKeepsSpansAndPages() {
        val board = WidgetBoard(listOf(slot(1, 2, 2, 0), slot(2, 2, 2, 0), slot(3, 4, 5, 1)))
        assertEquals(board, WidgetCodec.decode(WidgetCodec.encode(board)))
    }

    @Test
    fun encode_writesVersion2KeysAndStillTheLegacyHeight() {
        val written = org.json.JSONObject(WidgetCodec.encode(WidgetBoard(listOf(slot(1, 2, 3, 0)))))
        assertEquals(2, written.getInt("version"))
        val item = written.getJSONArray("widgets").getJSONObject(0)
        assertEquals(listOf(2, 3, 0, 180), listOf(item.getInt("w"), item.getInt("h"), item.getInt("page"), item.getInt("heightDp")))
    }

    @Test
    fun encode_outputIsReadableByTheRelease100Decoder() {
        val board = WidgetBoard(listOf(slot(1, 2, 2, 0), slot(3, 4, 5, 1)))
        val legacy = WidgetLegacyDecoder.decode(WidgetCodec.encode(board))
        assertEquals(listOf(1, 3), legacy.map { it.id })
        assertEquals(listOf("p/.W1", "p/.W3"), legacy.map { it.provider })
    }

    @Test
    fun migratedFile_writtenBackIsReadableByTheRelease100Decoder() {
        val legacy = WidgetLegacyDecoder.decode(WidgetCodec.encode(WidgetCodec.decode(fixture())))
        assertEquals(listOf(7, 9, 12), legacy.map { it.id })
        assertEquals(listOf("com.deskclock/.Digital", "com.maps/.Search", "com.weather/.Forecast"), legacy.map { it.provider })
    }

    @Test
    fun decode_version2WithGapsInPages_isCompactedFromZero() {
        val text = """{"version":2,"widgets":[
            {"id":1,"provider":"a/.W","w":4,"h":1,"page":7,"heightDp":40}]}"""
        assertEquals(listOf(0), WidgetCodec.decode(text).slots.map { it.page })
        val gaps = """{"version":2,"widgets":[
            {"id":1,"provider":"a/.W","w":4,"h":1,"page":7,"heightDp":40},
            {"id":2,"provider":"a/.W","w":4,"h":1,"page":0,"heightDp":40},
            {"id":3,"provider":"a/.W","w":4,"h":1,"page":3,"heightDp":40}]}"""
        val board = WidgetCodec.decode(gaps)
        assertEquals(listOf(2, 3, 1), board.slots.map { it.appWidgetId })
        assertEquals(listOf(0, 1, 2), board.slots.map { it.page })
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_version2SlotWithoutSpan_isACorruptFile() {
        WidgetCodec.decode("""{"version":2,"widgets":[{"id":1,"provider":"a/.W","page":0,"heightDp":40}]}""")
    }

    @Test
    fun add_goesToTheFirstPageWithRoom() {
        val full = WidgetBoard(listOf(slot(1, 4, 5, 0), slot(2, 4, 2, 1)))
        val added = full.add(slot(3, 4, 3, 0))
        assertEquals(listOf(listOf(1), listOf(2, 3)), added.pages().map { p -> p.map { it.appWidgetId } })
        assertEquals(listOf(1, 2, 3), added.slots.map { it.appWidgetId })
    }

    @Test
    fun add_whenNoPageHasRoom_opensANewPage() {
        val added = WidgetBoard(listOf(slot(1, 4, 5, 0))).add(slot(2, 1, 1, 0))
        assertEquals(listOf(0, 1), added.slots.map { it.page })
    }

    @Test
    fun add_ignoresThePageTheCallerPutOnTheSlot() {
        val added = WidgetBoard().add(slot(1, 2, 2, 9))
        assertEquals(listOf(0), added.slots.map { it.page })
    }

    @Test
    fun remove_lastWidgetOfAPage_makesLaterPagesScaleDown() {
        val board = WidgetBoard(listOf(slot(1, 4, 5, 0), slot(2, 4, 5, 1), slot(3, 4, 5, 2)))
        val removed = (board.remove(2) as WidgetRemoval.Removed).board
        assertEquals(listOf(1, 3), removed.slots.map { it.appWidgetId })
        assertEquals(listOf(0, 1), removed.slots.map { it.page })
    }

    @Test
    fun remove_numbersAreGlobalInPageThenOrder() {
        val board = WidgetBoard(listOf(slot(1, 4, 5, 0), slot(2, 2, 2, 1), slot(3, 2, 2, 1)))
        assertEquals(3, (board.remove(3) as WidgetRemoval.Removed).slot.appWidgetId)
    }

    @Test
    fun pages_ofAnEmptyBoard_isEmpty() {
        assertEquals(emptyList<List<WidgetSlot>>(), WidgetBoard().pages())
    }
}
