package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetCellsTest {
    @Test
    fun fromDp_mapsTheDocumentedWidthsToOneToFourCells() {
        assertEquals(listOf(1, 2, 3, 4), listOf(57f, 130f, 203f, 276f).map(WidgetCells::fromDp))
    }

    @Test
    fun fromDp_zeroOrTinySize_isStillOneCell() {
        assertEquals(1, WidgetCells.fromDp(0f))
        assertEquals(1, WidgetCells.fromDp(10f))
    }

    @Test
    fun label_isWidthByHeight() {
        assertEquals("4x2", WidgetCells.label(width = 4, height = 2))
    }
}
