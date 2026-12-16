package com.github.terminallauncher.platform

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HistoryRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun saved_history_isReadByANewRepository() {
        HistoryRepository(FileStore(folder.root)).save(listOf("chrome", "maps"))
        assertEquals(listOf("chrome", "maps"), HistoryRepository(FileStore(folder.root)).load())
    }

    @Test
    fun load_noFile_isEmpty() {
        assertEquals(emptyList<String>(), HistoryRepository(FileStore(folder.root)).load())
    }

    @Test
    fun load_corruptFile_isEmptyAndPreservesContent() {
        File(folder.root, "history.json").writeText("invalid json")
        val loaded = HistoryRepository(FileStore(folder.root)).load()
        assertEquals(emptyList<String>() to "invalid json", loaded to File(folder.root, "history.json.corrupt").readText())
    }

    @Test
    fun save_unwritableTemporaryFile_returnsFalse() {
        File(folder.root, "history.json.tmp").mkdir()
        assertEquals(false, HistoryRepository(FileStore(folder.root)).save(listOf("chrome")))
    }
}
