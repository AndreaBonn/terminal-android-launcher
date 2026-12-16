package com.github.terminallauncher.walk

import com.github.terminallauncher.core.AppEntry
import com.github.terminallauncher.core.Completer
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.Reply
import com.github.terminallauncher.ui.TerminalViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M8, the suggestion chips: TerminalUiState.input and suggestions, derived from the typed text, the history and
 * the app catalog, while apps come and go (AppCatalog's LauncherApps callback) with the input left as it is.
 */
class SuggestionsWalkTest {
    class System {
        var apps = listOf(CAMERA)
        val vm = TerminalViewModel({ _, _ -> Reply() }, { apps }, MutableStateFlow(LauncherSettings(prompt = "$")))

        /** What MainActivity does when AppCatalog.apps emits a new list. */
        fun catalogChanged(apps: List<AppEntry>) {
            this.apps = apps
            vm.onAppsChanged()
        }
    }

    data class Obs(val input: String, val suggestions: List<String>, val chrome: Boolean, val fresh: Boolean)

    private fun observe(sys: System): Obs {
        val ui = sys.vm.ui.value
        val expected = Completer.complete(ui.input, sys.apps, emptyList()).candidates
        return Obs(ui.input, ui.suggestions, CHROME in sys.apps, fresh = ui.input.isBlank() || ui.suggestions == expected)
    }

    private val model = StateModel(
        system = ::System,
        events = mapOf(
            "typeC" to { sys: System -> sys.vm.onInputChange("c") },
            "typeCh" to { sys: System -> sys.vm.onInputChange("ch") },
            "erase" to { sys: System -> sys.vm.onInputChange("") },
            "install" to { sys: System -> sys.catalogChanged((sys.apps + CHROME).distinct()) },
            "uninstall" to { sys: System -> sys.catalogChanged(sys.apps - CHROME) },
            "enter" to { sys: System -> sys.vm.submit() },
            "home" to { sys: System -> sys.vm.onHome() },
        ),
        observe = ::observe,
        rules = mapOf(
            // assets/plan.md:88 "Un'app installata o disinstallata a launcher aperto entra o esce dai suggerimenti"
            "chips follow the catalog" to Rule({ it.fresh }, Obs("c", listOf("Chrome"), chrome = false, fresh = false)),
        ),
        final = { true },
        label = { o -> (if (o.input.isBlank()) "empty" else "typed") + (if (o.chrome) "+chrome" else "") },
    )

    /** Typing fills the chips, Enter, erase and Home empty the input; the catalog changes under either. */
    @Test
    fun walk_transitionsMatchTheSpec() {
        val expected = listOf("", "+chrome").flatMap { c ->
            listOf("enter", "erase", "home").map { "typed$c --$it--> empty$c" } +
                listOf("typeC", "typeCh").flatMap { listOf("empty$c --$it--> typed$c", "typed$c --$it--> typed$c") }
        } + listOf("empty", "typed").flatMap { p -> listOf("$p --install--> $p+chrome", "$p+chrome --uninstall--> $p") }
        assertEquals(expected.sorted(), StateWalk.run(model).transitions.sorted())
    }

    @Test
    fun walk_hasNoFindings() {
        val report = StateWalk.run(model)
        assertEquals(report.toString(), emptyList<String>(), report.findings)
    }

    private companion object {
        val CAMERA = AppEntry("Camera", "pkg.camera", "pkg.Main", 0)
        val CHROME = AppEntry("Chrome", "pkg.chrome", "pkg.Main", 0)
    }
}
