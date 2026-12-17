package com.github.terminallauncher.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryOrderTest {
    @Test
    fun olderSequence_isStale() {
        assertTrue(BatteryOrder.isStale(sequence = 473, lastApplied = 474))
    }

    @Test
    fun newerOrEqualSequence_isNotStale() {
        assertFalse(BatteryOrder.isStale(sequence = 475, lastApplied = 474))
        assertFalse(BatteryOrder.isStale(sequence = 474, lastApplied = 474))
    }

    @Test
    fun firstIntentOrMissingSequence_isNotStale() {
        assertFalse(BatteryOrder.isStale(sequence = 12, lastApplied = null))
        assertFalse(BatteryOrder.isStale(sequence = null, lastApplied = 474))
    }
}
