package com.github.terminallauncher.platform

import android.app.WallpaperManager
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.SettingsControl
import com.github.terminallauncher.core.Theme
import com.github.terminallauncher.core.Themes
import com.github.terminallauncher.core.ArtSize
import com.github.terminallauncher.core.LockScreenArt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class LockWallpaperTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = WallpaperManager.getInstance(context)
    private var current = LauncherSettings(user = "mario")
    private val settings = object : SettingsControl {
        override val current get() = this@LockWallpaperTest.current
        override fun update(settings: LauncherSettings): Boolean { this@LockWallpaperTest.current = settings; return true }
    }
    private val store = FileStore(File(context.cacheDir, "lock-wallpaper-${System.nanoTime()}").also { it.mkdirs() })
    private var screen: ArtSize? = null
    private val wallpaper = LockWallpaper(
        context, settings, store, deviceName = { "Pixel 9" }, clock = { LocalTime.of(9, 5) },
        screen = { screen ?: context.resources.displayMetrics.let { LockScreenArt.portrait(it.widthPixels, it.heightPixels) } },
    )

    @After fun leaveNoLockPicture() {
        wallpaper.clearLock()
    }

    private fun count(picture: Bitmap, color: Int, rows: IntRange): Int =
        rows.sumOf { y -> (0 until picture.width).count { x -> picture.getPixel(x, y) == color } }

    @Test fun setLock_changesTheLockWallpaper_andLeavesTheHomeOne() {
        val systemBefore = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        val lockBefore = manager.getWallpaperId(WallpaperManager.FLAG_LOCK)
        assertTrue(wallpaper.isAllowed())
        assertTrue(wallpaper.setLock())
        assertNotEquals(lockBefore, manager.getWallpaperId(WallpaperManager.FLAG_LOCK))
        assertTrue(manager.getWallpaperId(WallpaperManager.FLAG_LOCK) > 0)
        assertEquals(systemBefore, manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM))
    }

    @Test fun clearLock_leavesNoLockPictureOfItsOwn() {
        wallpaper.setLock()
        assertTrue(manager.getWallpaperId(WallpaperManager.FLAG_LOCK) > 0)
        assertTrue(wallpaper.clearLock())
        assertEquals(-1, manager.getWallpaperId(WallpaperManager.FLAG_LOCK))
    }

    @Test fun render_isAsBigAsTheScreen() {
        val metrics = context.resources.displayMetrics
        val picture = wallpaper.render(metrics.widthPixels, metrics.heightPixels)
        assertEquals(metrics.widthPixels, picture.width)
        assertEquals(metrics.heightPixels, picture.height)
    }

    @Test fun render_usesEachThemesColors_andWritesOnlyInTheLowerHalf() {
        for (theme: Theme in Themes.ALL) {
            current = current.copy(theme = theme.name)
            val picture = wallpaper.render(1080, 2400)
            assertEquals(theme.name, theme.background, picture.getPixel(2, 2))
            assertTrue("${theme.name}: prompt color in the lower half", count(picture, theme.accent, 1200 until 2400) > 0)
            assertEquals("${theme.name}: nothing in the upper half", 0, count(picture, theme.accent, 0 until 1200))
            assertEquals("${theme.name}: nothing in the upper half", 0, count(picture, theme.text, 0 until 1200))
            assertTrue("${theme.name}: status text in the lower half", count(picture, theme.text, 1200 until 2400) > 0)
            assertTrue("${theme.name}: dimmed rows in the lower half", count(picture, theme.hint, 1200 until 2400) > 0)
            assertEquals("${theme.name}: nothing dimmed in the upper half", 0, count(picture, theme.hint, 0 until 1200))
        }
    }

    @Test fun isOwn_isTrueOnlyWhileTheLockPictureIsTheOneWeWrote() {
        assertFalse("nothing written yet", wallpaper.isOwn())
        assertTrue(wallpaper.setLock())
        assertTrue(wallpaper.isOwn())
        // someone else sets a lock picture: the id no longer matches the one we saved
        manager.setBitmap(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888), null, true, WallpaperManager.FLAG_LOCK)
        assertFalse(wallpaper.isOwn())
        assertTrue(wallpaper.setLock())
        assertTrue(wallpaper.isOwn())
        assertTrue(wallpaper.clearLock())
        assertFalse(wallpaper.isOwn())
    }

    @Test fun setLock_whenThePictureDoesNotFitInMemory_failsWithoutTouchingTheLockWallpaper() {
        val before = manager.getWallpaperId(WallpaperManager.FLAG_LOCK)
        screen = ArtSize(30000, 30000)
        assertFalse(wallpaper.setLock())
        assertEquals(before, manager.getWallpaperId(WallpaperManager.FLAG_LOCK))
        assertFalse(wallpaper.isOwn())
    }

    @Test fun render_withADifferentTheme_changesThePixels() {
        current = current.copy(theme = Themes.VERDE.name)
        val green = wallpaper.render(1080, 2400)
        current = current.copy(theme = Themes.AMBRA.name)
        val amber = wallpaper.render(1080, 2400)
        assertFalse(green.sameAs(amber))
    }
}
