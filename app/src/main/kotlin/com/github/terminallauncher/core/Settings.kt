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

/** Current settings and how to change them; platform/SettingsRepository persists every update. */
interface SettingsControl {
    val current: LauncherSettings
    fun update(settings: LauncherSettings)
}

/** `tema`, `prompt` and `avvio`. */
object SettingsCommands {
    fun reply(command: Command, settings: SettingsControl): Reply = when (command) {
        is Command.Theme -> theme(command.name, settings)
        is Command.Prompt -> prompt(command.template, settings)
        is Command.Boot -> boot(command.enabled, settings)
        else -> Reply()
    }

    private fun boot(enabled: Boolean?, settings: SettingsControl): Reply {
        if (enabled == null) return Reply.text(Messages.bootStatus(settings.current.bootEffect))
        settings.update(settings.current.copy(bootEffect = enabled))
        return Reply.text(Messages.bootSet(enabled))
    }

    private fun prompt(template: String?, settings: SettingsControl): Reply {
        if (template == null) {
            settings.update(settings.current.copy(prompt = PromptFormat.DEFAULT))
            return Reply.text(Messages.PROMPT_RESET)
        }
        if (template.length > PromptFormat.MAX_LENGTH) return Reply.error(Messages.PROMPT_TOO_LONG)
        settings.update(settings.current.copy(prompt = template))
        return Reply.text(Messages.promptSet(template))
    }

    private fun theme(name: String?, settings: SettingsControl): Reply {
        val names = Themes.ALL.map { it.name }
        if (name == null) return Reply.text(Messages.themeList(names, settings.current.theme))
        val theme = Themes.byName(name) ?: return Reply.error(Messages.unknownTheme(name, names))
        settings.update(settings.current.copy(theme = theme.name))
        return Reply.text(Messages.themeSet(theme.name))
    }
}
