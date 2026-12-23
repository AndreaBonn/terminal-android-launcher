package com.github.terminallauncher.core

import kotlin.math.ceil
import kotlin.math.floor

/** Which axes of a widget the user can resize (the provider's resizeMode, without Android constants). */
enum class ResizeMode(val horizontal: Boolean, val vertical: Boolean) {
    NONE(false, false),
    HORIZONTAL(true, false),
    VERTICAL(false, true),
    BOTH(true, true),
}

/**
 * What a provider declares about its size: the default span, minResize/maxResize in pixels (0 = not declared)
 * and the display density that converts them to dp.
 */
data class SizeLimits(
    val default: CellSpan,
    val minWidthPx: Int,
    val minHeightPx: Int,
    val maxWidthPx: Int,
    val maxHeightPx: Int,
    val resizeMode: ResizeMode,
    val density: Float,
)

/** The sizes a widget may be given on the grid. */
object WidgetSizes {
    // px / density = dp, then the same rule as WidgetCells (n = (dp + 30) / 70) so the "4x2" labels agree. The rule
    // is the legacy minWidth = 70n - 30; the current per-device table (73n - 16 dp on a Pixel) only explains why a
    // real cell is larger than that minimum: https://developer.android.com/develop/ui/views/appwidgets/layouts#anatomy_determining_size
    private const val CELL_SIZE_DP = 70f
    private const val CELL_OFFSET_DP = 30f

    // px = round(dp * density) and back can land a hair off a cell boundary; without a tolerance 110 dp could
    // round up to 3 cells.
    private const val TOLERANCE = 0.001f

    /** Default first, then every other allowed span by width then height ascending. */
    fun allowed(limits: SizeLimits, grid: GridSpec = GridSpec()): List<CellSpan> {
        val default = CellSpan(limits.default.w.coerceIn(1, grid.columns), limits.default.h.coerceIn(1, grid.rows))
        val widths = axis(default.w, limits.resizeMode.horizontal, limits.minWidthPx, limits.maxWidthPx, limits.density, grid.columns)
        val heights = axis(default.h, limits.resizeMode.vertical, limits.minHeightPx, limits.maxHeightPx, limits.density, grid.rows)
        val rest = widths.flatMap { w -> heights.map { h -> CellSpan(w, h) } }.filter { it != default }
        return listOf(default) + rest
    }

    private fun axis(default: Int, resizable: Boolean, minPx: Int, maxPx: Int, density: Float, limit: Int): List<Int> {
        if (!resizable) return listOf(default)
        val lo = if (minPx <= 0) 1 else ceil(cells(minPx, density) - TOLERANCE).toInt().coerceIn(1, limit)
        val hi = if (maxPx <= 0) limit else floor(cells(maxPx, density) + TOLERANCE).toInt().coerceIn(1, limit)
        return (lo..maxOf(lo, hi)).toList()
    }

    private fun cells(px: Int, density: Float): Float = (px / density + CELL_OFFSET_DP) / CELL_SIZE_DP
}
