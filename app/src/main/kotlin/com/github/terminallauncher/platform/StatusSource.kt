package com.github.terminallauncher.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.github.terminallauncher.core.BatteryOrder
import com.github.terminallauncher.core.BatteryStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.LocalDateTime

/** What the status line shows at one moment. */
data class StatusSnapshot(val now: LocalDateTime, val battery: BatteryStatus?)

/**
 * Time and battery as a Flow, from runtime receivers that need no permission: TIME_TICK (every minute),
 * TIME_CHANGED, TIMEZONE_CHANGED and the sticky ACTION_BATTERY_CHANGED. Receivers exist only while the flow
 * is collected, so collecting with the lifecycle registers them in onStart and removes them in onStop.
 */
fun statusFlow(context: Context): Flow<StatusSnapshot> = callbackFlow {
    var battery: BatteryStatus? = null
    var sequence: Int? = null
    // A battery intent older than the one already shown is dropped (core/BatteryOrder)
    fun apply(intent: Intent) {
        val incoming = intent.getIntExtra(EXTRA_SEQUENCE, -1).takeIf { it >= 0 }
        if (BatteryOrder.isStale(incoming, sequence)) return
        incoming?.let { sequence = it }
        battery = batteryOf(intent)
    }
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) apply(intent)
            trySend(StatusSnapshot(LocalDateTime.now(), battery))
        }
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_TIME_TICK)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
        addAction(Intent.ACTION_BATTERY_CHANGED)
    }
    // The battery intent is sticky: registering returns the last value at once
    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ?.let(::apply)
    trySend(StatusSnapshot(LocalDateTime.now(), battery))
    awaitClose { context.unregisterReceiver(receiver) }
}

private fun batteryOf(intent: Intent): BatteryStatus? {
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    return BatteryStatus(level = level * PERCENT / scale, charging = plugged)
}

private const val PERCENT = 100

// BatteryService puts its sequence number under this key; there is no public constant for it
private const val EXTRA_SEQUENCE = "seq"
