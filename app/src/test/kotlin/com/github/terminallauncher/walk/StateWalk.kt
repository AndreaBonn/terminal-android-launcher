package com.github.terminallauncher.walk

/** An invariant on the observed state; [fails] is a state that must break it, so the rule can ever fire. */
class Rule<O>(val holds: (O) -> Boolean, val fails: O)

/**
 * A state machine built from the real project code. The system may be mutable (a controller, a ViewModel), so
 * the walk reaches a state by replaying its trace on a fresh [system]: no step sees an object another step changed.
 * [observe] is the state as compared, the walk's key: two systems with equal observations are the same state.
 */
class StateModel<S, O>(
    val system: () -> S,
    val events: Map<String, (S) -> Unit>,
    val observe: (S) -> O,
    val rules: Map<String, Rule<O>> = emptyMap(),
    val final: (O) -> Boolean = { false },
    val label: (O) -> String = { it.toString() },
    val declared: List<String> = emptyList(),
)

/** Findings in the format of the state-machine-fixer engine, plus the observed transition table by label. */
data class WalkReport(val findings: List<String>, val transitions: Set<String>, val reached: Int) {
    override fun toString() = (findings + "REACHED $reached states" + transitions.sorted().map { "TRANSITION $it" })
        .joinToString("\n")
}

/**
 * Breadth-first walk from the initial state trying every event in every state: VIOLATION with the shortest
 * trace, CRASH, DEAD END, SILENT EVENT, UNREACHABLE. Port of the state-machine-fixer walk.py to the JVM, so the
 * models import Kotlin code instead of copying it.
 */
object StateWalk {
    private const val MAX_STATES = 10_000

    fun <S, O> run(model: StateModel<S, O>): WalkReport {
        val vacuous = model.rules.filterValues { it.holds(it.fails) }.keys
        require(vacuous.isEmpty()) { "INVALID MODEL: rules hold on their own fails: $vacuous" }
        val walk = Walk(model)
        walk.explore()
        return walk.report()
    }

    private class Walk<S, O>(val model: StateModel<S, O>) {
        val seen = LinkedHashMap<O, List<String>>()
        val violations = LinkedHashMap<String, Pair<List<String>, Int>>()
        val crashes = LinkedHashMap<String, Triple<List<String>, String, Int>>()
        val deadEnds = mutableListOf<String>()
        val moved = mutableSetOf<String>()
        val transitions = mutableSetOf<String>()

        fun explore() {
            val init = model.observe(model.system())
            seen[init] = emptyList()
            val queue = ArrayDeque(listOf(init))
            while (queue.isNotEmpty()) {
                val state = queue.removeFirst()
                val trace = seen.getValue(state)
                checkRules(state, trace)
                if (!expand(state, trace, queue) && !model.final(state)) {
                    deadEnds += "DEAD END ${model.label(state)}: ${format(trace)}"
                }
                check(seen.size <= MAX_STATES) { "INVALID MODEL: over $MAX_STATES states, abstract observe" }
            }
        }

        private fun expand(state: O, trace: List<String>, queue: ArrayDeque<O>): Boolean {
            var any = false
            for (name in model.events.keys) {
                val next = step(trace, name) ?: continue
                if (next == state) continue
                any = true
                moved += name
                transitions += "${model.label(state)} --$name--> ${model.label(next)}"
                if (next !in seen) {
                    seen[next] = trace + name
                    queue.addLast(next)
                }
            }
            return any
        }

        private fun step(trace: List<String>, name: String): O? = try {
            val system = model.system()
            (trace + name).forEach { model.events.getValue(it)(system) }
            model.observe(system)
        } catch (error: Throwable) {
            // An Error (a failed check, a stack overflow) is a crash of that step, not the end of the walk
            val old = crashes[name]
            crashes[name] = Triple(old?.first ?: trace, old?.second ?: error.toString(), (old?.third ?: 0) + 1)
            null
        }

        private fun checkRules(state: O, trace: List<String>) {
            model.rules.forEach { (name, rule) ->
                if (!rule.holds(state)) {
                    val old = violations[name]
                    violations[name] = (old?.first ?: trace) to (old?.second ?: 0) + 1
                }
            }
        }

        fun report(): WalkReport {
            val reachedLabels = seen.keys.map(model.label).toSet()
            val findings = violations.map { (n, v) -> "VIOLATION $n: ${format(v.first)}${more(v.second)}" } +
                crashes.map { (n, c) -> "CRASH $n after ${format(c.first)}${more(c.third)}: ${c.second}" } +
                deadEnds +
                (model.events.keys - moved).sorted().map { "SILENT EVENT $it: never changes the state" } +
                model.declared.filter { it !in reachedLabels }.map { "UNREACHABLE $it: declared but never reached" }
            return WalkReport(findings, transitions.toSet(), seen.size)
        }

        private fun format(trace: List<String>) = trace.joinToString(" -> ").ifEmpty { "init" }

        private fun more(count: Int) = if (count > 1) " (and ${count - 1} more states)" else ""
    }
}
