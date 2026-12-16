package com.github.terminallauncher.platform

import android.content.Context
import android.provider.Settings

/** False when the user turned system animations off (Developer options or Accessibility "Remove animations"). */
fun areSystemAnimationsEnabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
