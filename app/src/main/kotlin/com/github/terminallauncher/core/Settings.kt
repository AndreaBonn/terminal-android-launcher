package com.github.terminallauncher.core

import org.json.JSONException
import org.json.JSONObject

/** What `tema`, `prompt` and `avvio` change; persisted as JSON by platform/FileStore. */
data class LauncherSettings(
    val theme: String = Themes.DEFAULT.name,
    val prompt: String = PromptFormat.DEFAULT,
    val bootEffect: Boolean = false,
    val user: String? = null,
    val userAsked: Boolean = false,
)

/** JSON codec; unknown or missing fields fall back to the defaults, invalid JSON throws IllegalArgumentException. */
object SettingsCodec {
    private const val THEME = "theme"
    private const val PROMPT = "prompt"
    private const val BOOT_EFFECT = "bootEffect"
    private const val USER = "user"
    private const val USER_ASKED = "userAsked"

    // The default saved by the first versions, with its fixed name: kept only to recognize and migrate it.
    // A prompt the person typed is never touched.
    private const val LEGACY_DEFAULT_PROMPT = "bonn@telefono:~$"
    const val FILE_NAME = "settings.json"

    fun encode(settings: LauncherSettings): String = JSONObject()
        .put(THEME, settings.theme)
        .put(PROMPT, settings.prompt)
        .put(BOOT_EFFECT, settings.bootEffect)
        .put(USER_ASKED, settings.userAsked)
        .also { json -> settings.user?.let { json.put(USER, it) } }
        .toString()

    fun decode(text: String): LauncherSettings {
        val json = try {
            JSONObject(text)
        } catch (error: JSONException) {
            throw IllegalArgumentException("settings are not valid JSON", error)
        }
        val defaults = LauncherSettings()
        return LauncherSettings(
            theme = json.stringOr(THEME, defaults.theme),
            prompt = json.stringOr(PROMPT, defaults.prompt).takeUnless { it == LEGACY_DEFAULT_PROMPT } ?: defaults.prompt,
            bootEffect = json.booleanOr(BOOT_EFFECT, defaults.bootEffect),
            user = json.stringOr(USER, "").let(UserName::parse),
            userAsked = json.booleanOr(USER_ASKED, defaults.userAsked),
        )
    }

    private fun JSONObject.booleanOr(key: String, default: Boolean): Boolean = if (isNull(key)) default else optBoolean(key)

    // isNull is true for a missing key and for JSON null, on Android and on the JVM test library alike
    private fun JSONObject.stringOr(key: String, default: String): String =
        if (isNull(key)) default else optString(key, default)
}

/** Current settings and how to change them; platform/SettingsRepository persists every update. */
interface SettingsControl {
    val current: LauncherSettings

    /** Applies [settings] at once; false when they could not also be saved for the next start. */
    fun update(settings: LauncherSettings): Boolean
}

/** `tema`, `prompt`, `utente` and `avvio`. */
object SettingsCommands {
    fun reply(command: Command, settings: SettingsControl): Reply = when (command) {
        is Command.Theme -> theme(command.name, settings)
        is Command.Prompt -> prompt(command.template, settings)
        is Command.User -> user(command.name, settings)
        is Command.Boot -> boot(command.enabled, settings)
        else -> Reply()
    }

    private fun boot(enabled: Boolean?, settings: SettingsControl): Reply {
        if (enabled == null) return Reply.text(Messages.bootStatus(settings.current.bootEffect))
        return saved(settings.update(settings.current.copy(bootEffect = enabled)), Messages.bootSet(enabled))
    }

    private fun user(name: String?, settings: SettingsControl): Reply {
        if (name == null) return Reply.text(settings.current.user?.let(Messages::userIs) ?: Messages.USER_NONE)
        val valid = UserName.parse(name) ?: return Reply.error(Messages.USER_INVALID)
        return saved(settings.update(settings.current.copy(user = valid, userAsked = true)), Messages.userSet(valid))
    }

    private fun prompt(template: String?, settings: SettingsControl): Reply {
        if (template == null) {
            return saved(settings.update(settings.current.copy(prompt = PromptFormat.DEFAULT)), Messages.PROMPT_RESET)
        }
        if (template.length > PromptFormat.MAX_LENGTH) return Reply.error(Messages.PROMPT_TOO_LONG)
        return saved(settings.update(settings.current.copy(prompt = template)), Messages.promptSet(template))
    }

    private fun theme(name: String?, settings: SettingsControl): Reply {
        val names = Themes.ALL.map { it.name }
        if (name == null) return Reply.text(Messages.themeList(names, settings.current.theme))
        val theme = Themes.byName(name) ?: return Reply.error(Messages.unknownTheme(name, names))
        return saved(settings.update(settings.current.copy(theme = theme.name)), Messages.themeSet(theme.name))
    }

    /** The confirmation, plus a warning when the change will not survive a restart. */
    fun saved(persisted: Boolean, confirmation: String): Reply =
        if (persisted) Reply.text(confirmation) else Reply(Reply.text(confirmation).lines + Reply.error(Messages.NOT_SAVED).lines)
}
