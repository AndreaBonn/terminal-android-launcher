package com.github.terminallauncher.walk

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M1, `widget aggiungi` from the typed line to the slot on the panel: WidgetController.pending, the ViewModel's
 * pending system request and the screen the Activity opens. Every add, answer and removal in every state.
 */
class WidgetAddWalkTest {
    data class Obs(
        val queued: String?,
        val onScreen: String?,
        val thenConfigure: Boolean,
        val slots: Int,
        val leaked: Int,
        val deadSlots: Int,
        val last: String?,
    )

    private fun observe(rig: WidgetRig): Obs {
        val boardIds = rig.store.board.slots.map { it.appWidgetId }.toSet()
        return Obs(
            queued = rig.vm.ui.value.systemScreen.kind(),
            onScreen = rig.onScreen.kind(),
            thenConfigure = rig.awaitedIds().any(rig.host::needsConfigure),
            slots = boardIds.size,
            leaked = (rig.host.live - boardIds - rig.awaitedIds()).size,
            deadSlots = (boardIds - rig.host.live).size,
            last = rig.vm.ui.value.lines.lastOrNull()?.text,
        )
    }

    /** An add starts only from the prompt, which the system screen covers; two slots bound the walk. */
    private fun add(allowed: Boolean, configure: Boolean): (WidgetRig) -> Unit = { rig ->
        if (rig.onScreen == null && rig.store.board.slots.size < 2) {
            rig.host.allowed = allowed
            rig.host.configure = configure
            rig.type("widget aggiungi orologio")
        }
    }

    private val atPrompt: ((WidgetRig) -> Unit) -> (WidgetRig) -> Unit = { step -> { if (it.onScreen == null) step(it) } }

    private val model = StateModel(
        system = ::WidgetRig,
        events = mapOf(
            "addDirect" to add(allowed = true, configure = false),
            "addConfig" to add(allowed = true, configure = true),
            "addBind" to add(allowed = false, configure = false),
            "addBindConfig" to add(allowed = false, configure = true),
            "open" to { rig: WidgetRig -> rig.openScreen(opens = true) },
            "openFails" to { rig: WidgetRig -> rig.openScreen(opens = false) },
            "accept" to { rig: WidgetRig -> rig.answer(accepted = true) },
            "refuse" to { rig: WidgetRig -> rig.answer(accepted = false) },
            "remove1" to atPrompt { it.type("widget rimuovi 1") },
        ),
        observe = ::observe,
        rules = mapOf(
            // assets/plan.md:140 "nessun id orfano"; WidgetController KDoc: "Any refusal or cancel deletes the id"
            "no id leaked" to Rule({ it.leaked == 0 }, Obs(null, null, false, 0, leaked = 1, deadSlots = 0, last = null)),
            // WidgetController.prune KDoc: a slot whose id is deleted comes back from disk with a dead id
            "every slot id is live" to Rule({ it.deadSlots == 0 }, Obs(null, null, false, 1, 0, deadSlots = 1, last = null)),
        ),
        final = { it.queued == null && it.onScreen == null },
        label = { o -> o.onScreen?.let { "on-$it" } ?: o.queued?.let { "queued-$it" } ?: "idle" },
        declared = listOf("idle", "queued-bind", "on-bind", "queued-configure", "on-configure"),
    )

    /**
     * assets/plan.md:133-140: bind at once or through the system screen, then the configuration if the provider
     * has one; a refusal or a screen that cannot open ends the add. A new add while a screen waits to open
     * replaces it (TerminalViewModel.show); one that binds at once leaves it waiting.
     */
    private val expected = setOf(
        "idle --addDirect--> idle", "idle --addConfig--> queued-configure", "idle --remove1--> idle",
        "idle --addBind--> queued-bind", "idle --addBindConfig--> queued-bind",
        "on-bind --accept--> idle", "on-bind --accept--> queued-configure", "on-bind --refuse--> idle",
        "on-configure --accept--> idle", "on-configure --refuse--> idle",
    ) + listOf("bind", "configure").flatMap { kind ->
        listOf(
            "queued-$kind --open--> on-$kind", "queued-$kind --openFails--> idle",
            "queued-$kind --addDirect--> queued-$kind", "queued-$kind --remove1--> queued-$kind",
            "queued-$kind --addBind--> queued-bind", "queued-$kind --addBindConfig--> queued-bind",
            "queued-$kind --addConfig--> queued-configure",
        )
    }

    @Test
    fun walk_hasNoFindings() {
        val report = StateWalk.run(model)
        assertEquals(report.toString(), emptyList<String>(), report.findings)
    }

    @Test
    fun walk_transitionsMatchTheSpec() {
        assertEquals(expected.sorted(), StateWalk.run(model).transitions.sorted())
    }
}
