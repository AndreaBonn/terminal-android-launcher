package com.github.terminallauncher.walk

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M7, the shared listeners of SystemWidgetHost (listeners) and AppCatalog (users): one per process, started and
 * stopped by every Activity instance. Both classes need an Android Context, so this is a hand model: each step
 * copies the counter logic at the cited line, identical in the two classes.
 */
class ListenerCountWalkTest {
    class System {
        var count = 0
        var listening = false
        val started = mutableSetOf<String>()

        // platform/SystemWidgetHost.kt:26 `if (listeners++ == 0) host.startListening()`; AppCatalog.kt:53-57 the same
        fun start() {
            if (count++ == 0) listening = true
        }

        // platform/SystemWidgetHost.kt:30-32 `if (listeners == 0) return; if (--listeners == 0) host.stopListening()`;
        // AppCatalog.kt:63-69 the same
        fun stop() {
            if (count == 0) return
            if (--count == 0) listening = false
        }
    }

    data class Obs(val count: Int, val listening: Boolean, val started: Set<String>)

    /** Activity lifecycle: onStart and onStop alternate per instance; an old and a new instance can overlap. */
    private fun lifecycle(instance: String, start: Boolean): (System) -> Unit = { sys ->
        if (start && instance !in sys.started) {
            sys.started += instance
            sys.start()
        } else if (!start && instance in sys.started) {
            sys.started -= instance
            sys.stop()
        }
    }

    private val model = StateModel(
        system = ::System,
        events = mapOf(
            "oldStart" to lifecycle("old", start = true),
            "oldStop" to lifecycle("old", start = false),
            "newStart" to lifecycle("new", start = true),
            "newStop" to lifecycle("new", start = false),
        ),
        observe = { Obs(it.count, it.listening, it.started.toSet()) },
        rules = mapOf(
            // SystemWidgetHost: "keep listening while at least one is started"; AppCatalog: "listen while at least one is started"
            "listening while an instance is started" to Rule(
                { it.listening == it.started.isNotEmpty() },
                Obs(0, listening = false, started = setOf("old")),
            ),
            "count is the started instances" to Rule({ it.count == it.started.size }, Obs(2, false, setOf("old"))),
        ),
        final = { true },
        label = { o -> "${o.started.size} started" + if (o.listening) ", listening" else "" },
    )

    @Test
    fun walk_hasNoFindings() {
        val report = StateWalk.run(model)
        assertEquals(report.toString(), emptyList<String>(), report.findings)
    }

    @Test
    fun walk_transitionsMatchTheSpec() {
        val expected = setOf(
            "0 started --oldStart--> 1 started, listening", "0 started --newStart--> 1 started, listening",
            "1 started, listening --oldStart--> 2 started, listening", "1 started, listening --newStart--> 2 started, listening",
            "1 started, listening --oldStop--> 0 started", "1 started, listening --newStop--> 0 started",
            "2 started, listening --oldStop--> 1 started, listening", "2 started, listening --newStop--> 1 started, listening",
        )
        assertEquals(expected.sorted(), StateWalk.run(model).transitions.sorted())
    }
}
