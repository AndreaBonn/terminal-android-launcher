package com.github.terminallauncher.walk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The walk itself: a clean report must mean the machine was explored, so each finding is shown to fire. */
class StateWalkTest {
    /** A counter 0..3 that a mutable box holds, as the controllers under walk do. */
    private class Box(var n: Int = 0)

    private fun model(
        events: Map<String, (Box) -> Unit>,
        rules: Map<String, Rule<Int>> = emptyMap(),
        final: (Int) -> Boolean = { true },
        declared: List<String> = emptyList(),
    ) = StateModel(::Box, events, { it.n }, rules, final, declared = declared)

    private val inc: (Box) -> Unit = { if (it.n < 3) it.n++ }

    @Test
    fun cleanMachine_reportsOnlyTheTable() {
        val report = StateWalk.run(model(mapOf("inc" to inc, "reset" to { it.n = 0 })))
        assertEquals(emptyList<String>(), report.findings)
        assertEquals(4, report.reached)
        assertEquals(setOf("0 --inc--> 1", "1 --inc--> 2", "2 --inc--> 3", "1 --reset--> 0", "2 --reset--> 0", "3 --reset--> 0"), report.transitions)
    }

    @Test
    fun violation_reportsTheShortestTrace() {
        val rules = mapOf("below 2" to Rule<Int>({ it < 2 }, 2))
        val report = StateWalk.run(model(mapOf("inc" to inc, "jump" to { it.n = 3 }), rules))
        assertEquals(listOf("VIOLATION below 2: jump (and 1 more states)"), report.findings)
    }

    @Test
    fun crash_isAFindingAndTheWalkGoesOn() {
        val report = StateWalk.run(model(mapOf("inc" to inc, "boom" to { if (it.n == 1) error("bad") })))
        assertEquals(listOf("CRASH boom after inc: java.lang.IllegalStateException: bad", "SILENT EVENT boom: never changes the state"), report.findings)
        assertEquals(4, report.reached)
    }

    @Test
    fun deadEndAndUnreachable_areReported() {
        val report = StateWalk.run(model(mapOf("inc" to inc), final = { it == 0 }, declared = listOf("3", "9")))
        assertEquals(listOf("DEAD END 3: inc -> inc -> inc", "UNREACHABLE 9: declared but never reached"), report.findings)
    }

    @Test
    fun ruleTrueOnItsOwnFails_isRejected() {
        val vacuous = mapOf("always" to Rule<Int>({ true }, 0))
        assertThrows(IllegalArgumentException::class.java) { StateWalk.run(model(mapOf("inc" to inc), vacuous)) }
    }
}
