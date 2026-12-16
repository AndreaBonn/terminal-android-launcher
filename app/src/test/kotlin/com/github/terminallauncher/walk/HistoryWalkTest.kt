package com.github.terminallauncher.walk

import com.github.terminallauncher.core.History
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M4, the Up/Down cursor of History: its pure transitions imported as they are, two commands and a blank line.
 * `current` is an entry or the empty line by construction (`entries.getOrNull(it) ?: ""`): no rule needed.
 */
class HistoryWalkTest {
    class Box(var history: History = History())

    private fun step(move: (History) -> History): (Box) -> Unit = { it.history = move(it.history) }

    private val model = StateModel(
        system = ::Box,
        events = mapOf(
            "addA" to step { it.add("a") },
            "addB" to step { it.add("b") },
            "addBlank" to step { it.add("  ") },
            "up" to step(History::up),
            "down" to step(History::down),
        ),
        observe = { it.history },
        rules = mapOf(
            // assets/plan.md:89 "richiamano gli ultimi 50 comandi"
            "at most 50 entries" to Rule({ it.entries.size <= History.MAX_ENTRIES }, History(List(51) { "$it" })),
            // History KDoc: "without consecutive duplicates"
            "no consecutive duplicates" to Rule({ it.entries.zipWithNext().none { (a, b) -> a == b } }, History(listOf("a", "a"))),
        ),
        final = { true },
        label = ::phase,
        declared = listOf("idle", "browsing", "blank"),
    )

    private fun phase(h: History): String = when (h.current) {
        null -> "idle"
        "" -> "blank"
        else -> "browsing"
    }

    @Test
    fun walk_hasNoFindings() {
        val report = StateWalk.run(model)
        assertEquals(report.toString(), emptyList<String>(), report.findings)
    }

    /** Up starts from the newest; Down past the newest leaves an empty line; a submitted line stops browsing. */
    @Test
    fun walk_transitionsMatchTheSpec() {
        val adds = listOf("addA", "addB", "addBlank")
        val expected = setOf(
            "idle --up--> browsing", "browsing --up--> browsing", "browsing --down--> browsing",
            "browsing --down--> blank", "blank --up--> browsing",
            "idle --addA--> idle", "idle --addB--> idle",
        ) + adds.flatMap { e -> listOf("browsing --$e--> idle", "blank --$e--> idle") }
        assertEquals(expected.sorted(), StateWalk.run(model).transitions.sorted())
    }
}
