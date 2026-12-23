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
    @Test
    fun release100File_reportsFormat1_untilASaveRewritesIt() {
        java.io.File(folder.root, "widgets.json").writeText("""{"widgets":[{"id":5,"provider":"com.deskclock/.Digital","heightDp":100}]}""")
        val repository = WidgetRepository(FileStore(folder.root))
        assertEquals(1, repository.format)
        repository.save(repository.board)
        assertEquals(2, repository.format)
    }

    @Test
    fun noFile_reportsTheCurrentFormat() {
        assertEquals(2, WidgetRepository(FileStore(folder.root)).format)
    }

    @Test
    fun save_newValue_updatesMemory() {
        val repository = WidgetRepository(FileStore(folder.root))
        val value = com.github.terminallauncher.core.WidgetBoard(listOf(WidgetSlot(5, "com.deskclock/.Digital", 100)))
        repository.save(value)
        assertEquals(value, repository.board)
    }

    @Test
    fun save_unwritableTemporaryFile_returnsFalse() {
        java.io.File(folder.root, "widgets.json.tmp").mkdir()
        val repository = WidgetRepository(FileStore(folder.root))
        assertEquals(false, repository.save(com.github.terminallauncher.core.WidgetBoard(listOf(WidgetSlot(5, "com.deskclock/.Digital", 100)))))
    }

    @Test
    fun load_corruptFile_returnsDefaultAndPreservesContent() {
        java.io.File(folder.root, "widgets.json").writeText("invalid json")
        val repository = WidgetRepository(FileStore(folder.root))
        assertEquals(com.github.terminallauncher.core.WidgetBoard() to "invalid json", repository.board to java.io.File(folder.root, "widgets.json.corrupt").readText())
    }

}
