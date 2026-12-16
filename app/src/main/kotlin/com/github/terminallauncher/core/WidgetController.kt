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

    /** False once the system has no provider for [id] (its app was uninstalled). */
    fun isBound(id: Int): Boolean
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

    fun providerLabels(): List<String> = host.providers().map { it.label }.sorted()

    val board: WidgetBoard
        get() = store.board

    fun add(name: String): WidgetStep {
        val providers = host.providers()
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

    /** Drops the widgets whose provider is gone and returns one message per widget dropped. */
    fun prune(): List<String> {
        val gone = store.board.slots.filterNot { host.isBound(it.appWidgetId) }
        if (gone.isEmpty()) return emptyList()
        gone.forEach { host.delete(it.appWidgetId) }
        store.save(store.board.keepOnly(store.board.slots.map { it.appWidgetId }.toSet() - gone.map { it.appWidgetId }.toSet()))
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
        store.save(store.board.add(WidgetSlot(id, provider.component, provider.heightDp)))
        return WidgetStep.Done(Messages.widgetAdded(provider.label))
    }

    private fun abandon(id: Int, reason: String): WidgetStep {
        pending.remove(id)
        host.delete(id)
        return WidgetStep.Failed(reason)
    }
}
