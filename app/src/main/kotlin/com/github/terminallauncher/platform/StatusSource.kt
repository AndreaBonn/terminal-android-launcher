package com.github.terminallauncher.platform

import android.app.AlarmManager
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
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** What the status line shows at one moment; [nextAlarm] is the next alarm of any app, null when none is set. */
data class StatusSnapshot(val now: LocalDateTime, val battery: BatteryStatus?, val nextAlarm: LocalDateTime? = null)

/**
 * Time, battery and next alarm as a Flow, from runtime receivers that need no permission: TIME_TICK (every
 * minute), TIME_CHANGED, TIMEZONE_CHANGED, NEXT_ALARM_CLOCK_CHANGED and the sticky ACTION_BATTERY_CHANGED. Receivers exist only while the flow
 * is collected, so collecting with the lifecycle registers them in onStart and removes them in onStop.
 */
fun statusFlow(context: Context): Flow<StatusSnapshot> = callbackFlow {
    val alarmManager = context.getSystemService(AlarmManager::class.java)
    var battery: BatteryStatus? = null
    var sequence: Int? = null
    fun snapshot() = StatusSnapshot(LocalDateTime.now(), battery, nextAlarmOf(alarmManager))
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
            trySend(snapshot())
        }
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_TIME_TICK)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
        addAction(Intent.ACTION_BATTERY_CHANGED)
        addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
    }
    // The battery intent is sticky: registering returns the last value at once
    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ?.let(::apply)
    trySend(snapshot())
    awaitClose { context.unregisterReceiver(receiver) }
}

private fun nextAlarmOf(alarmManager: AlarmManager): LocalDateTime? = alarmManager.nextAlarmClock?.let {
    LocalDateTime.ofInstant(Instant.ofEpochMilli(it.triggerTime), ZoneId.systemDefault())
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
