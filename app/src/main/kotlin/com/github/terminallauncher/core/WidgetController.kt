package com.github.terminallauncher.core

/** An installed widget provider: label to type, flattened component, default height. */
data class WidgetProvider(val label: String, val component: String, val heightDp: Int)

/** The AppWidget calls the add flow needs (platform/SystemWidgetHost through an adapter, fakes in tests). */
interface WidgetHost {
    fun providers(): List<WidgetProvider>
    fun allocate(): Int
    fun bindIfAllowed(id: Int, provider: String): Boolean
    fun needsConfigure(id: Int): Boolean
    fun delete(id: Int)

    /** True once the widget's app is uninstalled (not merely updating, when the system briefly forgets it). */
    fun isGone(slot: WidgetSlot): Boolean

    /** Every id the system has allocated to this host, including ids no slot uses. */
    fun hostedIds(): Set<Int>
}

interface WidgetStore {
    val board: WidgetBoard
    fun save(board: WidgetBoard): Boolean
}

/** Where the add flow stands: done, failed, or waiting for a system screen (bind permission, configuration). */
sealed interface WidgetStep {
    data class Done(val line: String) : WidgetStep
    data class Failed(val line: String) : WidgetStep
    data class AskBind(val appWidgetId: Int, val provider: String) : WidgetStep
    data class AskConfigure(val appWidgetId: Int) : WidgetStep
}

/**
 * `widget aggiungi` as a small state machine: allocate an id, bind it (asking the user if needed), configure it
 * if the provider wants, then add it to the board. Any refusal or cancel deletes the id, so none is leaked.
 */
class WidgetController(private val host: WidgetHost, private val store: WidgetStore) {
    private val pending = mutableMapOf<Int, WidgetProvider>()

    fun providerLabels(): List<String> = labelled(host.providers()).map { it.label }.sorted()

    /** Providers sharing a label (two "Orologio") get their component appended, so each can be typed. */
    private fun labelled(providers: List<WidgetProvider>): List<WidgetProvider> {
        val duplicated = providers.groupingBy { it.label.lowercase() }.eachCount().filterValues { it > 1 }.keys
        return providers.map { if (it.label.lowercase() in duplicated) it.copy(label = "${it.label} (${it.component})") else it }
    }

    val board: WidgetBoard
        get() = store.board

    fun add(name: String): WidgetStep {
        val providers = labelled(host.providers())
        val asApps = providers.map { AppEntry(it.label, it.component, it.component, 0) }
        val matches = AppMatcher.match(name, asApps)
        val chosen = (matches.filter { it.rank == MatchRank.EXACT }.singleOrNull() ?: matches.singleOrNull())
            ?: return WidgetStep.Failed(Messages.widgetNotFound(name) + " " + Messages.widgetChoices(providers.map { it.label }))
        val provider = providers[asApps.indexOf(chosen.entry)]
        val id = host.allocate()
        pending[id] = provider
        return if (host.bindIfAllowed(id, provider.component)) afterBind(id) else WidgetStep.AskBind(id, provider.component)
    }

    fun onBindResult(appWidgetId: Int, granted: Boolean): WidgetStep =
        if (granted) afterBind(appWidgetId) else abandon(appWidgetId, Messages.WIDGET_DENIED)

    fun onConfigureResult(appWidgetId: Int, done: Boolean): WidgetStep =
        if (done) commit(appWidgetId) else abandon(appWidgetId, Messages.WIDGET_CANCELLED)

    /**
     * Drops the widgets whose app is gone and deletes ids no widget uses (left by a crash or a killed process
     * during the bind or configure screen). Returns one message per widget dropped.
     */
    fun prune(): List<String> {
        val gone = store.board.slots.filter(host::isGone)
        val kept = store.board.slots - gone.toSet()
        val used = kept.map { it.appWidgetId }.toSet() + pending.keys
        (host.hostedIds() - used).forEach(host::delete)
        if (gone.isNotEmpty()) store.save(WidgetBoard(kept))
        return gone.map { Messages.widgetGone(it.provider) }
    }

    fun remove(number: Int): WidgetStep = when (val removal = store.board.remove(number)) {
        WidgetRemoval.OutOfRange -> WidgetStep.Failed(Messages.widgetOutOfRange(number, store.board.slots.size))
        is WidgetRemoval.Removed -> {
            host.delete(removal.slot.appWidgetId)
            store.save(removal.board)
            WidgetStep.Done(Messages.widgetRemoved(number))
        }
    }

    private fun afterBind(id: Int): WidgetStep = if (host.needsConfigure(id)) WidgetStep.AskConfigure(id) else commit(id)

    private fun commit(id: Int): WidgetStep {
        val provider = pending.remove(id) ?: return abandon(id, Messages.WIDGET_CANCELLED)
        val saved = store.save(store.board.add(WidgetSlot(id, provider.component, provider.heightDp)))
        val line = Messages.widgetAdded(provider.label)
        return WidgetStep.Done(if (saved) line else "$line; ${Messages.NOT_SAVED}")
    }

    private fun abandon(id: Int, reason: String): WidgetStep {
        pending.remove(id)
        host.delete(id)
        return WidgetStep.Failed(reason)
    }
}
