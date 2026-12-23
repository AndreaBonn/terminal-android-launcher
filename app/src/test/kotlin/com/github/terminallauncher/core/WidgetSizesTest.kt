package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSizesTest {
    private val density = 2f

    private fun limits(
        default: CellSpan = CellSpan(2, 2),
        minDp: Int = 40,
        minHeightDp: Int = minDp,
        maxWidthDp: Int = 0,
        maxHeightDp: Int = 0,
        mode: ResizeMode = ResizeMode.BOTH,
    ) = SizeLimits(
        default = default,
        minWidthPx = minDp * 2,
        minHeightPx = minHeightDp * 2,
        maxWidthPx = maxWidthDp * 2,
        maxHeightPx = maxHeightDp * 2,
        resizeMode = mode,
        density = density,
    )

    @Test
    fun allowed_notResizable_isOnlyTheDefault() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(4, 1), mode = ResizeMode.NONE))
        assertEquals(listOf(CellSpan(4, 1)), sizes)
    }

    @Test
    fun allowed_resizableBoth_fillsTheWholeGridDefaultFirst() {
        val sizes = WidgetSizes.allowed(limits())
        assertEquals(20, sizes.size)
        assertEquals(CellSpan(2, 2), sizes.first())
        assertEquals(CellSpan(1, 1), sizes[1])
        assertEquals(CellSpan(4, 5), sizes.last())
        assertEquals(20, sizes.toSet().size)
    }

    @Test
    fun allowed_minWidth111Dp_roundsUpToThreeCells() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(3, 2), minDp = 111, minHeightDp = 40))
        assertTrue(sizes.all { it.w >= 3 })
        assertTrue(sizes.any { it.w == 3 } && sizes.any { it.w == 4 })
    }

    @Test
    fun allowed_minWidthExactlyOnACellBoundary_isNotRoundedUp() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(2, 2), minDp = 110, minHeightDp = 40))
        assertEquals(2, sizes.minOf { it.w })
    }

    @Test
    fun allowed_maxWidth180Dp_roundsDownToThreeCells() {
        val sizes = WidgetSizes.allowed(limits(maxWidthDp = 180))
        assertEquals(3, sizes.maxOf { it.w })
        assertTrue(sizes.any { it.w == 3 })
    }

    @Test
    fun allowed_maxWidthJustBelowABoundary_roundsDown() {
        val sizes = WidgetSizes.allowed(limits(maxWidthDp = 179))
        assertEquals(2, sizes.maxOf { it.w })
    }

    @Test
    fun allowed_horizontalOnly_heightStaysTheDefault() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(2, 3), mode = ResizeMode.HORIZONTAL))
        assertEquals(4, sizes.size)
        assertTrue(sizes.all { it.h == 3 })
        assertEquals(listOf(1, 2, 3, 4), sizes.map { it.w }.sorted())
        assertEquals(CellSpan(2, 3), sizes.first())
    }

    @Test
    fun allowed_verticalOnly_widthStaysTheDefault() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(3, 2), mode = ResizeMode.VERTICAL))
        assertEquals(5, sizes.size)
        assertTrue(sizes.all { it.w == 3 })
    }

    @Test
    fun allowed_afterTheDefault_orderIsWidthThenHeightAscending() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(2, 2), minDp = 100, maxWidthDp = 180, maxHeightDp = 180))
        assertEquals(
            listOf(CellSpan(2, 2), CellSpan(2, 3), CellSpan(3, 2), CellSpan(3, 3)),
            sizes,
        )
    }

    @Test
    fun allowed_defaultOutsideTheLimits_staysFirst() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(1, 1), minDp = 111, minHeightDp = 111))
        assertEquals(CellSpan(1, 1), sizes.first())
        assertTrue(sizes.drop(1).all { it.w >= 3 && it.h >= 3 })
    }

    @Test
    fun allowed_defaultBeyondTheGrid_isClampedToIt() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(6, 7), mode = ResizeMode.NONE))
        assertEquals(listOf(CellSpan(4, 5)), sizes)
    }

    @Test
    fun allowed_maxBelowMin_degradesToTheMinimum() {
        val sizes = WidgetSizes.allowed(limits(default = CellSpan(3, 2), minDp = 200, maxWidthDp = 100, minHeightDp = 40, mode = ResizeMode.HORIZONTAL))
        assertEquals(listOf(CellSpan(3, 2), CellSpan(4, 2)), sizes)
    }

    @Test
    fun allowed_undeclaredMin_isOneCell() {
        val sizes = WidgetSizes.allowed(limits(minDp = 0))
        assertEquals(CellSpan(1, 1), sizes[1])
    }
}
