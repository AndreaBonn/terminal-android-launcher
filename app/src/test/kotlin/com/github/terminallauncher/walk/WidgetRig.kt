package com.github.terminallauncher.walk

import com.github.terminallauncher.core.Dispatcher
import com.github.terminallauncher.core.LauncherSettings
import com.github.terminallauncher.core.MemoryAliasStore
import com.github.terminallauncher.core.MemorySettings
import com.github.terminallauncher.core.NoProfiles
import com.github.terminallauncher.core.NoShortcuts
import com.github.terminallauncher.core.NoSystem
import com.github.terminallauncher.core.Services
import com.github.terminallauncher.core.SystemScreen
import com.github.terminallauncher.core.TerminalLine
import com.github.terminallauncher.core.WidgetBoard
import com.github.terminallauncher.core.WidgetController
import com.github.terminallauncher.core.WidgetHost
import com.github.terminallauncher.core.WidgetProvider
import com.github.terminallauncher.core.WidgetSlot
import com.github.terminallauncher.core.WidgetStore
import com.github.terminallauncher.ui.TerminalExtras
import com.github.terminallauncher.ui.TerminalViewModel
import kotlinx.coroutines.flow.MutableStateFlow

/** AppWidgetHost in memory: ids allocated and not yet deleted, providers that bind at once or need a screen. */
class FakeWidgetHost : WidgetHost {
    val live = mutableSetOf<Int>()
    val uninstalled = mutableSetOf<String>()
    var allowed = true
    var configure = false
    private val configured = mutableSetOf<Int>()
    private var next = 1

    override fun providers() = listOf(WidgetProvider("Orologio", CLOCK, HEIGHT_DP))
        .filter { it.component !in uninstalled }

    override fun allocate() = next++.also {
        live += it
        if (configure) configured += it
    }

    override fun bindIfAllowed(id: Int, provider: String) = allowed
    override fun needsConfigure(id: Int) = id in configured
    override fun delete(id: Int) {
        live -= id
    }

    override fun isGone(slot: WidgetSlot) = slot.provider in uninstalled
    override fun hostedIds() = live.toSet()

    companion object {
        const val CLOCK = "clock/.Digital"
        const val HEIGHT_DP = 120
    }
}

/**
 * WidgetRepository with widgets.json in memory: [board] is what the process holds, [disk] what the next start
 * loads. As in WidgetRepository, a save updates [board] even when writing fails ([writable] false: disk full).
 */
class MemoryWidgetStore(var disk: WidgetBoard = WidgetBoard(), var writable: Boolean = true) : WidgetStore {
    override var board: WidgetBoard = disk
        private set

    override fun save(board: WidgetBoard): Boolean {
        this.board = board
        if (writable) disk = board
        return writable
    }

    fun reload() {
        board = disk
    }
}

/**
 * The widget flow wired as ViewModelWiring.kt wires it (Dispatcher, WidgetController, TerminalViewModel), plus
 * the Activity's side of the system screens (MainActivity.openSystemScreen and the activity results).
 */
class WidgetRig {
    val host = FakeWidgetHost()
    val store = MemoryWidgetStore()
    lateinit var controller: WidgetController
        private set
    lateinit var vm: TerminalViewModel
        private set

    /** The system screen the user is looking at, opened by the Activity and not yet answered. */
    var onScreen: SystemScreen? = null
        private set

    init {
        start()
    }

    /** A new process: controller and ViewModel built again over the same AppWidgetHost and widgets.json. */
    fun restart() {
        onScreen = null
        store.reload()
        start()
    }

    private fun start() {
        controller = WidgetController(host, store)
        val services = Services(
            opener = { TerminalLine("opened") }, profiles = NoProfiles, system = NoSystem,
            settings = MemorySettings(), aliases = MemoryAliasStore(), shortcuts = NoShortcuts,
            widgets = controller, vpn = { false },
        )
        val extras = TerminalExtras(widgetSlots = { controller.board.slots }, pruneWidgets = controller::prune)
        val settings = MutableStateFlow(LauncherSettings(prompt = "$"))
        vm = TerminalViewModel(Dispatcher({ emptyList() }, services), { emptyList() }, settings, extras)
    }

    fun type(line: String) {
        vm.onInputChange(line)
        vm.submit()
    }

    /** MainActivity.openSystemScreen: clears the request, then the screen opens or, if it cannot, counts as a no. */
    fun openScreen(opens: Boolean) {
        val screen = vm.ui.value.systemScreen ?: return
        vm.onSystemScreenOpened()
        if (opens) onScreen = screen else vm.onSystemResult(false)
    }

    /** The user leaves the system screen: RESULT_OK or RESULT_CANCELED reaches onSystemResult. */
    fun answer(accepted: Boolean) {
        if (onScreen == null) return
        onScreen = null
        vm.onSystemResult(accepted)
    }

    /** Ids a system screen is still about: the one waiting to open and the one the user is looking at. */
    fun awaitedIds(): Set<Int> = listOfNotNull(vm.ui.value.systemScreen, onScreen).mapNotNull(::idOf).toSet()

    private fun idOf(screen: SystemScreen): Int? = when (screen) {
        SystemScreen.ContactsPermission, SystemScreen.CalendarPermission -> null
        is SystemScreen.WidgetBind -> screen.appWidgetId
        is SystemScreen.WidgetConfigure -> screen.appWidgetId
    }
}

fun SystemScreen?.kind(): String? = when (this) {
    is SystemScreen.WidgetBind -> "bind"
    is SystemScreen.WidgetConfigure -> "configure"
    SystemScreen.ContactsPermission -> "contacts"
    SystemScreen.CalendarPermission -> "calendar"
    null -> null
}
