package com.github.terminallauncher.platform

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import com.github.terminallauncher.R
import com.github.terminallauncher.core.ArtLayout
import com.github.terminallauncher.core.ArtSize
import com.github.terminallauncher.core.ArtRole
import com.github.terminallauncher.core.LockScreenArt
import com.github.terminallauncher.core.LockWallpaperControl
import com.github.terminallauncher.core.PromptFormat
import com.github.terminallauncher.core.SettingsControl
import com.github.terminallauncher.core.Theme
import com.github.terminallauncher.core.Themes
import java.io.IOException
import java.time.LocalTime

/**
 * The lock-screen picture (I5): the only place that touches WallpaperManager, and only with FLAG_LOCK, so the Home
 * wallpaper is never written. No keyguard API is involved: Android does not let an app replace the lock screen.
 */
class LockWallpaper(
    private val context: Context,
    private val settings: SettingsControl,
    private val store: FileStore,
    private val deviceName: () -> String?,
    private val clock: () -> LocalTime = LocalTime::now,
    private val screen: () -> ArtSize = { context.resources.displayMetrics.let { LockScreenArt.portrait(it.widthPixels, it.heightPixels) } },
) : LockWallpaperControl {
    private val manager: WallpaperManager get() = WallpaperManager.getInstance(context)

    override fun isAllowed(): Boolean = manager.isSetWallpaperAllowed

    /** The id the system gave to the picture written last; a different lock id means someone else set one since. */
    override fun isOwn(): Boolean {
        val written = store.load(FILE_NAME, { it.trim().toIntOrNull() }, null) ?: return false
        return manager.getWallpaperId(WallpaperManager.FLAG_LOCK) == written
    }

    override fun setLock(): Boolean {
        var picture: Bitmap? = null
        return try {
            attempt {
                val size = screen()
                val drawn = render(size.width, size.height).also { picture = it }
                val id = manager.setBitmap(drawn, null, true, WallpaperManager.FLAG_LOCK)
                if (id > 0) store.save(FILE_NAME, id.toString())
                id > 0
            }
        } finally {
            picture?.recycle()
        }
    }

    override fun clearLock(): Boolean = attempt {
        manager.clear(WallpaperManager.FLAG_LOCK)
        store.save(FILE_NAME, NONE)
        true
    }

    /** The picture in the current theme, with the person's prompt; [width] and [height] are the screen in pixels. */
    fun render(width: Int, height: Int): Bitmap {
        val theme = Themes.byName(settings.current.theme) ?: Themes.DEFAULT
        val prompt = PromptFormat.render(settings.current.prompt, clock(), settings.current.user, deviceName())
        val layout = LockScreenArt.layout(LockScreenArt.lines(prompt), width, height)
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(picture).also { it.drawColor(theme.background) }.also { draw(it, layout, theme) }
        return picture
    }

    private fun draw(canvas: Canvas, layout: ArtLayout, theme: Theme) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.jetbrains_mono_regular)
            textSize = layout.textSize
        }
        for (row in layout.rows) {
            paint.color = when (row.line.role) {
                ArtRole.PROMPT -> theme.accent
                ArtRole.TEXT -> theme.text
                ArtRole.DIM -> theme.hint
            }
            canvas.drawText(row.line.text, layout.left, row.baseline, paint)
            if (row.line.cursor) {
                paint.color = theme.accent
                canvas.drawRect(row.right - layout.advance, row.baseline - layout.textSize * CURSOR_ASCENT, row.right,
                    row.baseline + layout.textSize * CURSOR_DESCENT, paint)
            }
        }
    }

    /** A refused or failed change is `false` for the command to say so; only the exception type is logged. */
    private fun attempt(change: () -> Boolean): Boolean = try {
        change()
    } catch (error: IOException) {
        Log.w(TAG, "wallpaper change failed: ${error.javaClass.simpleName}")
        false
    } catch (error: OutOfMemoryError) {
        Log.w(TAG, "wallpaper picture too big for the memory available")
        false
    } catch (error: SecurityException) {
        Log.w(TAG, "wallpaper change refused: ${error.javaClass.simpleName}")
        false
    }

    private companion object {
        const val TAG = "LockWallpaper"
        const val FILE_NAME = "lock-wallpaper.txt"
        const val NONE = "none"
        const val CURSOR_ASCENT = 0.8f
        const val CURSOR_DESCENT = 0.2f
    }
}
