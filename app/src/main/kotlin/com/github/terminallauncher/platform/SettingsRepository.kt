package com.github.terminallauncher.platform

import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.SettingsCodec
import com.github.terminallauncher.core.SettingsControl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings loaded once from settings.json and saved on every change; the UI observes [flow]. */
class SettingsRepository(private val store: FileStore) : SettingsControl {
    private val state = MutableStateFlow(store.load(SettingsCodec.FILE_NAME, SettingsCodec::decode, LauncherSettings()))
    val flow: StateFlow<LauncherSettings> = state.asStateFlow()

    override val current: LauncherSettings
        get() = state.value

    override fun update(settings: LauncherSettings): Boolean {
        state.value = settings
        return store.save(SettingsCodec.FILE_NAME, SettingsCodec.encode(settings))
    }
}
