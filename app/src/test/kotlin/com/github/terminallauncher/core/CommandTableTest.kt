package com.github.terminallauncher.core

import org.junit.Assert.assertTrue
import org.junit.Test

class CommandTableTest {
    @Test
    fun everyCommandName_hasAnEntryInTheParserTable() {
        val missing = CommandNames.ALL.filter { it !in CommandParser.commandWords }
        assertTrue("no parser entry for $missing", missing.isEmpty())
    }

    @Test
    fun tableEntries_areAllListedInAll() {
        val extra = CommandParser.commandWords.filter { it !in CommandNames.ALL }
        assertTrue("entries not in ALL: $extra", extra.isEmpty())
    }
}
