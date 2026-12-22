package com.github.terminallauncher.core

/** Settings pages reachable with `impostazioni <parola>`; MAIN is `impostazioni` alone. */
enum class SettingsPage(val word: String?) {
    MAIN(null),
    WIFI("wifi"),
    BLUETOOTH("bluetooth"),
    DISPLAY("schermo"),
    SOUND("suoni"),
    BATTERY("batteria"),
    APPS("app"),
    HOME("home"),
    ;

    companion object {
        fun of(word: String?): SettingsPage? = entries.firstOrNull { it.word == word }
        val WORDS: List<String> = entries.mapNotNull { it.word }
    }
}

/** CONFIRMING: the system uninstall dialog is shown; nothing is removed without it. */
enum class UninstallResult { CONFIRMING, SYSTEM_APP, FAILED }

/** System pages the launcher opens (platform/SystemIntents.kt); each returns false when the page is missing. */
interface SystemActions {
    fun appInfo(app: AppEntry): Boolean
    fun uninstall(app: AppEntry): UninstallResult
    fun openSettings(page: SettingsPage): Boolean

    /** Opens an alias link; false when no installed app handles its scheme. */
    fun view(link: LinkIntent): Boolean
    /** Opens the default maps app on [request]; returns the URI it opened, or null when none could. */
    fun navigate(request: NavigationRequest): String?

    /** Asks the Clock app for [request]; false when no installed app handles it. */
    fun clock(request: ClockRequest): Boolean
}

/** `info`, `disinstalla`, `impostazioni`. */
object SystemCommands {
    fun info(app: AppEntry, system: SystemActions): Reply =
        if (system.appInfo(app)) Reply.text(Messages.appInfoOpened(app.label)) else Reply.error(Messages.launchFailed(app.label))

    fun uninstall(app: AppEntry, system: SystemActions): Reply = when (system.uninstall(app)) {
        UninstallResult.CONFIRMING -> Reply.text(Messages.uninstallConfirm(app.label))
        UninstallResult.SYSTEM_APP -> Reply.error(Messages.uninstallSystemApp(app.label))
        UninstallResult.FAILED -> Reply.error(Messages.launchFailed(app.label))
    }

    fun settings(word: String?, system: SystemActions): Reply {
        val page = SettingsPage.of(word) ?: return Reply.error(Messages.unknownSettingsPage(word.orEmpty()))
        return if (system.openSettings(page)) {
            Reply.text(Messages.settingsOpened(word))
        } else {
            Reply.error(Messages.SETTINGS_UNAVAILABLE)
        }
    }
}
