package com.github.terminallauncher.walk

import com.github.terminallauncher.core.BootSequence
import com.github.terminallauncher.core.Dispatcher
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.LineKind
import com.github.terminallauncher.core.MemoryAliasStore
import com.github.terminallauncher.core.NoProfiles
import com.github.terminallauncher.core.NoShortcuts
import com.github.terminallauncher.core.NoSystem
import com.github.terminallauncher.core.NoWidgets
import com.github.terminallauncher.core.Services
import com.github.terminallauncher.core.SettingsControl
import com.github.terminallauncher.core.TerminalLine
import com.github.terminallauncher.ui.TerminalViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M3, the boot effect: TerminalUiState.booting, BootGate (once per process), BootTyping's onDone and every input
 * that ends it early, with `avvio si|no` typed at any moment.
 */
class BootWalkTest {
    /** SettingsRepository without the file: commands update the flow the ViewModel reads. */
    class FlowSettings(val flow: MutableStateFlow<LauncherSettings>) : SettingsControl {
        override val current get() = flow.value
        override fun update(settings: LauncherSettings): Boolean {
            flow.value = settings
            return true
        }
    }

    class System(bootEffect: Boolean) {
        val settings = MutableStateFlow(LauncherSettings(prompt = "$", bootEffect = bootEffect))
        val vm: TerminalViewModel
        var played = false
        var startedOn = false
        var clearedAfterBoot = false

        /** History.add keeps every non-blank submitted line: whether Up has anything to recall. */
        var hasHistory = false

        init {
            val services = Services(
                opener = { TerminalLine("opened") }, profiles = NoProfiles, system = NoSystem,
                settings = FlowSettings(settings), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
                widgets = NoWidgets.controller(), vpn = { false },
            )
            vm = TerminalViewModel(Dispatcher({ emptyList() }, services), { emptyList() }, settings)
        }

        fun type(line: String) {
            vm.onInputChange(line)
            enter()
        }

        fun enter() {
            if (vm.ui.value.input.isNotBlank()) hasHistory = true
            vm.submit()
        }
    }

    data class Obs(
        val booting: Boolean,
        val bootBlocks: Int,
        val echoAboveBoot: Boolean,
        val inputEmpty: Boolean,
        val effectOn: Boolean,
        val played: Boolean,
        val startedOn: Boolean,
        val cleared: Boolean,
        val hasHistory: Boolean,
    )

    private fun observe(sys: System): Obs {
        val lines = sys.vm.ui.value.lines
        val boot = lines.indexOfFirst { it.text == BootSequence.LINES.first() }
        return Obs(
            booting = sys.vm.ui.value.booting,
            bootBlocks = lines.count { it.text == BootSequence.LINES.first() },
            echoAboveBoot = boot > 0 && lines.take(boot).any { it.kind == LineKind.ECHO },
            inputEmpty = sys.vm.ui.value.input.isEmpty(),
            effectOn = sys.settings.value.bootEffect,
            played = sys.played,
            startedOn = sys.startedOn,
            cleared = sys.clearedAfterBoot,
            hasHistory = sys.hasHistory,
        )
    }

    private val events: Map<String, (System) -> Unit> = mapOf(
        // TerminalScreen: LaunchedEffect { if (animationsEnabled && BootGate.claim()) viewModel.startBoot() }
        "screenShown" to { sys ->
            if (!sys.played) {
                sys.played = true
                sys.startedOn = sys.settings.value.bootEffect
                sys.vm.startBoot()
            }
        },
        // BootTyping is composed only while ui.booting, and calls onDone once its lines are typed
        "typingDone" to { sys -> if (sys.vm.ui.value.booting) sys.vm.finishBoot() },
        "key" to { it.vm.onInputChange("a") },
        "enter" to { it.enter() },
        "home" to { it.vm.onHome() },
        "historyUp" to { it.vm.historyUp() },
        "avvioSi" to { it.type("avvio si") },
        "avvioNo" to { it.type("avvio no") },
        "pulisci" to { sys -> if (sys.played) sys.clearedAfterBoot = true; sys.type("pulisci") },
    )

    private val clean = Obs(false, 0, false, true, false, false, false, false, false)

    private fun model(bootEffect: Boolean) = StateModel(
        system = { System(bootEffect) },
        events = events,
        observe = ::observe,
        rules = mapOf(
            // BootGate KDoc: "The boot effect plays once per process"
            "boot lines at most once" to Rule({ it.bootBlocks <= 1 }, clean.copy(bootBlocks = 2)),
            // TerminalViewModel.submit: "Enter during the boot effect ends it first, so its lines stay above the reply"
            "boot lines above replies" to Rule({ !it.echoAboveBoot }, clean.copy(bootBlocks = 1, echoAboveBoot = true)),
            // assets/plan.md:102 "effetto di avvio opzionale (avvio si|no)"
            "boots only with avvio si" to Rule({ !(it.played && it.booting && !it.startedOn) }, clean.copy(played = true, booting = true)),
            // TerminalViewModel.finishBoot: "Boot effect over (or skipped by a key press): its lines stay in the scrollback"
            "ended boot leaves its lines" to Rule(
                { !(it.startedOn && !it.booting && !it.cleared) || it.bootBlocks == 1 },
                clean.copy(played = true, startedOn = true),
            ),
        ),
        final = { !it.booting },
        label = { o -> if (o.booting) "booting" else if (o.bootBlocks > 0) "booted" else "plain" },
        declared = listOf("plain", "booting", "booted"),
    )

    /**
     * assets/plan.md:102 and TerminalViewModel: the first screen starts the effect only with `avvio si`; any key,
     * Enter or command ends it keeping its lines, Home does not; `pulisci` empties the scrollback, boot included.
     */
    @Test
    fun walk_transitionsMatchTheSpec() {
        val inputs = listOf("key", "enter", "historyUp", "avvioSi", "avvioNo", "home")
        val steady = (inputs).flatMap { e -> listOf("plain --$e--> plain", "booted --$e--> booted") }
        val expectedOn = steady.toSet() + setOf(
            "plain --screenShown--> booting", "plain --screenShown--> plain", "plain --pulisci--> plain",
            "booting --typingDone--> booted", "booting --home--> booting", "booting --pulisci--> plain",
            "booted --pulisci--> plain",
        ) + (inputs - "home").map { "booting --$it--> booted" }
        assertEquals(expectedOn.sorted(), StateWalk.run(model(bootEffect = true)).transitions.sorted())
        // Starting from `avvio no`, an `avvio si` typed before the screen shows reaches the same table
        assertEquals(expectedOn.sorted(), StateWalk.run(model(bootEffect = false)).transitions.sorted())
    }

    @Test
    fun walk_withAvvioSi_hasNoFindings() {
        val report = StateWalk.run(model(bootEffect = true))
        assertEquals(report.toString(), emptyList<String>(), report.findings)
    }

    @Test
    fun walk_withAvvioNo_hasNoFindings() {
        val report = StateWalk.run(model(bootEffect = false))
        assertEquals(report.toString(), emptyList<String>(), report.findings)
    }
}
