package com.github.terminallauncher.platform

import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.AppRef
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconLoaderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val loader = AppIconLoader(context)
    private val me = Process.myUserHandle()
    private val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(me)

    private fun refOf(packageName: String): AppRef? =
        context.getSystemService(LauncherApps::class.java).getActivityList(packageName, me).firstOrNull()
            ?.let { AppRef(packageName, it.componentName.className, serial) }

    @Test
    fun load_installedApp_returnsASquareIconWithPixels() = runBlocking {
        val settings = refOf("com.android.settings")!!
        val icon = loader.load(settings, SIZE_PX)
        assertNotNull(icon)
        val bitmap = icon!!.asAndroidBitmap()
        assertEquals(SIZE_PX, bitmap.width)
        assertEquals(SIZE_PX, bitmap.height)
        val pixels = IntArray(SIZE_PX * SIZE_PX).also { bitmap.getPixels(it, 0, SIZE_PX, 0, 0, SIZE_PX, SIZE_PX) }
        assertTrue("icon is fully transparent", pixels.any { it ushr ALPHA_SHIFT != 0 })
    }

    @Test
    fun cached_isEmptyBeforeTheFirstLoad_andAnswersAfterIt() = runBlocking {
        val settings = refOf("com.android.settings")!!
        val fresh = AppIconLoader(context)
        assertNull(fresh.cached(settings, SIZE_PX))
        val loaded = fresh.load(settings, SIZE_PX)
        assertSame(loaded, fresh.cached(settings, SIZE_PX))
    }

    @Test
    fun load_sameAppAndSize_comesFromTheCache() = runBlocking {
        val settings = refOf("com.android.settings")!!
        assertSame(loader.load(settings, SIZE_PX), loader.load(settings, SIZE_PX))
    }

    @Test
    fun load_unknownPackage_isNullWithoutThrowing() = runBlocking {
        assertNull(loader.load(AppRef("com.example.not.installed", "Main", serial), SIZE_PX))
    }

    @Test
    fun load_knownPackageWithUnknownActivity_isNull() = runBlocking {
        assertNull(loader.load(AppRef("com.android.settings", "com.example.Nope", serial), SIZE_PX))
    }

    @Test
    fun load_unknownProfile_isNullWithoutThrowing() = runBlocking {
        val settings = refOf("com.android.settings")!!
        assertNull(loader.load(settings.copy(userSerial = UNKNOWN_SERIAL), SIZE_PX))
    }

    private companion object {
        const val SIZE_PX = 48
        const val ALPHA_SHIFT = 24
        const val UNKNOWN_SERIAL = 9_999L
    }
}
