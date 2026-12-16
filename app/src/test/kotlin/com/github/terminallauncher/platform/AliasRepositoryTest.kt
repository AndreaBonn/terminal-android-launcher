package com.github.terminallauncher.platform

import com.github.terminallauncher.core.AliasResult
import com.github.terminallauncher.core.AliasTarget
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AliasRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun saved_aliases_areReadByANewRepository() {
        val first = AliasRepository(FileStore(folder.root))
        val added = first.book.add("nas", "ssh://bonn@nas.local") as AliasResult.Added
        first.save(added.book)
        val reread = AliasRepository(FileStore(folder.root)).book
        assertEquals(AliasTarget.Link("ssh://bonn@nas.local"), reread.entries["nas"])
    }
    @Test
    fun save_newValue_updatesMemory() {
        val repository = AliasRepository(FileStore(folder.root))
        val value = com.github.terminallauncher.core.AliasBook(mapOf("nas" to AliasTarget.Link("ssh://bonn@nas.local")))
        repository.save(value)
        assertEquals(value, repository.book)
    }

    @Test
    fun save_unwritableTemporaryFile_returnsFalse() {
        java.io.File(folder.root, "aliases.json.tmp").mkdir()
        val repository = AliasRepository(FileStore(folder.root))
        assertEquals(false, repository.save(com.github.terminallauncher.core.AliasBook(mapOf("nas" to AliasTarget.Link("ssh://bonn@nas.local")))))
    }

    @Test
    fun load_corruptFile_returnsDefaultAndPreservesContent() {
        java.io.File(folder.root, "aliases.json").writeText("invalid json")
        val repository = AliasRepository(FileStore(folder.root))
        assertEquals(com.github.terminallauncher.core.AliasBook() to "invalid json", repository.book to java.io.File(folder.root, "aliases.json.corrupt").readText())
    }

}
