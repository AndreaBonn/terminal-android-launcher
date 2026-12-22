package com.github.terminallauncher.platform

import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.github.terminallauncher.core.AppRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The launcher icon of an app, with the work or private badge of its profile, as a square bitmap. Decoding runs
 * off the main thread and the newest [CACHE_ENTRIES] icons stay in memory, so scrolling the list back and forth
 * decodes nothing twice.
 */
class AppIconLoader(context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val cache = LruCache<Key, ImageBitmap>(CACHE_ENTRIES)

    private data class Key(val app: AppRef, val sizePx: Int)

    /** The icon already in memory, without waiting: a row scrolled back into view shows it from its first frame. */
    fun cached(app: AppRef, sizePx: Int): ImageBitmap? = cache.get(Key(app, sizePx))

    /** The icon of [app] at [sizePx] by [sizePx], or null if the app, its profile or its activity is gone. */
    suspend fun load(app: AppRef, sizePx: Int): ImageBitmap? {
        cached(app, sizePx)?.let { return it }
        return withContext(Dispatchers.IO) { decode(app, sizePx) }?.also { cache.put(Key(app, sizePx), it) }
    }

    private fun decode(app: AppRef, sizePx: Int): ImageBitmap? {
        if (sizePx <= 0) return null
        val user = userManager.getUserForSerialNumber(app.userSerial) ?: return null
        return try {
            launcherApps.getActivityList(app.packageName, user)
                .firstOrNull { it.componentName.className == app.activityName }
                ?.getBadgedIcon(0)
                ?.toBitmap(width = sizePx, height = sizePx)
                ?.asImageBitmap()
        } catch (_: SecurityException) {
            // A profile that became unavailable between the list and the load: the line stays text
            null
        }
    }

    private companion object {
        const val CACHE_ENTRIES = 128
    }
}
