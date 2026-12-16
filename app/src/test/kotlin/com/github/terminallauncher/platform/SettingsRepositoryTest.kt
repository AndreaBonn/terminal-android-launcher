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
}
