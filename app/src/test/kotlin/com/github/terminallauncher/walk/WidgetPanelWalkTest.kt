package com.github.terminallauncher.walk

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M5, the widget panel the user sees: TerminalUiState.widgetsVisible and widgetSlots, written by
 * TerminalViewModel.show after every reply, against `widget`, adds, removals and restarts.
 */
class WidgetPanelWalkTest {
    class System {
        val rig = WidgetRig()

        /** An add whose widget the user cannot see: plan.md:135 says the add shows it in the panel. */
        var addedHidden = false

        /** `widget` that changed nothing on screen and printed nothing. */
        var silentToggle = false

        fun shown() = rig.vm.ui.value.widgetsVisible && rig.vm.ui.value.widgetSlots.isNotEmpty()

        fun add() {
            val before = rig.store.board.slots.size
            rig.type("widget aggiungi orologio")
            if (rig.store.board.slots.size > before && !shown()) addedHidden = true
        }

        fun toggle() {
            val shownBefore = shown()
            val linesBefore = rig.vm.ui.value.lines.size
            rig.type("widget")
            // The echo is the only new line: no answer, and the panel looks the same as before
            if (shown() == shownBefore && rig.vm.ui.value.lines.size == linesBefore + 1) silentToggle = true
        }
    }

    data class Obs(val visible: Boolean, val slots: Int, val addedHidden: Boolean, val silentToggle: Boolean)

    private val model = StateModel(
        system = ::System,
        events = mapOf(
            // The prompt is on the terminal page: `widget` cannot be typed from the widget page (Q13)
            "widget" to { sys: System -> if (!sys.rig.vm.ui.value.widgetsVisible) sys.toggle() },
            "add" to { sys: System -> if (sys.rig.store.board.slots.size < 2) sys.add() },
            "remove1" to { sys: System -> sys.rig.type("widget rimuovi 1") },
            "restart" to { sys: System -> sys.rig.restart() },
        ),
        observe = { Obs(it.rig.vm.ui.value.widgetsVisible, it.rig.vm.ui.value.widgetSlots.size, it.addedHidden, it.silentToggle) },
        rules = mapOf(
            // assets/plan.md:133-135 "`widget aggiungi meteo` lega il widget ... e lo mostra in un pannello sopra il prompt"
            "an added widget is shown" to Rule({ !it.addedHidden }, Obs(false, 1, addedHidden = true, silentToggle = false)),
            // ~/.claude/rules/ui-ux.md, Empty state: headline, plain explanation, primary action; never a blank
            "widget always answers" to Rule({ !it.silentToggle }, Obs(true, 0, addedHidden = false, silentToggle = true)),
        ),
        final = { true },
        label = { o -> (if (o.visible) "shown" else "hidden") + "/${o.slots}" },
    )

    /**
     * plan.md Q13 and fase 16: `widget` goes to the widget page, an add shows it, a removal leaves the page as it
     * is, a new process starts on the terminal.
     */
    @Test
    fun walk_transitionsMatchTheSpec() {
        val expected = (0..2).flatMap { n ->
            listOf("hidden/$n --widget--> shown/$n", "shown/$n --restart--> hidden/$n")
        } + (0..1).flatMap { n ->
            listOf("hidden/$n --add--> shown/${n + 1}", "shown/$n --add--> shown/${n + 1}")
        } + (1..2).flatMap { n ->
            listOf("hidden/$n --remove1--> hidden/${n - 1}", "shown/$n --remove1--> shown/${n - 1}")
        }
        assertEquals(expected.sorted(), StateWalk.run(model).transitions.sorted())
    }

    @Test
    fun walk_hasNoFindings() {
        val report = StateWalk.run(model)
        assertEquals(report.toString(), emptyList<String>(), report.findings)
    }
}
