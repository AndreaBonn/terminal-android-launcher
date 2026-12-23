package com.github.terminallauncher.core

/** Size of a widget in grid cells. */
data class CellSpan(val w: Int, val h: Int)

/** A widget's top-left cell and its size. */
data class Placement(val col: Int, val row: Int, val span: CellSpan)

/** The fixed grid of one widget page. */
data class GridSpec(val columns: Int = 4, val rows: Int = 5) {
    /**
     * Places each span, in order, on the first free position in reading order (row, then column).
     * Returns null when any span does not fit.
     */
    fun layout(spans: List<CellSpan>): List<Placement>? {
        val taken = Array(rows) { BooleanArray(columns) }
        val placements = ArrayList<Placement>(spans.size)
        for (span in spans) {
            val spot = firstFree(taken, span) ?: return null
            for (r in spot.second until spot.second + span.h) {
                for (c in spot.first until spot.first + span.w) taken[r][c] = true
            }
            placements += Placement(spot.first, spot.second, span)
        }
        return placements
    }

    /** True when [span] still fits after [spans] are laid out. */
    fun fits(spans: List<CellSpan>, span: CellSpan): Boolean = layout(spans + span) != null

    /** Index of the first page where [span] fits, or the index of a new page after the last one. */
    fun firstPageWithRoom(pages: List<List<CellSpan>>, span: CellSpan): Int =
        pages.indexOfFirst { fits(it, span) }.takeIf { it >= 0 } ?: pages.size

    private fun firstFree(taken: Array<BooleanArray>, span: CellSpan): Pair<Int, Int>? {
        if (span.w < 1 || span.h < 1 || span.w > columns || span.h > rows) return null
        for (row in 0..rows - span.h) {
            for (col in 0..columns - span.w) {
                if (isFree(taken, col, row, span)) return col to row
            }
        }
        return null
    }

    private fun isFree(taken: Array<BooleanArray>, col: Int, row: Int, span: CellSpan): Boolean =
        (row until row + span.h).all { r -> (col until col + span.w).none { c -> taken[r][c] } }
}
