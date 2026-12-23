package com.github.terminallauncher.core

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetGridTest {
    private val grid = GridSpec()

    private fun span(w: Int, h: Int) = CellSpan(w, h)

    @Test
    fun spec_defaultsTo4x5() {
        assertEquals(4, grid.columns)
        assertEquals(5, grid.rows)
    }

    @Test
    fun layout_empty_isEmpty() {
        assertEquals(emptyList<Placement>(), grid.layout(emptyList()))
    }

    @Test
    fun layout_twoSquaresThenWide_fillFirstFreeCells() {
        val spans = listOf(span(2, 2), span(2, 2), span(4, 2))
        val result = grid.layout(spans)
        assertEquals(
            listOf(Placement(0, 0, span(2, 2)), Placement(2, 0, span(2, 2)), Placement(0, 2, span(4, 2))),
            result,
        )
    }

    @Test
    fun layout_fullPageThenOneCell_doesNotFit() {
        assertNull(grid.layout(listOf(span(4, 5), span(1, 1))))
    }

    @Test
    fun layout_threeWideThenTwoWide_secondGoesToRowOne() {
        val result = grid.layout(listOf(span(3, 1), span(2, 1)))
        assertEquals(listOf(Placement(0, 0, span(3, 1)), Placement(0, 1, span(2, 1))), result)
    }

    @Test
    fun layout_exactlyFullPage_fits() {
        assertEquals(1, grid.layout(listOf(span(4, 5)))?.size)
    }

    @Test
    fun layout_widgetWiderOrTallerThanGrid_doesNotFit() {
        assertNull(grid.layout(listOf(span(5, 1))))
        assertNull(grid.layout(listOf(span(1, 6))))
    }

    @Test
    fun layout_smallWidgetFillsHoleLeftByEarlierOnes() {
        val result = grid.layout(listOf(span(3, 1), span(2, 1), span(1, 1)))
        assertEquals(Placement(3, 0, span(1, 1)), result?.get(2))
    }

    @Test
    fun fits_addsToExistingSpans() {
        assertTrue(grid.fits(listOf(span(4, 4)), span(4, 1)))
        assertTrue(!grid.fits(listOf(span(4, 4)), span(4, 2)))
        assertTrue(!grid.fits(emptyList(), span(5, 1)))
    }

    @Test
    fun firstPageWithRoom_picksFirstPageThatFits() {
        val pages = listOf(listOf(span(4, 5)), listOf(span(4, 4)), emptyList())
        assertEquals(1, grid.firstPageWithRoom(pages, span(4, 1)))
        assertEquals(2, grid.firstPageWithRoom(pages, span(4, 2)))
    }

    @Test
    fun firstPageWithRoom_allFull_returnsNewPageIndex() {
        val pages = listOf(listOf(span(4, 5)), listOf(span(4, 5)))
        assertEquals(2, grid.firstPageWithRoom(pages, span(1, 1)))
        assertEquals(0, grid.firstPageWithRoom(emptyList(), span(1, 1)))
    }

    @Test
    fun layout_randomSequences_neverOverlapNorLeaveTheGrid() {
        val random = Random(20261223L)
        var placed = 0
        repeat(500) {
            val spans = buildList {
                repeat(random.nextInt(8) + 1) { add(span(random.nextInt(4) + 1, random.nextInt(5) + 1)) }
            }
            val result = grid.layout(spans) ?: return@repeat
            placed++
            assertEquals(spans, result.map { it.span })
            val used = HashSet<Pair<Int, Int>>()
            result.forEach { p ->
                assertTrue(p.col >= 0 && p.row >= 0)
                assertTrue(p.col + p.span.w <= 4 && p.row + p.span.h <= 5)
                for (c in p.col until p.col + p.span.w) for (r in p.row until p.row + p.span.h) {
                    assertTrue("overlap at $c,$r in $spans", used.add(c to r))
                }
            }
        }
        assertTrue("too few sequences fit: $placed", placed > 100)
    }
}
