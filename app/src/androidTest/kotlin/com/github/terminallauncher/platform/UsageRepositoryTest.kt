package com.github.terminallauncher.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.UsageBook
import com.github.terminallauncher.core.UsageCodec
import com.github.terminallauncher.core.UsageEntry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** usage.json in a real private directory of the app, read back by a new book as after a restart. */
@RunWith(AndroidJUnit4::class)
class UsageRepositoryTest {
    private val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "usage-test")

    @Before fun fresh() {
        directory.deleteRecursively()
        directory.mkdirs()
    }

    @After fun cleanUp() {
        directory.deleteRecursively()
    }

    private fun book() = UsageBook(UsageRepository(FileStore(directory)))

    @Test fun threeCommands_surviveANewBook_inTheRightOrder() {
        book().apply { record("ls"); record("ls"); record("ls"); record("calc 2+2"); record("calc 2+2"); record("aiuto") }
        val expected = listOf(UsageEntry("ls", 3), UsageEntry("calc 2+2", 2), UsageEntry("aiuto", 1))
        // The write runs on the repository's background thread: wait for the file, not for a guessed time
        val deadline = System.nanoTime() + 5_000_000_000L
        while (book().top(5) != expected && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected, book().top(5))
    }

    @Test fun clear_emptiesTheFileForTheNextStart() {
        val first = book().apply { record("ls") }
        assertEquals(true, first.clear())
        assertEquals(emptyList<UsageEntry>(), book().top(5))
        assertEquals("[]", File(directory, UsageCodec.FILE_NAME).readText())
    }

    @Test fun unreadableFile_startsEmptyAndIsKept() {
        File(directory, UsageCodec.FILE_NAME).writeText("not json")
        assertEquals(emptyList<UsageEntry>(), book().top(5))
        assertFalse(File(directory, UsageCodec.FILE_NAME).exists())
        assertEquals("not json", File(directory, "${UsageCodec.FILE_NAME}.corrupt").readText())
    }
}
