package com.github.terminallauncher.core

/**
 * ACTION_BATTERY_CHANGED is sent with DEFERRAL_POLICY_UNTIL_ACTIVE (`deferralPolicy=2` in `dumpsys activity
 * broadcasts`): when the launcher comes back to front, a broadcast held back while it was in the background can
 * arrive after a newer value. Each intent carries the battery service's sequence number (`seq`), so an older one
 * is recognized and dropped instead of putting a stale level back on the status line.
 */
object BatteryOrder {
    /** True when [sequence] is older than the last applied one; a missing number is never stale. */
    fun isStale(sequence: Int?, lastApplied: Int?): Boolean =
        sequence != null && lastApplied != null && sequence < lastApplied
}
