package com.github.terminallauncher.core

import org.json.JSONException
import org.json.JSONObject

/** What `tema`, `prompt` and `avvio` change; persisted as JSON by platform/FileStore. */
data class LauncherSettings(
    val theme: String = Themes.DEFAULT.name,
    val prompt: String = PromptFormat.DEFAULT,
    val bootEffect: Boolean = false,
)

/** JSON codec; unknown or missing fields fall back to the defaults, invalid JSON throws IllegalArgumentException. */
object SettingsCodec {
    private const val THEME = "theme"
    private const val PROMPT = "prompt"
    private const val BOOT_EFFECT = "bootEffect"
    const val FILE_NAME = "settings.json"

    fun encode(settings: LauncherSettings): String = JSONObject()
        .put(THEME, settings.theme)
        .put(PROMPT, settings.prompt)
        .put(BOOT_EFFECT, settings.bootEffect)
        .toString()

    fun decode(text: String): LauncherSettings {
        val json = try {
            JSONObject(text)
        } catch (error: JSONException) {
            throw IllegalArgumentException("settings are not valid JSON", error)
        }
        val defaults = LauncherSettings()
        return LauncherSettings(
            theme = json.optString(THEME, defaults.theme),
            prompt = json.optString(PROMPT, defaults.prompt),
            bootEffect = json.optBoolean(BOOT_EFFECT, defaults.bootEffect),
        )
    }
}
