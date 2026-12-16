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
}
