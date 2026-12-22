package com.github.terminallauncher.platform

import android.content.Context
import android.provider.Settings

/** The name the person gave the phone (Settings > About phone > Device name); null when it cannot be read (any resolver failure counts: the prompt then shows `android`). */
fun deviceName(context: Context): String? = try {
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
} catch (error: RuntimeException) {
    null
}
