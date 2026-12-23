package com.github.terminallauncher.core

/**
 * Default size of a widget in home-screen grid cells when the provider does not declare it (before API 31, or
 * without targetCellWidth/Height). Legacy rule: minWidth = 70 * n - 30 dp, so n = (dp + 30) / 70, at least 1. The
 * current docs give only a per-device table (1x1 57dp, 2x1 130dp, 3x1 203dp, 4x1 276dp wide), which this maps back
 * to 1..4: https://developer.android.com/develop/ui/views/appwidgets/layouts#anatomy_determining_size
 */
object WidgetCells {
    private const val CELL_SIZE_DP = 70
    private const val CELL_OFFSET_DP = 30

    fun fromDp(dp: Float): Int = ((dp + CELL_OFFSET_DP) / CELL_SIZE_DP).toInt().coerceAtLeast(1)

    /** Inverse of [fromDp]: the 1.0.0 height of [cells] rows, so that `fromDp(heightDpOf(n)) == n`. */
    fun heightDpOf(cells: Int): Int = CELL_SIZE_DP * cells - CELL_OFFSET_DP

    /** "4x2": width by height, as the widget list shows it next to duplicate names. */
    fun label(width: Int, height: Int): String = "${width}x$height"
}
