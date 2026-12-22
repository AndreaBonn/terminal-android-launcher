package com.github.terminallauncher.platform

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import com.github.terminallauncher.core.BatteryFacts
import com.github.terminallauncher.core.SystemFacts
import com.github.terminallauncher.core.SystemInfoSource

class AndroidSystemInfoSource(private val context: Context) : SystemInfoSource {
    override fun read(): SystemFacts {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val present = battery?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, false) == true
        val batteryFacts = if (present && level >= 0 && scale > 0) BatteryFacts(level * 100 / scale,
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL) else null
        val storage = StatFs(Environment.getDataDirectory().path)
        return SystemFacts(Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT,
            batteryFacts, storage.availableBytes, storage.totalBytes, SystemClock.elapsedRealtime())
    }
}
