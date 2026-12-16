package com.github.terminallauncher.walk

import com.github.terminallauncher.core.WidgetBoard
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M2, the panel against the AppWidgetHost over restarts: WidgetController.prune, reportedOrphans, purgeOrphans
 * and remove, with widgets.json that can fail to save or come back damaged, and the widget's app uninstalled.
 */
class WidgetOrphanWalkTest {
    /** The rig plus what the user has been told about orphan ids since this process started. */
    class System {
        val rig = WidgetRig()
        var seenAtPrune = emptySet<Int>()
            private set
        var missed = false
        var duplicate = false

        /**
         * Ids of slots the user removed: in use while widgets.json still holds them, whatever their app. Derived
         * from plan.md:137 ("id che nessun widget del pannello usa": the file still uses it) and, for the gone-app
         * case, from the prune KDoc; not from an independent spec.
         */
        val removed = mutableSetOf<Int>()

        fun remove(number: Int) {
            rig.store.board.slots.getOrNull(number - 1)?.let { removed += it.appWidgetId }
            rig.type("widget rimuovi $number")
        }

        fun orphans(): Set<Int> = rig.host.live - rig.store.board.slots.map { it.appWidgetId }.toSet() - rig.awaitedIds()

        /** assets/plan.md:138-139: orphan ids are reported once per change, at the next Home or start. */
        fun pruned(restart: Boolean = false, action: () -> Unit) {
            // A new process starts with an empty scrollback and has told the user nothing yet
            val before = if (restart) 0 else rig.vm.ui.value.lines.size
            if (restart) seenAtPrune = emptySet()
            // WidgetController.prune KDoc: a slot whose drop could not be saved turns orphan from the next prune
            val slotIds = (if (restart) rig.store.disk else rig.store.board).slots.map { it.appWidgetId }.toSet()
            action()
            val told = rig.vm.ui.value.lines.drop(before).any { it.text.startsWith(ORPHAN_LINE) }
            // assets/plan.md:137: an orphan is an id no widget uses; one widgets.json still holds is in use
            val onDisk = rig.store.disk.slots
                .filter { it.appWidgetId in removed || it.provider !in rig.host.uninstalled }
                .map { it.appWidgetId }
            val now = rig.host.live - slotIds - onDisk.toSet() - rig.awaitedIds()
            val due = now.isNotEmpty() && now != seenAtPrune
            if (due && !told) missed = true
            if (told && !due) duplicate = true
            seenAtPrune = now
        }
    }

    data class Obs(
        val slots: Int,
        val diskSlots: Int,
        val deadDiskSlots: Int,
        val orphans: Int,
        val waiting: Boolean,
        val toldCurrent: Boolean,
        val writable: Boolean,
        val appGone: Boolean,
        val missed: Boolean,
        val duplicate: Boolean,
    )

    private fun observe(sys: System): Obs {
        val rig = sys.rig
        val gone = FakeWidgetHost.CLOCK in rig.host.uninstalled
        return Obs(
            slots = rig.store.board.slots.size,
            diskSlots = rig.store.disk.slots.size,
            deadDiskSlots = rig.store.disk.slots.count { it.appWidgetId !in rig.host.live && !gone },
            orphans = sys.orphans().size,
            waiting = rig.awaitedIds().isNotEmpty(),
            // What the user has already read: without it, a told and an untold path would merge into one state
            toldCurrent = sys.seenAtPrune.isNotEmpty() && sys.seenAtPrune == sys.orphans(),
            writable = rig.store.writable,
            appGone = gone,
            missed = sys.missed,
            duplicate = sys.duplicate,
        )
    }

    private fun atPrompt(step: (System) -> Unit): (System) -> Unit = { if (it.rig.onScreen == null) step(it) }

    /** Exploration bound: at most [MAX_IDS] ids allocated at once, enough for a slot, an orphan and a wait. */
    private fun allocating(step: (System) -> Unit): (System) -> Unit = atPrompt { if (it.rig.host.live.size < MAX_IDS && it.rig.store.disk.slots.size < MAX_IDS) step(it) }

    private val events: Map<String, (System) -> Unit> = mapOf(
        "add" to allocating { it.rig.type("widget aggiungi orologio") },
        "addBind" to allocating {
            if (it.rig.awaitedIds().isEmpty()) {
                it.rig.host.allowed = false
                it.rig.type("widget aggiungi orologio")
                it.rig.host.allowed = true
            }
        },
        "remove1" to atPrompt { it.remove(1) },
        "purge" to atPrompt { it.rig.type("widget pulisci") },
        "home" to atPrompt { sys -> sys.pruned { sys.rig.vm.onHome() } },
        "restart" to { sys -> sys.pruned(restart = true) { sys.rig.restart() } },
        "damaged" to { sys -> sys.rig.store.disk = WidgetBoard(); sys.pruned(restart = true) { sys.rig.restart() } },
        "diskFull" to { it.rig.store.writable = !it.rig.store.writable },
        "uninstall" to { it.rig.host.uninstalled += FakeWidgetHost.CLOCK },
    )

    private val clean = Obs(0, 0, 0, 0, false, false, true, false, missed = false, duplicate = false)

    private val model = StateModel(
        system = ::System,
        events = events,
        observe = ::observe,
        rules = mapOf(
            // WidgetController.prune KDoc: an id deleted while its slot is still on disk comes back dead
            "no dead slot on disk" to Rule({ it.deadDiskSlots == 0 }, clean.copy(diskSlots = 1, deadDiskSlots = 1)),
            // assets/plan.md:138-139: "il terminale li segnala una volta"
            "orphans reported" to Rule({ !it.missed }, clean.copy(missed = true)),
            "orphans reported once" to Rule({ !it.duplicate }, clean.copy(duplicate = true)),
        ),
        final = { true },
        label = { o -> "s${o.slots}d${o.diskSlots}o${o.orphans}" + (if (o.appGone) "-gone" else "") },
    )

    /**
     * assets/plan.md:136-139 and the prune KDoc, as transitions that must be there: add and remove, a gone app's
     * widget dropped at Home, a damaged widgets.json leaving an orphan id, `widget pulisci` deleting it. The full
     * table depends on the exploration bound, so it is checked by inclusion, not equality.
     */
    @Test
    fun walk_hasTheSpecTransitions() {
        val expected = setOf(
            "s0d0o0 --add--> s1d1o0",
            "s1d1o0 --remove1--> s0d0o0",
            "s1d1o0-gone --home--> s0d0o0-gone",
            "s1d1o0 --damaged--> s0d0o1",
            "s0d0o1 --purge--> s0d0o0",
        )
        assertEquals(emptySet<String>(), expected - StateWalk.run(model).transitions)
    }

    @Test
    fun walk_hasNoFindings() {
        val report = StateWalk.run(model)
        assertEquals(report.toString(), emptyList<String>(), report.findings)
    }

    private companion object {
        const val ORPHAN_LINE = "widget fuori dal pannello"
        const val MAX_IDS = 3
    }
}
