package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `widget stato`: the migration signal of assets/plan.md, same text as scripts/widgets_status.sh. */
class WidgetStatusTest {
    private class FakeHost : WidgetHost {
        override fun providers() = emptyList<WidgetProvider>()
        override fun allocate() = 1
        override fun bindIfAllowed(id: Int, provider: String) = true
        override fun needsConfigure(id: Int) = false
        override fun delete(id: Int) = Unit
        override fun isGone(slot: WidgetSlot) = false
        override fun hostedIds() = emptySet<Int>()
    }

    private class MemoryWidgets(override var board: WidgetBoard, override val format: Int = WidgetCodec.CURRENT_FORMAT) : WidgetStore {
        override fun save(board: WidgetBoard): Boolean {
            this.board = board
            return true
        }
    }

    private fun slot(id: Int, page: Int) = WidgetSlot(id, "pkg$id/.Provider", 70, CellSpan(4, 1), page)

    private fun status(board: WidgetBoard, format: Int = WidgetCodec.CURRENT_FORMAT): List<String> =
        WidgetCommands.reply(WidgetAction.Status, WidgetController(FakeHost(), MemoryWidgets(board, format))).lines.map { it.text }

    @Test
    fun parse_widgetStato_isStatus_caseInsensitive() {
        assertEquals(Command.Widget(WidgetAction.Status), CommandParser.parse("widget stato"))
        assertEquals(Command.Widget(WidgetAction.Status), CommandParser.parse("WIDGET Stato"))
    }

    @Test
    fun parse_widgetStatoWithAnArgument_isUnknown() {
        assertTrue(CommandParser.parse("widget stato 2") is Command.Unknown)
    }

    @Test
    fun status_countsWidgetsAndPages_inFormat2() {
        val board = WidgetBoard(listOf(slot(1, 0), slot(2, 0), slot(3, 1)))
        assertEquals(listOf("3 widget, 2 pagine, formato 2"), status(board))
    }

    @Test
    fun status_emptyBoard_saysNothingIsSaved() {
        assertEquals(listOf("nessun widget salvato"), status(WidgetBoard()))
    }

    /** A 1.0.0 file is still on disk until the next save: the script prints one page and format 1 for it. */
    @Test
    fun status_boardStillSavedInFormat1_printsFormat1_andOnePage() {
        val board = WidgetCodec.decode("""{"widgets":[{"id":1,"provider":"a/.W","heightDp":70},{"id":2,"provider":"b/.W","heightDp":400}]}""")
        assertTrue(board.pages().size > 1)
        assertEquals(listOf("2 widget, 1 pagine, formato 1"), status(board, format = 1))
    }

    @Test
    fun status_neverNamesAProvider() {
        assertFalse(status(WidgetBoard(listOf(slot(1, 0)))).single().contains("pkg1"))
    }

    @Test
    fun formatOf_readsTheVersionOfTheFile() {
        assertEquals(1, WidgetCodec.formatOf("""{"widgets":[]}"""))
        assertEquals(2, WidgetCodec.formatOf(WidgetCodec.encode(WidgetBoard(listOf(slot(1, 0))))))
    }

    @Test
    fun status_isReadOnly_runsAtOnce_butPurgeStillWaits() {
        assertTrue(QuickRun.runsAtOnce("widget stato"))
        assertTrue(TapRun.runsAtOnce("widget stato"))
        assertFalse(QuickRun.runsAtOnce("widget pulisci"))
        assertEquals(VoiceAction.Run("widget stato"), VoiceGate.decide("widget stato"))
    }

    @Test
    fun status_hasAHelpEntry() {
        assertTrue(HELP_TABLE.first { it.name == CommandNames.WIDGET }.examples.contains("widget stato"))
    }
}
