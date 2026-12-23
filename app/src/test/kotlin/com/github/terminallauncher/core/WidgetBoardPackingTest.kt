package com.github.terminallauncher.core

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetBoardPackingTest {
    private fun slot(id: Int, w: Int, h: Int, page: Int = 0) =
        WidgetSlot(id, "p/.$id", heightDp = 70 * h - 30, span = CellSpan(w, h), page = page)

    private fun assertEveryPagePacks(board: WidgetBoard, context: String) {
        board.pages().forEachIndexed { index, page ->
            assertNotNull("$context: page ${index + 1} does not pack: ${page.map { it.span }}", GridSpec().layout(page.map { it.span }))
        }
    }

    private fun ids(board: WidgetBoard): List<List<Int>> = board.pages().map { page -> page.map { it.appWidgetId } }

    @Test
    fun remove_whenFirstFitIsNotMonotone_keepsEveryPagePackable() {
        val full = WidgetBoard(listOf(slot(1, 1, 3), slot(2, 1, 4), slot(3, 4, 1), slot(4, 1, 4)))
        assertEveryPagePacks(full, "start")

        val removal = full.remove(2) as WidgetRemoval.Removed

        assertEveryPagePacks(removal.board, "after remove")
        assertEquals(listOf(listOf(1, 3), listOf(4)), ids(removal.board))
    }

    @Test
    fun resize_leavingAPageThatNoLongerPacks_keepsEveryPagePackable() {
        val full = WidgetBoard(listOf(slot(1, 1, 3), slot(2, 1, 4), slot(3, 4, 1), slot(4, 1, 4)))

        val result = full.resize(2, CellSpan(1, 1)) as WidgetResize.Resized

        assertEveryPagePacks(result.board, "after resize")
        assertEquals(setOf(1, 2, 3, 4), result.board.slots.map { it.appWidgetId }.toSet())
    }

    @Test
    fun randomOperations_neverLeaveAPageThatDoesNotPack() {
        val random = Random(20261223)
        var board = WidgetBoard()
        var nextId = 1
        repeat(600) { step ->
            val count = board.slots.size
            val number = random.nextInt(1, count + 2)
            val span = CellSpan(random.nextInt(1, 5), random.nextInt(1, 6))
            board = when (random.nextInt(4)) {
                0 -> board.add(slot(nextId, span.w, span.h)).also { nextId++ }
                1 -> (board.remove(number) as? WidgetRemoval.Removed)?.board ?: board
                2 -> (board.move(number, random.nextInt(1, board.pages().size + 2)) as? WidgetMove.Moved)?.board ?: board
                else -> (board.resize(number, span) as? WidgetResize.Resized)?.board ?: board
            }
            assertEveryPagePacks(board, "step $step")
            assertEquals("step $step: pages are consecutive", board.pages().indices.toList(), board.slots.map { it.page }.distinct())
        }
        assertTrue("the run exercised a populated board", board.slots.isNotEmpty())
    }

    @Test
    fun move_ofTheOnlyWidgetOfTheLastPageToTheNewPage_isAlreadyThere() {
        val board = WidgetBoard(listOf(slot(1, 4, 5), slot(2, 1, 1, page = 1)))

        val result = board.move(2, 3)

        assertEquals(WidgetMove.AlreadyThere(board.slots[1], 2), result)
    }

    @Test
    fun move_ofTheOnlyWidgetOfTheOnlyPageToTheNewPage_isAlreadyThere() {
        val board = WidgetBoard(listOf(slot(1, 2, 2)))

        assertEquals(WidgetMove.AlreadyThere(board.slots[0], 1), board.move(1, 2))
    }

    @Test
    fun move_ofAWidgetSharingTheLastPageToTheNewPage_stillMoves() {
        val board = WidgetBoard(listOf(slot(1, 1, 1), slot(2, 1, 1)))

        val result = board.move(2, 2) as WidgetMove.Moved

        assertEquals(2, result.page)
        assertEquals(listOf(listOf(1), listOf(2)), ids(result.board))
    }

    @Test
    fun resize_updatesTheLegacyHeightSoThe100BuildShowsTheNewSize() {
        val board = WidgetBoard(listOf(slot(1, 4, 2)))

        val resized = (board.resize(1, CellSpan(4, 3)) as WidgetResize.Resized).board
        val legacy = WidgetLegacyDecoder.decode(WidgetCodec.encode(resized)).single()

        assertEquals(180, legacy.heightDp)
        assertEquals(3, WidgetCells.fromDp(legacy.heightDp.toFloat()))
    }

    @Test
    fun resize_thatMovesTheWidget_alsoUpdatesTheLegacyHeight() {
        val board = WidgetBoard(listOf(slot(1, 4, 3), slot(2, 4, 2)))

        val result = board.resize(2, CellSpan(4, 4)) as WidgetResize.Resized
        val legacy = WidgetLegacyDecoder.decode(WidgetCodec.encode(result.board)).first { it.id == 2 }

        assertTrue(result.moved)
        assertEquals(250, legacy.heightDp)
    }

    @Test
    fun resize_toTheSameSpan_leavesTheLegacyHeightAlone() {
        val board = WidgetBoard(listOf(WidgetSlot(1, "p/.1", heightDp = 123, span = CellSpan(4, 2))))

        val resized = (board.resize(1, CellSpan(4, 2)) as WidgetResize.Resized).board

        assertEquals(123, resized.slots.single().heightDp)
    }
}
