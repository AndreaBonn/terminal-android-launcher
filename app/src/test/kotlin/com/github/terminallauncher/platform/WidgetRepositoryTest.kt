package com.github.terminallauncher.platform

import com.github.terminallauncher.core.WidgetSlot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WidgetRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun savedBoard_isReadAfterRestart() {
        val slot = WidgetSlot(5, "com.deskclock/.Digital", 100)
        val first = WidgetRepository(FileStore(folder.root))
        first.save(first.board.add(slot))
        assertEquals(listOf(slot), WidgetRepository(FileStore(folder.root)).board.slots)
    }
}
