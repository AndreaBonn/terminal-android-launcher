package com.github.terminallauncher.platform

import com.github.terminallauncher.core.UsageEntry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UsageRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun saved_usage_isReadByANewRepository() {
        val entries = listOf(UsageEntry("ls", 3), UsageEntry("calc 2+2", 2))
        UsageRepository(FileStore(folder.root)).save(entries)
        assertEquals(entries, UsageRepository(FileStore(folder.root)).load())
    }

    @Test
    fun load_noFile_isEmpty() {
        assertEquals(emptyList<UsageEntry>(), UsageRepository(FileStore(folder.root)).load())
    }

    @Test
    fun load_corruptFile_isEmptyAndPreservesContent() {
        File(folder.root, "usage.json").writeText("invalid json")
        val loaded = UsageRepository(FileStore(folder.root)).load()
        assertEquals(emptyList<UsageEntry>() to "invalid json", loaded to File(folder.root, "usage.json.corrupt").readText())
    }

    @Test
    fun save_unwritableTemporaryFile_returnsFalse() {
        File(folder.root, "usage.json.tmp").mkdir()
        assertEquals(false, UsageRepository(FileStore(folder.root)).save(listOf(UsageEntry("ls", 1))))
    }

    @Test
    fun saveInBackground_isWrittenSoonAndNeverAfterALaterSave() {
        val repository = UsageRepository(FileStore(folder.root))
        repository.saveInBackground(listOf(UsageEntry("ls", 1)))
        waitFor { UsageRepository(FileStore(folder.root)).load() == listOf(UsageEntry("ls", 1)) }
        repository.saveInBackground(listOf(UsageEntry("ls", 2)))
        repository.save(emptyList())
        assertEquals(emptyList<UsageEntry>(), UsageRepository(FileStore(folder.root)).load())
    }

    private fun waitFor(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (!condition() && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(true, condition())
    }
}
