package com.github.terminallauncher.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val store by lazy { FileStore(folder.root) }
    private fun decode(text: String): Int = text.trim().toIntOrNull() ?: throw IllegalArgumentException(text)

    @Test
    fun save_thenLoad_returnsTheValue() {
        store.save("n.json", "42")
        assertEquals(42, store.load("n.json", ::decode, default = 0))
    }

    @Test
    fun load_missingFile_returnsDefault() {
        assertEquals(7, store.load("absent.json", ::decode, default = 7))
    }

    @Test
    fun load_corruptFile_returnsDefaultAndKeepsACopy() {
        File(folder.root, "n.json").writeText("garbage")
        assertEquals(0, store.load("n.json", ::decode, default = 0))
        assertFalse(File(folder.root, "n.json").exists())
        assertEquals("garbage", File(folder.root, "n.json.corrupt").readText())
    }

    @Test
    fun save_overwritesAndLeavesNoTemporaryFile() {
        store.save("n.json", "1")
        store.save("n.json", "2")
        assertEquals(listOf("n.json"), folder.root.list()!!.toList())
        assertEquals("2", File(folder.root, "n.json").readText())
    }

    @Test
    fun load_unreadableFile_returnsDefault() {
        // A directory where a file is expected makes readText throw IOException
        File(folder.root, "n.json").mkdir()
        assertEquals(5, store.load("n.json", ::decode, default = 5))
    }

    @Test
    fun save_failure_returnsFalseInsteadOfThrowing() {
        File(folder.root, "n.json.tmp").mkdir()
        assertEquals(false, store.save("n.json", "1"))
        File(folder.root, "n.json.tmp").delete()
        assertEquals(true, store.save("n.json", "1"))
    }

    @Test
    fun load_decoderThrowingAnythingElse_returnsDefault() {
        store.save("n.json", "1")
        assertEquals(3, store.load("n.json", { throw ClassCastException("boom") }, default = 3))
    }

    @Test
    fun save_failedMove_leavesNoTemporaryFile() {
        File(folder.root, "n.json").mkdirs()
        File(folder.root, "n.json/inside").writeText("x")
        assertEquals(false, store.save("n.json", "1"))
        assertFalse(File(folder.root, "n.json.tmp").exists())
    }

    @Test
    fun save_whenTheWriteFails_keepsThePreviousContent() {
        store.save("n.json", "1")
        File(folder.root, "n.json.tmp").mkdir()

        val saved = store.save("n.json", "2")

        assertFalse(saved)
        assertEquals(1, store.load("n.json", ::decode, default = 0))
    }
}
