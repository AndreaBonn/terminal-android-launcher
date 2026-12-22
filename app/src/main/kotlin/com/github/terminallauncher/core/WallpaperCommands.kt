package com.github.terminallauncher.core

/** The lock-screen picture (platform/LockWallpaper): only the lock screen, never the Home wallpaper. */
interface LockWallpaperControl {
    /** False when the device policy forbids changing the wallpaper. */
    fun isAllowed(): Boolean

    /** True when the lock screen shows the picture this launcher drew last, not one the person chose. */
    fun isOwn(): Boolean

    /** Draws the terminal picture with the current theme and prompt on the lock screen; false when the system refused. */
    fun setLock(): Boolean

    /** Removes the launcher's lock-screen picture, so the lock screen follows the Home wallpaper again. */
    fun clearLock(): Boolean

    /** No wallpaper service: every change is refused. */
    data object None : LockWallpaperControl {
        override fun isAllowed() = false
        override fun isOwn() = false
        override fun setLock() = false
        override fun clearLock() = false
    }
}

/** `sfondo`, `sfondo blocco`, `sfondo ripristina`. */
object WallpaperCommands {
    const val USAGE = "uso: sfondo blocco | sfondo ripristina"
    const val NOT_ALLOWED = "il sistema non consente di cambiare lo sfondo"
    const val LOCK_SET = "sfondo del blocco schermo impostato, la Home non cambia"
    const val LOCK_FAILED = "impossibile impostare lo sfondo del blocco schermo"
    const val CONFIRM = "il tuo sfondo di blocco attuale verrà sostituito e non si potrà recuperare: sfondo blocco conferma"
    const val NOT_OWN = "lo sfondo di blocco non è di Terminal Launcher: non lo tocco"
    const val LOCK_CLEARED = "torna lo sfondo della Home; quello di prima non si recupera"
    const val CLEAR_FAILED = "impossibile ripristinare lo sfondo del blocco schermo"

    /** The usage is printed at once; every other word draws or writes, so it runs off the main thread. */
    fun reply(action: WallpaperAction?, control: LockWallpaperControl): Reply {
        action ?: return Reply.text(USAGE)
        return Reply(effect = UiEffect.Background { run(action, control) })
    }

    private fun run(action: WallpaperAction, control: LockWallpaperControl): Reply {
        if (!control.isAllowed()) return Reply.error(NOT_ALLOWED)
        return when (action) {
            WallpaperAction.LOCK -> if (control.isOwn()) lock(control) else Reply.text(CONFIRM)
            WallpaperAction.LOCK_CONFIRMED -> lock(control)
            WallpaperAction.RESTORE -> if (control.isOwn()) clear(control) else Reply.text(NOT_OWN)
        }
    }

    private fun lock(control: LockWallpaperControl): Reply =
        if (control.setLock()) Reply.text(LOCK_SET) else Reply.error(LOCK_FAILED)

    private fun clear(control: LockWallpaperControl): Reply =
        if (control.clearLock()) Reply.text(LOCK_CLEARED) else Reply.error(CLEAR_FAILED)
}
