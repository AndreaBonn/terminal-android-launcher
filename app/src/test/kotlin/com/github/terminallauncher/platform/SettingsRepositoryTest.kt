package com.github.terminallauncher.platform

import com.github.terminallauncher.core.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun update_survivesANewRepository() {
        SettingsRepository(FileStore(folder.root)).update(LauncherSettings(theme = "ambra"))
        assertEquals("ambra", SettingsRepository(FileStore(folder.root)).current.theme)
    }
    @Test
    fun save_newValue_updatesMemory() {
        val repository = SettingsRepository(FileStore(folder.root))
        val value = LauncherSettings(theme = "ambra")
        repository.update(value)
        assertEquals(value, repository.current)
    }

    @Test
    fun save_unwritableTemporaryFile_returnsFalse() {
        java.io.File(folder.root, "settings.json.tmp").mkdir()
        val repository = SettingsRepository(FileStore(folder.root))
        assertEquals(false, repository.update(LauncherSettings(theme = "ambra")))
    }

    @Test
    fun load_corruptFile_returnsDefaultAndPreservesContent() {
        java.io.File(folder.root, "settings.json").writeText("invalid json")
        val repository = SettingsRepository(FileStore(folder.root))
        assertEquals(LauncherSettings() to "invalid json", repository.current to java.io.File(folder.root, "settings.json.corrupt").readText())
    }

}
