package com.github.terminallauncher.platform

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Sets the battery level with dumpsys and waits until the system has broadcast it, so a test times the launcher
 * from the broadcast and not from the command. Measured on the AVD (D2): right after an earlier `dumpsys battery
 * reset`, `dumpsys battery` already reports the new level while ACTION_BATTERY_CHANGED still carries the old one
 * for more than 5 s, to the launcher and to SystemUI alike.
 */
fun setBatteryLevel(level: Int) {
    shell("dumpsys battery set level $level")
    val broadcast = waitFor(SYSTEM_BROADCAST_TIMEOUT_MS) { broadcastLevel() == level }
    check(broadcast) { "the system did not broadcast battery level $level within $SYSTEM_BROADCAST_TIMEOUT_MS ms" }
}

/**
 * Waits until the battery service and its broadcast agree: a sticky ACTION_BATTERY_CHANGED exists and carries the
 * level `dumpsys battery` reports. Battery tests call it before they start and after `dumpsys battery reset`, so
 * the next test never begins while the system is still catching up with the previous one's changes.
 */
fun awaitBatterySettled() {
    val settled = waitFor(SYSTEM_BROADCAST_TIMEOUT_MS) { broadcastLevel()?.takeIf { it >= 0 } == serviceLevel() }
    check(settled) { "battery broadcast ${broadcastLevel()} never matched dumpsys level ${serviceLevel()}" }
}

/** Puts the real battery values back and waits until they are broadcast. */
fun resetBattery() {
    shell("dumpsys battery reset")
    awaitBatterySettled()
}

/** The level the battery service holds now, as `dumpsys battery` prints it. */
private fun serviceLevel(): Int? = shell("dumpsys battery").lineSequence()
    .map { it.trim() }.firstOrNull { it.startsWith(LEVEL_PREFIX) }?.removePrefix(LEVEL_PREFIX)?.trim()?.toIntOrNull()

/** The level in the last ACTION_BATTERY_CHANGED the system sent: the sticky intent, read without a receiver. */
private fun broadcastLevel(): Int? {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val sticky: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    return sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
}

private const val SYSTEM_BROADCAST_TIMEOUT_MS = 60_000L
private const val LEVEL_PREFIX = "level:"
