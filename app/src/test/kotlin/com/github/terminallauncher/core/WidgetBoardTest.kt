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
}
